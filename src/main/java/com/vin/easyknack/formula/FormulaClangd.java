package com.vin.easyknack.formula;

import com.vingame.glswing.lsp.GLLanguageServer;
import com.vingame.glswing.ui.*;
import java.io.IOException;
import java.net.URI;
import java.nio.file.*;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletionStage;
import java.util.function.Consumer;

/** Presents the native translation unit to clangd while keeping the wrapper out of the editor. */
public final class FormulaClangd implements GLCodeDiagnosticProvider, AutoCloseable {
    private static final String PREFIX = FormulaNativeCompiler.CPP_PREFIX;
    private final GLLanguageServer server;
    private final Path workspace;
    private List<FormulaCompiler.Port> ports = List.of();

    public void setPorts(List<FormulaCompiler.Port> ports) { this.ports = List.copyOf(ports); }

    public FormulaClangd(FormulaNativeCompiler compiler) throws IOException {
        workspace = Files.createTempDirectory("easyknack-clangd-");
        workspace.toFile().deleteOnExit();
        Path flags = workspace.resolve("compile_flags.txt");
        flags.toFile().deleteOnExit();
        var options = new java.util.ArrayList<>(List.of("-std=c++17", "-O3", "-ffp-contract=off",
                "-I", compiler.sdkInclude().toString()));
        options.addAll(com.vin.easyknack.NativePlatform.current().compilerArchitectureFlags());
        Files.write(flags, options);
        String executable = System.getProperty("easyknack.clangd", "clangd");
        if (executable.equals("clangd")) {
            Path sibling = compiler.compilerPath().resolveSibling(
                    com.vin.easyknack.NativePlatform.current().executable("clangd"));
            if (Files.isRegularFile(sibling)) executable = sibling.toString();
        }
        server = new GLLanguageServer(List.of(executable, "--background-index=0", "--enable-config=0"), workspace);
    }

    public URI uri() { return workspace.resolve("formula.cpp").toUri(); }

    private GLCodeDocument wrap(GLCodeDocument doc) {
        return new GLCodeDocument(uri(), "cpp", doc.version(),
                PREFIX + CppPortNames.lower(doc.text(),ports) + FormulaNativeCompiler.CPP_SUFFIX);
    }

    @Override public Session open(GLCodeDocument document, Consumer<Result> listener) {
        var current = new java.util.concurrent.atomic.AtomicReference<>(document);
        Session session = server.open(wrap(document), result -> {
            var doc = current.get();
            if (result.version() != doc.version()) return;
            int offset = PREFIX.length();
            var diagnostics = result.diagnostics().stream()
                    .filter(d -> d.start() >= offset && d.start() <= offset + doc.text().length())
                    .map(d -> new GLCodeDiagnostic(d.start() - offset, d.end() - offset, d.severity(), d.message()))
                    .toList();
            listener.accept(new Result(result.version(), diagnostics));
        });
        return new Session() {
            @Override public void update(GLCodeDocument doc) {
                current.set(doc);
                session.update(wrap(doc));
            }

            @Override public CompletionStage<Optional<GLCodeHover>> hover(GLCodeDocument doc,int offset) {
                int start = PREFIX.length();
                int end = start + doc.text().length();
                return session.hover(wrap(doc), offset + start).thenApply(hover -> hover
                        .filter(item -> item.start() >= start && item.end() <= end)
                        .map(item -> new GLCodeHover(item.start() - start, item.end() - start, item.contents())));
            }

            @Override public CompletionStage<List<GLCodeSemanticToken>> semanticTokens(GLCodeDocument doc) {
                int start = PREFIX.length();
                int end = start + doc.text().length();
                return session.semanticTokens(wrap(doc)).thenApply(tokens -> tokens.stream()
                        .filter(token -> token.start() >= start && token.end() <= end)
                        .map(token -> new GLCodeSemanticToken(token.start() - start, token.end() - start,
                                token.type(), token.modifiers()))
                        .toList());
            }

            @Override public CompletionStage<List<GLCodeCompletion>> complete(GLCodeDocument doc,int offset,Character trigger) {
                int start = PREFIX.length();
                int end = start + doc.text().length();
                return session.complete(wrap(doc), offset + start, trigger).thenApply(items -> items.stream()
                        .filter(item -> item.start() >= start && item.end() <= end)
                        .filter(item -> item.additionalEdits().stream().allMatch(edit -> edit.start() >= start && edit.end() <= end))
                        .map(item -> new GLCodeCompletion(item.label(), item.detail(), item.insertText(),
                                item.start() - start, item.end() - start, item.caretOffset(),
                                item.additionalEdits().stream()
                                        .map(edit -> new GLCodeTextEdit(edit.start() - start, edit.end() - start, edit.text()))
                                        .toList()))
                        .toList());
            }
            @Override public void close() { session.close(); }
        };
    }

    @Override public void close() { server.close(); }
}
