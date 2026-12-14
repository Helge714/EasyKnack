package com.vin.easyknack.formula;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Isolated formula build, deliberately independent of the host and its headers. */
public final class FormulaNativeCompiler {
    public record Result(Path library, boolean cached, long milliseconds) {}
    private final Path compiler,cache;
    public FormulaNativeCompiler(Path compiler,Path cache){this.compiler=compiler.toAbsolutePath();this.cache=cache.toAbsolutePath();}
    private static final class Abi {
        static final String HEADER=read();
        private static String read(){try(var zip=new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(com.vin.easyknack.plugins.PluginSdk.bytes()))){
            String context=null,numeric=null;java.util.zip.ZipEntry entry;
            while((entry=zip.getNextEntry())!=null){if(entry.getName().equals("src/FormulaContext.hpp"))context=new String(zip.readAllBytes(),StandardCharsets.UTF_8);else if(entry.getName().equals("src/FormulaNumeric.hpp"))numeric=new String(zip.readAllBytes(),StandardCharsets.UTF_8);}
            if(context==null||numeric==null)throw new IOException("Formula ABI missing from plugin SDK");
            return numeric+"\n"+context.replace("#include \"FormulaNumeric.hpp\"","");
        }catch(IOException e){throw new java.io.UncheckedIOException(e);}}
    }
    public static String translationUnit(FormulaCompiler.Program program){
        if(program.usesConsole())throw new IllegalArgumentException("Formula print requires the interpreter");
        int inputs=(int)program.ports().stream().filter(p->!p.output()).count();
        int outputs=program.ports().size()-inputs;
        StringBuilder block=new StringBuilder("EK_EXPORT void easyknack_formula_block(const float* const* inputs, const unsigned* strides, float* const* outputs, unsigned frames,const easyknack::FormulaContext* supplied) noexcept {\nauto context=*supplied;for(unsigned frame=0;frame<frames;++frame){context.sampleIndex=supplied->sampleIndex+frame;context.samplePosition=supplied->samplePosition+frame;\n");
        block.append("float input[").append(Math.max(1,inputs)).append("]{}, output[").append(Math.max(1,outputs)).append("]{};\n");
        for(int i=0;i<inputs;i++)block.append("input[").append(i).append("] = inputs[").append(i).append("][frame * strides[").append(i).append("]];\n");
        block.append(program.cpp());
        for(int i=0;i<outputs;i++)block.append("outputs[").append(i).append("][frame] = output[").append(i).append("];\n");
        block.append("}\n}\n");
        return Abi.HEADER+"\n#include <cmath>\n#include <algorithm>\n#include <cstddef>\n"
            +"#ifdef _WIN32\n#define EK_EXPORT extern \"C\" __declspec(dllexport)\n#else\n#define EK_EXPORT extern \"C\" __attribute__((visibility(\"default\")))\n#endif\n"
            +"EK_EXPORT unsigned easyknack_formula_abi() noexcept { return 7; }\n"
            +"EK_EXPORT void easyknack_formula_sample(const float* input, float* output,const easyknack::FormulaContext* supplied) noexcept {const auto& context=*supplied;\n"+program.cpp()+"}\n"+block;
    }
    static final String CPP_PREFIX = """
        #include "NodeProcessor.hpp"
        #ifdef _WIN32
        #define EK_EXPORT extern "C" __declspec(dllexport)
        #else
        #define EK_EXPORT extern "C" __attribute__((visibility("default")))
        #endif
        EK_EXPORT unsigned easyknack_formula_abi() noexcept { return 7; }
        EK_EXPORT void easyknack_formula_process(easyknack::ProcessContext& context) noexcept {
        """;
    static final String CPP_SUFFIX = "\n}\n";

    public synchronized Result compileBlock(String body)throws IOException,InterruptedException{
        return compileSource(CPP_PREFIX + body + CPP_SUFFIX, sdkInclude());
    }

    public Optional<Result> cachedBlock(String body)throws IOException{
        Path library=cachedPath(CPP_PREFIX + body + CPP_SUFFIX,sdkInclude());
        return Files.isRegularFile(library)&&Files.size(library)>0
                ? Optional.of(new Result(library,true,0)) : Optional.empty();
    }

    public Path compilerPath(){return compiler;}

    public Path sdkInclude()throws IOException{return Sdk.INCLUDE;}
    private static final class Sdk {
        static final byte[] ZIP=read();
        static final String DIGEST=UUID.nameUUIDFromBytes(ZIP).toString();
        static final Path INCLUDE=extract();
        private static byte[] read(){
            try{return com.vin.easyknack.plugins.PluginSdk.bytes();}
            catch(IOException e){throw new java.io.UncheckedIOException(e);}
        }
        private static Path extract(){
            try{
                Path directory=Files.createTempDirectory("easyknack-cpp-sdk-");
                directory.toFile().deleteOnExit();
                com.vin.easyknack.plugins.PluginSdk.unpack(
                    new java.io.ByteArrayInputStream(ZIP),directory);
                try(var paths=Files.walk(directory)){paths.sorted().forEach(path->path.toFile().deleteOnExit());}
                return directory.resolve("src");
            }catch(IOException e){throw new java.io.UncheckedIOException(e);}
        }
    }

    /** Caller owns the background executor; never invoke from the UI or audio thread. */
    public synchronized Result compile(FormulaCompiler.Program program)throws IOException,InterruptedException{
        return compileSource(translationUnit(program),null);
    }
    private Result compileSource(String source,Path include)throws IOException,InterruptedException{
        long start=System.nanoTime();
        var platform=com.vin.easyknack.NativePlatform.current();
        Path library=cachedPath(source,include);
        Files.createDirectories(cache);
        if(Files.isRegularFile(library)&&Files.size(library)>0)return new Result(library,true,elapsed(start));
        return buildSource(source,library,platform,start,include);
    }
    private Path cachedPath(String source,Path include)throws IOException{
        var platform=com.vin.easyknack.NativePlatform.current();
        String identity=platform.cacheKey()+":"+compiler+":"+Files.size(compiler)+":"+Files.getLastModifiedTime(compiler)+":-O3:-ffp-contract=off:abi7:"
                +(platform.compilerArchitectureFlags().isEmpty()?"":String.join(" ",platform.compilerArchitectureFlags())+":")+(include==null?"":Sdk.DIGEST)+source;
        String key;
        try{key=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(identity.getBytes(StandardCharsets.UTF_8)));}catch(java.security.NoSuchAlgorithmException e){throw new AssertionError(e);}
        return cache.resolve(key+platform.libraryExtension());
    }
    private Result buildSource(String source,Path library,com.vin.easyknack.NativePlatform platform,long start,Path include)throws IOException,InterruptedException{
        Path work=Files.createTempDirectory(cache,"compile-");Path cpp=work.resolve("formula.cpp"),log=work.resolve("build.log"),built=work.resolve(library.getFileName());
        Files.writeString(cpp,source,StandardCharsets.UTF_8);
        var command=new ArrayList<>(List.of(compiler.toString(),"-std=c++17","-O3","-ffp-contract=off"));
        command.addAll(platform.sharedLibraryFlags());
        command.addAll(platform.compilerArchitectureFlags());
        if(include!=null)command.addAll(List.of("-I",include.toString()));
        command.addAll(List.of(cpp.toString(),"-o",built.toString()));
        Process process=new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try{
            // A bundled portable toolchain may bootstrap its standard libraries
            // on the first build. Match the source-plugin build's bounded budget.
            if(!process.waitFor(300,TimeUnit.SECONDS)){process.destroyForcibly().waitFor();throw new IOException("Formula compilation timed out; log: "+log);}
            if(process.exitValue()!=0)throw new IOException("Formula compilation failed; log: "+log+"\n"+Files.readString(log));
            try{Files.move(built,library,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(built,library,StandardCopyOption.REPLACE_EXISTING);}
            return new Result(library,false,elapsed(start));
        }catch(InterruptedException e){process.destroyForcibly();Thread.currentThread().interrupt();throw e;}
    }
    private static long elapsed(long start){return TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start);}
}
