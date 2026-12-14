package com.vin.easyknack.formula;

import java.util.HashMap;
import java.util.List;
import java.util.regex.Pattern;

/** Lower literal port names without shifting compiler or editor source offsets. */
public final class CppPortNames {
    private CppPortNames() {}

    private static final Pattern TOKENS = Pattern.compile(
            "//[^\\r\\n]*|/\\*[\\s\\S]*?(?:\\*/|\\z)|R\"([^\\s()\\\\]{0,16})\\([\\s\\S]*?\\)\\1\""
            + "|\"(?:\\\\[\\s\\S]|[^\"\\\\])*\"|'(?:\\\\[\\s\\S]|[^'\\\\])*'"
            + "|[A-Za-z_][A-Za-z_0-9]*|\\S");

    public static String lower(String source, List<FormulaCompiler.Port> ports) {
        var inputs = new HashMap<String,Integer>();
        var outputs = new HashMap<String,Integer>();
        for (var port : ports) {
            var indices = port.output() ? outputs : inputs;
            indices.put(port.name(), indices.size());
        }
        var tokens = TOKENS.matcher(source).results()
                .filter(token -> !token.group().startsWith("//") && !token.group().startsWith("/*"))
                .toList();
        var lowered = new StringBuilder(source);
        for (int i = 4; i + 1 < tokens.size(); i++) {
            var argument = tokens.get(i);
            if (!argument.group().matches("\"[A-Za-z_][A-Za-z_0-9]*\"")
                    || !tokens.get(i-4).group().equals("context")
                    || !tokens.get(i-3).group().equals(".")
                    || !tokens.get(i-1).group().equals("(")) continue;
            String next = tokens.get(i+1).group();
            if (!next.equals(")") && !next.equals(",")) continue;
            var indices = switch (tokens.get(i-2).group()) {
                case "inputOrSilence", "numericInput" -> inputs;
                case "outputAt" -> outputs;
                default -> null;
            };
            if (indices == null) continue;
            String name = argument.group().substring(1,argument.group().length()-1);
            Integer index = indices.get(name);
            if (index == null) continue; // The C++ compiler diagnoses the unsupported argument.
            String replacement = index.toString();
            lowered.replace(argument.start(),argument.end(),
                    replacement + " ".repeat(argument.group().length()-replacement.length()));
        }
        return lowered.toString();
    }
}
