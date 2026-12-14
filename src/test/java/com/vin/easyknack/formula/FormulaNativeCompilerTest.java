package com.vin.easyknack.formula;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

class FormulaNativeCompilerTest {
    @Test @EnabledIfSystemProperty(named="easyknack.test.clangd",matches=".+")
    void clangdCompletesSdkMembersAndMapsDiagnosticOffsets()throws Exception{
        System.setProperty("easyknack.clangd",System.getProperty("easyknack.test.clangd"));
        try(var clangd=new FormulaClangd(new FormulaNativeCompiler(
                Path.of(System.getProperty("easyknack.test.cxx")),Path.of("target")))){
            String body="auto frames = context.bufferSize;\ncontext.oscDoesNotExist();";
            var doc=new com.vingame.glswing.ui.GLCodeDocument(clangd.uri(),"cpp",1,body);
            var diagnostic=new java.util.concurrent.CompletableFuture<Integer>();
            try(var session=clangd.open(doc,result->result.diagnostics().stream()
                    .filter(d->d.message().contains("oscDoesNotExist"))
                    .findFirst().ifPresent(d->diagnostic.complete(d.start())))){
                assertEquals(body.indexOf("oscDoesNotExist"),diagnostic.get(20,TimeUnit.SECONDS));
                int member=body.indexOf("bufferSize");
                var proposals=session.complete(doc,member,null).toCompletableFuture().get(20,TimeUnit.SECONDS);
                assertTrue(proposals.stream().anyMatch(p->p.label().contains("bufferSize")),proposals.toString());
                var hover=session.hover(doc,member+1).toCompletableFuture().get(20,TimeUnit.SECONDS).orElseThrow();
                assertEquals(member,hover.start());
                assertTrue(hover.contents().contains("bufferSize"));
                var tokens=session.semanticTokens(doc).toCompletableFuture().get(20,TimeUnit.SECONDS);
                assertTrue(tokens.stream().anyMatch(t->t.start()==member&&t.type().equals("property")),tokens.toString());
            }
        }finally{System.clearProperty("easyknack.clangd");}
    }
    @Test @EnabledIfSystemProperty(named="easyknack.test.audio",matches="true")
    void nativeBlockBodyReceivesFramesAndStrides()throws Exception{
        Path root=Files.createTempDirectory(Path.of("target"),"formula-cpp-").toAbsolutePath();
        Path compiler=Path.of(System.getProperty("easyknack.test.cxx"));
        var builder=new FormulaNativeCompiler(compiler,root);
        String named="""
                // context.outputAt("result") is an example in a comment.
                for(std::size_t i=0;i<context.bufferSize;++i)
                    context.outputAt("result")[i]=context.inputOrSilence("signal")[i]+context.numericInput("gain",0)[i];
                """;
        var signal=FormulaCompilerTest.number("signal",false);
        var gain=FormulaCompilerTest.number("gain",false);
        var result=FormulaCompilerTest.number("result",true);
        String body=CppPortNames.lower(named,List.of(signal,gain,result));
        assertEquals(named.length(),body.length());
        assertTrue(body.contains("// context.outputAt(\"result\")"));
        assertNotEquals(body,CppPortNames.lower(named,List.of(gain,signal,result)));
        assertThrows(java.io.IOException.class,()->builder.compileBlock(
                CppPortNames.lower("context.outputAt(\"missing\");",List.of(result))));
        assertTrue(builder.cachedBlock(body).isEmpty());
        var library=builder.compileBlock(body).library();
        var reopened=new FormulaNativeCompiler(compiler,root);
        assertEquals(library,reopened.cachedBlock(body).orElseThrow().library());
        assertTrue(reopened.cachedBlock(body+"\n// changed").isEmpty());
        assertThrows(java.io.IOException.class,()->builder.compileBlock("invalid C++ source"));
        var platform=com.vin.easyknack.NativePlatform.current();
        Path source=root.resolve("check.cpp"),exe=root.resolve(platform.executable("check")),log=root.resolve("check.log");
        Files.writeString(source,"""
            #include "platform/SharedLibrary.hpp"
            #include "NodeProcessor.hpp"
            #include <cassert>
            int main(){
                easyknack::platform::SharedLibrary dll;assert(dll.open("%s"));
                auto block=dll.symbol<void(*)(easyknack::ProcessContext&)>("easyknack_formula_process");assert(block);
                float audio[]{1,2,3},control[]{5},out[3]{};
                const float* inputs[]{audio,control};
                easyknack::ProcessContext context{inputs,2,out,3,48000,nullptr};
                context.sourceRates="ac";
                block(context);
                assert(out[0]==6&&out[1]==7&&out[2]==8);
            }
            """.formatted(library.toString().replace("\\","\\\\")));
        var command=new ArrayList<>(List.of(compiler.toString(),"-std=c++17","-I",Path.of("native/audio-host/src").toAbsolutePath().toString(),source.toString(),"-o",exe.toString()));
        command.addAll(platform.compilerArchitectureFlags());
        if(platform.windows())command.add("-static");
        else if(platform.os()==com.vin.easyknack.NativePlatform.OperatingSystem.LINUX)command.add("-ldl");
        run(command,log);run(List.of(exe.toString()),log);
    }
    @Test @EnabledIfSystemProperty(named="easyknack.test.audio",matches="true")
    void isolatedBuildCacheAndRealNativeResults()throws Exception{
        Path root=Files.createTempDirectory(Path.of("target"),"formula-native-").toAbsolutePath();
        Path compiler=Path.of(System.getProperty("easyknack.test.cxx"));
        var ports=List.of(FormulaCompilerTest.number("signal",false),FormulaCompilerTest.number("gain",false),FormulaCompilerTest.trigger("clock",false),FormulaCompilerTest.number("result",true),FormulaCompilerTest.trigger("fire",true));
        var program=FormulaCompiler.compile("result = signal * gain; if(clock && result > 0) fire=true;",ports);
        var builder=new FormulaNativeCompiler(compiler,root);var result=builder.compile(program);assertFalse(result.cached());assertTrue(builder.compile(program).cached());
        Files.writeString(root.resolve("timing.txt"),"Isolated C++ build: "+result.milliseconds()+" ms\n");
        String library=result.library().toString().replace("\\","\\\\");
        var platform=com.vin.easyknack.NativePlatform.current();
        Path source=root.resolve("check.cpp"),exe=root.resolve(platform.executable("check")),log=root.resolve("check.log");
        Files.writeString(source,"""
            #include "platform/SharedLibrary.hpp"
            #include <cassert>
            #include "FormulaProgram.hpp"
            int main(){
                easyknack::platform::SharedLibrary dll;assert(dll.open("%s"));
                auto abi=dll.symbol<unsigned(*)()>("easyknack_formula_abi");assert(abi&&abi()==7);
                auto sample=dll.symbol<void(*)(const float*,float*,const easyknack::FormulaContext*)>("easyknack_formula_sample");assert(sample);
                easyknack::FormulaContext context;float input[]{-2,3,1},output[]{99,99};sample(input,output,&context);assert(output[0]==-6&&output[1]==0);
                input[0]=2;sample(input,output,&context);assert(output[0]==6&&output[1]==1);
                input[2]=0;sample(input,output,&context);assert(output[1]==0);
                auto block=dll.symbol<void(*)(const float* const*,const unsigned*,float* const*,unsigned,const easyknack::FormulaContext*)>("easyknack_formula_block");assert(block);
                float audio[]{-1,2,3,-4},gain[]{2},trigger[]{1,1,0,1},a[4]{},b[4]{};
                const float* inputs[]{audio,gain,trigger};float* outputs[]{a,b};unsigned strides[]{1,0,1};block(inputs,strides,outputs,4,&context);
                assert(a[0]==-2&&a[1]==4&&a[2]==6&&a[3]==-8);assert(b[0]==0&&b[1]==1&&b[2]==0&&b[3]==0);
                easyknack::FormulaProgram preview;preview.read("%s",3,2);
                for(int i=0;i<1000;i++){float in[]{float(i-500)*.01f,float(i %% 7),float(i %% 2)},vm[2]{},native[2]{};preview.evaluate(in,vm);sample(in,native,&context);assert(vm[0]==native[0]&&vm[1]==native[1]);}
                bool rejected=false;try{preview.read("FORM1 1 1 jump 0 0 0 0 0",3,2);}catch(const std::invalid_argument&){rejected=true;}assert(rejected);
                dll.close();
            }
            """.formatted(library,program.bytecode()));
        var command=new ArrayList<>(List.of(compiler.toString(),"-std=c++17","-O2","-I",Path.of("native/audio-host/src").toAbsolutePath().toString(),source.toString(),"-o",exe.toString()));
        command.addAll(platform.compilerArchitectureFlags());
        if(platform.windows())command.add("-static");
        else if(platform.os()==com.vin.easyknack.NativePlatform.OperatingSystem.LINUX)command.add("-ldl");
        run(command,log);
        run(List.of(exe.toString()),log);
    }
    private static void run(List<String> command,Path log)throws Exception{
        var p=new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try{assertTrue(p.waitFor(60,TimeUnit.SECONDS));assertEquals(0,p.exitValue(),Files.readString(log));}finally{if(p.isAlive())p.destroyForcibly();}
    }
}
