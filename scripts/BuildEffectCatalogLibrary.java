package com.vin.easyknack.ui;

import java.nio.file.*;
import java.util.*;
import javax.swing.SwingUtilities;
import com.vin.easyknack.document.KnackDocumentCodec;
import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.binding.*;
import com.vingame.glswing.node.composite.*;
import com.vingame.glswing.node.document.*;
import com.vingame.glswing.node.model.*;

/** Read-only import of an authored test setup plus portable catalog examples. */
public class BuildEffectCatalogLibrary {
    static final Map<String,GLNodeGraphAsset> assets=new LinkedHashMap<>();
    static final List<GLNodeGraphAsset> top=new ArrayList<>();
    static int sequence;
    static GLNodeGraphAsset libraryRoot;
    static List<EditorTemplates.Template> templates=List.of();
    static String id(){return "effect-catalog-"+(++sequence);}
    static Map<String,GLNodeValue> meta(String title){return new HashMap<>(Map.of("easyknack.title",GLNodeValue.of(title),"easyknack.kind",GLNodeValue.of("AUDIO"),"easyknack.category",GLNodeValue.of("EFFECT")));}
    static final class Graph {
        final GLNodeGraph graph=new GLNodeGraph();final Map<GLNodeId,GLNodeViewState> views=new LinkedHashMap<>();
        GLGraphNode add(BasicNode d,Object... args){var p=new HashMap<>(d.defaults());for(int i=0;i<args.length;i+=2)p.put((String)args[i],GLNodeValue.of(args[i+1]));return add(new GLGraphNode(GLNodeId.random(),d.registration().id(),p));}
        GLGraphNode add(GLGraphNode n){graph.edit("Catalog",e->e.addNode(n));views.put(n.id(),new GLNodeViewState(views.size()*280,80));return n;}
        void wire(GLGraphNode a,String out,GLGraphNode b,String in){graph.edit("Catalog",e->e.addConnection(new GLGraphConnection(GLNodeConnectionId.random(),new GLNodeEndpoint(a.id(),out),new GLNodeEndpoint(b.id(),in))));}
    }
    static GLNodeGraphAsset asset(String title,Graph g,List<GLCompositePortMapping> ports,Map<String,GLNodeValue> extra){
        String id=id();var m=meta(title);m.putAll(extra);return new GLNodeGraphAsset(id,1,GLNodeGraphAssetKind.COMPOSITE,g.graph.snapshot(),new GLNodeEditorViewState(g.views),m,new GLCompositeNodeDescriptor("easyknack.group."+id,id,1,ports));
    }
    record Control(String name,double value,double low,double high){}
    static GLCompositePortPresentation editor(Control c){return new GLCompositePortPresentation(GLNodeInputEditorRegistry.SLIDER,true,Map.of("default",GLNodeValue.of(c.value),"minimum",GLNodeValue.of(c.low),"maximum",GLNodeValue.of(c.high),"minimumEnabled",GLNodeValue.of(true),"maximumEnabled",GLNodeValue.of(true)));}
    static GLCompositePortMapping input(String name,SignalCategory type,GLGraphNode n,String key){return new GLCompositePortMapping(GLNodePortDescriptor.input(name,type.valueTypeId(),false,1),n==null?null:new GLNodeEndpoint(n.id(),key));}
    static GLCompositePortMapping control(Control c,GLGraphNode n){return new GLCompositePortMapping(GLNodePortDescriptor.input(c.name,SignalCategory.VALUE.valueTypeId(),false,1),n==null?null:new GLNodeEndpoint(n.id(),c.name),editor(c));}
    static GLCompositePortMapping output(String name,SignalCategory type,GLGraphNode n,String key){return new GLCompositePortMapping(GLNodePortDescriptor.output(name,type.valueTypeId()),n==null?null:new GLNodeEndpoint(n.id(),key));}
    static GLNodeGraphAsset formula(String title,String code,Control... controls){
        var ports=new ArrayList<GLCompositePortMapping>();ports.add(FormulaGroups.normalize(output("result",SignalCategory.AUDIO,null,"")));ports.add(FormulaGroups.normalize(input("signal",SignalCategory.AUDIO,null,"")));
        for(var c:controls)ports.add(FormulaGroups.normalize(control(c,null)));
        var a=asset(title,new Graph(),ports,Map.of(FormulaGroups.MARKER,GLNodeValue.of(true),FormulaGroups.MARKER+".version",GLNodeValue.of(3),FormulaGroups.RATE,GLNodeValue.of("audio")));
        a=FormulaGroups.accept(a,code);assets.put(a.id(),a);return a;
    }
    static void keep(GLNodeGraphAsset a){assets.put(a.id(),a);top.add(a);}
    static void spectral(String title,String code,boolean zeroPhase,Control... controls){
        var f=formula("Internal - "+title,code,controls);var g=new Graph();var ctx=g.add(new BinContextNode());var fn=g.add(new GLGraphNode(GLNodeId.random(),f.compositeDescriptor().nodeTypeId(),Map.of()));var out=g.add(new BinOutputNode(),"mode","polar");
        g.wire(ctx,"magnitude",fn,"signal");g.wire(fn,"result",out,"a");if(!zeroPhase)g.wire(ctx,"phase",out,"b");
        var ports=new ArrayList<GLCompositePortMapping>();ports.add(output("out",SignalCategory.SPECTRUM,out,"spectrum"));ports.add(input("spectrum",SignalCategory.SPECTRUM,ctx,"spectrum"));for(var c:controls)ports.add(control(c,fn));
        var a=asset(title+" - Spectral",g,ports,Map.of(SpectralGroups.MARKER,GLNodeValue.of(true),"easyknack.kind",GLNodeValue.of("SPECTRUM")));assets.put(a.id(),a);
        audioSpectrum(title,a,controls);
    }
    static void audioSpectrum(String title,GLNodeGraphAsset spectral,Control... controls){
        var g=new Graph();var fft=g.add(new SpectrumNode(),"size",title.startsWith("22")?"256":"2048","synchronous",true,"channel","all","window","hann","overlap",.75);var s=g.add(new GLGraphNode(GLNodeId.random(),spectral.compositeDescriptor().nodeTypeId(),Map.of()));var ifft=g.add(new IFFTNode());g.wire(fft,"analysis",s,"spectrum");g.wire(s,"out",ifft,"spectrum");
        var ports=new ArrayList<GLCompositePortMapping>();ports.add(output("out",SignalCategory.AUDIO,ifft,"out"));ports.add(input("audio-in",SignalCategory.AUDIO,fft,"audio-in"));for(var c:controls)ports.add(control(c,s));keep(asset(title,g,ports,Map.of()));
    }
    static void blurStandard(){
        var g=new Graph();var blur=g.add(new SpectrumBlurNode(),"variant","standard","width",2.);var ports=List.of(output("out",SignalCategory.SPECTRUM,blur,"out"),input("spectrum",SignalCategory.SPECTRUM,blur,"spectrum"),new GLCompositePortMapping(GLNodePortDescriptor.input("width",SignalCategory.VALUE.valueTypeId(),false,1),new GLNodeEndpoint(blur.id(),"width"),editor(new Control("width",2,0,128))));
        var a=asset("19a Standard Blur - Spectrum",g,ports,Map.of("easyknack.kind",GLNodeValue.of("SPECTRUM")));assets.put(a.id(),a);audioSpectrum("19a Standard Magnitude Blur",a,new Control("width",2,0,128));
    }
    static void whisper(){
        var g=new Graph();var ctx=g.add(new BinContextNode());var random=g.add(new BinRandomNode(),"by-bin",true,"by-frame",true,"seed",17.);var scale=g.add(new MathNode(),"operation","multiply","b",2*Math.PI);var shift=g.add(new MathNode(),"operation","add","b",-Math.PI);var out=g.add(new BinOutputNode(),"mode","polar");
        g.wire(ctx,"magnitude",out,"a");g.wire(random,"out",scale,"a");g.wire(scale,"audio-out",shift,"a");g.wire(shift,"audio-out",out,"b");
        var a=asset("22b Uniform Phase Randomization - Spectral",g,List.of(output("out",SignalCategory.SPECTRUM,out,"spectrum"),input("spectrum",SignalCategory.SPECTRUM,ctx,"spectrum")),Map.of(SpectralGroups.MARKER,GLNodeValue.of(true),"easyknack.kind",GLNodeValue.of("SPECTRUM")));assets.put(a.id(),a);audioSpectrum("22b Whisperization - uniform random phase",a);
    }
    static final String SCRAMBLE_TITLE="20 Spectral Scrambling";
    static void scramble(){
        var minimum=new Control("minimumHz",0,0,24000);
        var maximum=new Control("maximumHz",24000,0,24000);
        var seed=new Control("seed",0,0,16777213);
        var vary=new Control("varyByFrame",0,0,1);
        var width=new Control("width",.2,0,1);
        var wipe=new Control("wipe",1,0,1);
        var selector=formula("Internal - Local scramble selection", """
            result = binIndex;
            if (binIndex > 0 && binPosition > 0 && binPosition < 1) {
                int nyquist = (int) round(binIndex / (double) binPosition);
                double binHz = sampleRate / (2 * nyquist);
                int first = (int) max(1.0, ceil(min((double) minimumHz, (double) maximumHz) / binHz));
                int last = (int) min(nyquist - 1, floor(max((double) minimumHz, (double) maximumHz) / binHz));
                if (binIndex >= first && binIndex <= last && last > first) {
                    int count = last - first + 1;
                    int stride = 1 + (int) floor(strideRandom * (count - 1));
                    int a = stride;
                    int b = count;
                    for (int j = 0; j < 24; j++) {
                        if (b != 0) {
                            int remainder = a % b;
                            a = b;
                            b = remainder;
                        }
                    }
                    // Rank the destinations once each. Source draws are independent.
                    if (a != 1) stride = count - 1;
                    double orderDraw = signal;
                    double sourceDraw = fixedSource;
                    if (varyByFrame >= 0.5) {
                        orderDraw = frameRandom;
                        sourceDraw = frameSource;
                    }
                    int target = (int) binIndex;
                    int shift = (int) floor(orderDraw * count);
                    int rank = (stride * (target - first) + shift) % count;
                    int affected = (int) floor(clamp((double) wipe, 0.0, 1.0) * count);
                    if (rank < affected) {
                        int radius = (int) floor(clamp((double) width, 0.0, 1.0) * (nyquist - 1));
                        int low = max(first, target - radius);
                        int high = min(last, target + radius);
                        // Match PV_BinScramble's upper-exclusive draw.
                        result = low + (int) floor(sourceDraw * (high - low));
                    }
                }
            }
            """,minimum,maximum,vary,width,wipe,new Control("binIndex",0,0,32768),new Control("binPosition",0,0,1),
            new Control("strideRandom",0,0,1),new Control("frameRandom",0,0,1),
            new Control("fixedSource",0,0,1),new Control("frameSource",0,0,1));
        var spectralGraph=new Graph();
        var context=spectralGraph.add(new BinContextNode());
        var select=spectralGraph.add(new GLGraphNode(GLNodeId.random(),selector.compositeDescriptor().nodeTypeId(),Map.of()));
        var reader=spectralGraph.add(new BinReadNode());
        var out=spectralGraph.add(new BinOutputNode());
        var seedRelay=spectralGraph.add(new MathNode(),"operation","add","b",0.);
        var strideSeed=spectralGraph.add(new MathNode(),"operation","add","b",1.);
        var sourceSeed=spectralGraph.add(new MathNode(),"operation","add","b",2.);
        var stride=spectralGraph.add(new BinRandomNode(),"by-bin",false,"by-frame",false);
        var fixed=spectralGraph.add(new BinRandomNode(),"by-bin",false,"by-frame",false);
        var frame=spectralGraph.add(new BinRandomNode(),"by-bin",false,"by-frame",true);
        var fixedSource=spectralGraph.add(new BinRandomNode(),"by-bin",true,"by-frame",false);
        var frameSource=spectralGraph.add(new BinRandomNode(),"by-bin",true,"by-frame",true);
        spectralGraph.wire(seedRelay,"audio-out",strideSeed,"a");
        spectralGraph.wire(strideSeed,"audio-out",stride,"seed");
        spectralGraph.wire(seedRelay,"audio-out",fixed,"seed");
        spectralGraph.wire(seedRelay,"audio-out",frame,"seed");
        spectralGraph.wire(seedRelay,"audio-out",sourceSeed,"a");
        spectralGraph.wire(sourceSeed,"audio-out",fixedSource,"seed");
        spectralGraph.wire(sourceSeed,"audio-out",frameSource,"seed");
        spectralGraph.wire(stride,"out",select,"strideRandom");
        spectralGraph.wire(fixed,"out",select,"signal");
        spectralGraph.wire(frame,"out",select,"frameRandom");
        spectralGraph.wire(fixedSource,"out",select,"fixedSource");
        spectralGraph.wire(frameSource,"out",select,"frameSource");
        spectralGraph.wire(context,"index",select,"binIndex");
        spectralGraph.wire(context,"position",select,"binPosition");
        spectralGraph.wire(select,"result",reader,"index");
        spectralGraph.wire(reader,"real",out,"a");
        spectralGraph.wire(reader,"imaginary",out,"b");
        var ports=new ArrayList<GLCompositePortMapping>();
        ports.add(input("spectrum",SignalCategory.SPECTRUM,context,"spectrum").withEndpoints(List.of(
            new GLNodeEndpoint(context.id(),"spectrum"),new GLNodeEndpoint(reader.id(),"spectrum"))));
        ports.add(output("out",SignalCategory.SPECTRUM,out,"spectrum"));
        for(var c:List.of(minimum,maximum,vary,width,wipe))ports.add(control(c,select));
        ports.add(new GLCompositePortMapping(GLNodePortDescriptor.input("seed",SignalCategory.VALUE.valueTypeId(),false,1),
            new GLNodeEndpoint(seedRelay.id(),"a"),editor(seed)));
        var spectral=asset("Internal - Scramble spectrum",spectralGraph,ports,Map.of(
            SpectralGroups.MARKER,GLNodeValue.of(true),SpectralGroups.SKIP_EMPTY,GLNodeValue.of("false"),
            "easyknack.kind",GLNodeValue.of("SPECTRUM")));
        assets.put(spectral.id(),spectral);
        audioSpectrum(SCRAMBLE_TITLE,spectral,minimum,maximum,seed,vary,width,wipe);
    }
    static void stochasticBins(){
        var count=new Control("count",32,0,32767);var minimum=new Control("minimum",20,0,24000);var maximum=new Control("maximum",20000,0,24000);var seed=new Control("seed",0,0,16777215);var variation=new Control("amplitudeVariation",0,0,1);
        var selector=formula("Internal - Exact K affine bin selector", """
            result = 0;
            if (binIndex > 0 && binPosition > 0) {
                double width = sampleRate * binPosition / (2 * binIndex);
                int first = (int) max(1.0, ceil(max(0.0, min((double) minimum, (double) maximum)) / width));
                int last = (int) min(floor(sampleRate / (2 * width)) - 1, floor(max((double) minimum, (double) maximum) / width));
                int m = max(1, last - first + 1);
                int k = (int) clamp(floor(count), 0.0, (double) m);
                int a = 1 + (int) floor(strideRandom * m);
                int x = a;
                int y = m;
                for (int j = 0; j < 24; j++) {
                    if (y != 0) {
                        int r = x % y;
                        x = y;
                        y = r;
                    }
                }
                if (x != 1) a = 1;
                int offset = (int) floor(signal * m);
                int rank = (a * ((int) binIndex - first) + offset) % m;
                if (binIndex >= first && binIndex <= last && rank < k) {
                    result = 512 * (1 - clamp(amplitudeVariation, 0.0, 1.0) * amplitudeRandom) / sqrt(max(1, k));
                }
            }
            """,count,minimum,maximum,variation,new Control("binIndex",0,0,32768),new Control("binPosition",0,0,1),new Control("strideRandom",0,0,1),new Control("amplitudeRandom",0,0,1));
        var g=new Graph();var ctx=g.add(new BinContextNode());var fn=g.add(new GLGraphNode(GLNodeId.random(),selector.compositeDescriptor().nodeTypeId(),Map.of()));
        var randoms=new ArrayList<GLGraphNode>();
        for(int j=0;j<4;j++){
            var r=g.add(new BinRandomNode(),"by-bin",j>=2,"by-frame",true);randoms.add(r);
        }
        // A shared Seed input fans out via offset nodes, keeping random streams distinct.
        // Use a Math relay so Seed remains one ordinary, editable group input.
        var relay=g.add(new MathNode(),"operation","add","b",0.);
        for(int j=0;j<4;j++){
            var add=g.add(new MathNode(),"operation","add","b",(double)j);g.wire(relay,"audio-out",add,"a");g.wire(add,"audio-out",randoms.get(j),"seed");
        }
        g.wire(randoms.get(0),"out",fn,"signal");g.wire(randoms.get(1),"out",fn,"strideRandom");g.wire(randoms.get(3),"out",fn,"amplitudeRandom");g.wire(ctx,"index",fn,"binIndex");g.wire(ctx,"position",fn,"binPosition");
        var scale=g.add(new MathNode(),"operation","multiply","b",2*Math.PI);var phase=g.add(new MathNode(),"operation","add","b",-Math.PI);g.wire(randoms.get(2),"out",scale,"a");g.wire(scale,"audio-out",phase,"a");
        var out=g.add(new BinOutputNode(),"mode","polar");g.wire(fn,"result",out,"a");g.wire(phase,"audio-out",out,"b");
        var ports=new ArrayList<GLCompositePortMapping>();ports.add(output("out",SignalCategory.SPECTRUM,out,"spectrum"));ports.add(input("spectrum",SignalCategory.SPECTRUM,ctx,"spectrum"));
        for(var c:List.of(count,minimum,maximum,variation))ports.add(control(c,fn));
        ports.add(new GLCompositePortMapping(GLNodePortDescriptor.input("seed",SignalCategory.VALUE.valueTypeId(),false,1),new GLNodeEndpoint(relay.id(),"a"),editor(seed)));
        var spectral=asset("Internal - Stochastic Bin Synthesis",g,ports,Map.of(SpectralGroups.MARKER,GLNodeValue.of(true),"easyknack.kind",GLNodeValue.of("SPECTRUM")));assets.put(spectral.id(),spectral);
        g=new Graph();var clock=g.add(new SpectrumNode(),"size","2048","synchronous",true,"channel","all","window","hann","overlap",.75);
        var s=g.add(new GLGraphNode(GLNodeId.random(),spectral.compositeDescriptor().nodeTypeId(),Map.of()));var ifft=g.add(new IFFTNode());g.wire(clock,"analysis",s,"spectrum");g.wire(s,"out",ifft,"spectrum");
        ports=new ArrayList<>();ports.add(output("out",SignalCategory.AUDIO,ifft,"out"));for(var c:List.of(count,minimum,maximum,seed,variation))ports.add(control(c,s));
        keep(asset("34 Stochastic Bin Synthesis",g,ports,Map.of()));
    }
    static void digitalArtifacts(){
        var depth=new Control("depthSamples",.5,0,2);
        var seed=new Control("seed",0,0,16777215);
        var rate=new Control("periodicHz",0,0,2000);
        var jitterGraph=new Graph();
        var formulaPorts=new ArrayList<GLCompositePortMapping>();
        formulaPorts.add(FormulaGroups.normalize(output("result",SignalCategory.AUDIO,null,"")));
        formulaPorts.add(FormulaGroups.normalize(input("history",SignalCategory.HISTORY,null,"")));
        for(var c:List.of(depth,seed,rate))formulaPorts.add(FormulaGroups.normalize(control(c,null)));
        var jitter=asset("Internal - Jitter from buffer",new Graph(),formulaPorts,Map.of(
            FormulaGroups.MARKER,GLNodeValue.of(true),FormulaGroups.MARKER+".version",GLNodeValue.of(3),FormulaGroups.RATE,GLNodeValue.of("audio")));
        jitter=FormulaGroups.accept(jitter,"""
            double depth = clamp((double) depthSamples, 0.0, 2.0);
            double offset = depth * rand(-1, 1, floor(seed));
            if (periodicHz > 0) {
                offset = depth * sin(tau * (double) samplePosition * periodicHz / sampleRate);
            }
            result = history.read((double) history.end - 4.0 + offset, Zero, Linear);
            """);
        assets.put(jitter.id(),jitter);
        var buffer=jitterGraph.add(new HistoryBufferNode(),"seconds",.02);
        var reader=jitterGraph.add(new GLGraphNode(GLNodeId.random(),jitter.compositeDescriptor().nodeTypeId(),Map.of()));
        jitterGraph.wire(buffer,"history",reader,"history");
        var ports=new ArrayList<GLCompositePortMapping>();
        ports.add(input("audio-in",SignalCategory.AUDIO,buffer,"audio-in"));
        ports.add(output("out",SignalCategory.AUDIO,reader,"result"));
        for(var c:List.of(depth,seed,rate))ports.add(control(c,reader));
        keep(asset("07A Sampling Jitter",jitterGraph,ports,Map.of()));

        keep(formula("08 PCM Bit Flipping", """
            int pcm = (int) clamp(round((double) signal * 32768.0), -32768.0, 32767.0);
            if (rand(0, 1, floor(seed)) < probability) {
                int word = pcm;
                if (word < 0) word += 65536;
                int selected = (int) clamp(floor(bit), 0.0, 15.0);
                int pattern = (int) clamp(floor(mask), 0.0, 65535.0);
                if (pattern == 0) pattern = (int) pow(2.0, selected);
                int place = 1;
                // XOR on 16 integer bits using division and parity.
                for (int i = 0; i < 16; i++) {
                    if ((pattern / place) % 2 == 1) {
                        if ((word / place) % 2 == 0) word += place;
                        else word -= place;
                    }
                    place *= 2;
                }
                pcm = word;
                if (pcm >= 32768) pcm -= 65536;
            }
            result = pcm / 32768.0;
            """,new Control("bit",7,0,15),new Control("mask",0,0,65535),
            new Control("probability",.01,0,1),seed));
    }
    static final String[] ABLINGER_BANDS={"A","ASharp","B","C","CSharp","D","DSharp","E","F","FSharp","G","GSharp"};
    static void ablinger(){
        var reference=new Control("referenceHz",440,1,20000);
        var classifier=formula("Internal - Ablinger pitch class", "double note = 0;\nif (signal > 0) note = floor(12 * log((double) signal / max(1.0, min(20000.0, (double) referenceHz))) / log(2.0) + 0.5);\nresult = (float) (note - 12 * floor(note / 12));",reference);
        var spectralGraph=new Graph();var ctx=spectralGraph.add(new BinContextNode());
        var classifierNode=spectralGraph.add(new GLGraphNode(GLNodeId.random(),classifier.compositeDescriptor().nodeTypeId(),Map.of()));
        spectralGraph.wire(ctx,"frequency",classifierNode,"signal");
        var ports=new ArrayList<GLCompositePortMapping>();
        for(int i=0;i<12;i++){
            var mask=formula("Internal - Ablinger mask "+ABLINGER_BANDS[i],"result = 0;\nif (classIndex == "+i+") result = signal;",new Control("classIndex",0,0,11));
            var fn=spectralGraph.add(new GLGraphNode(GLNodeId.random(),mask.compositeDescriptor().nodeTypeId(),Map.of()));
            spectralGraph.wire(ctx,"magnitude",fn,"signal");spectralGraph.wire(classifierNode,"result",fn,"classIndex");
            var out=spectralGraph.add(new BinOutputNode(),"mode","polar");
            spectralGraph.wire(fn,"result",out,"a");spectralGraph.wire(ctx,"phase",out,"b");
            ports.add(output("band"+i,SignalCategory.SPECTRUM,out,"spectrum"));
        }
        ports.add(input("spectrum",SignalCategory.SPECTRUM,ctx,"spectrum"));ports.add(control(reference,classifierNode));
        var spectral=asset("Internal - Ablinger 12-way spectral partition",spectralGraph,ports,Map.of(SpectralGroups.MARKER,GLNodeValue.of(true),"easyknack.kind",GLNodeValue.of("SPECTRUM")));assets.put(spectral.id(),spectral);
        var g=new Graph();var fft=g.add(new SpectrumNode(),"size","16384","synchronous",true,"channel","all","window","hann","overlap",.75,"remove-dc",false);
        var partition=g.add(new GLGraphNode(GLNodeId.random(),spectral.compositeDescriptor().nodeTypeId(),Map.of()));g.wire(fft,"analysis",partition,"spectrum");
        ports=new ArrayList<>();
        for(int i=0;i<12;i++){var ifft=g.add(new IFFTNode());g.wire(partition,"band"+i,ifft,"spectrum");ports.add(output(ABLINGER_BANDS[i],SignalCategory.AUDIO,ifft,"out"));}
        var full=g.add(new IFFTNode());g.wire(fft,"analysis",full,"spectrum");ports.add(output("reference-out",SignalCategory.AUDIO,full,"out"));
        ports.add(input("audio-in",SignalCategory.AUDIO,fft,"audio-in"));ports.add(control(reference,partition));
        var splitter=asset("29 Ablinger - Complementary Band Splitter",g,ports,Map.of());keep(splitter);
        g=new Graph();var noise=g.add(new NoiseNode(),"seed",0.);var split=g.add(new GLGraphNode(GLNodeId.random(),splitter.compositeDescriptor().nodeTypeId(),Map.of()));g.wire(noise,"audio-out",split,"audio-in");
        ports=new ArrayList<>();for(var band:ABLINGER_BANDS)ports.add(output(band,SignalCategory.AUDIO,split,band));
        ports.add(output("reference-out",SignalCategory.AUDIO,split,"reference-out"));ports.add(control(reference,split));ports.add(control(new Control("seed",0,-1,16777215),noise));
        keep(asset("29 Ablinger - Complementary White Noise",g,ports,Map.of()));
    }
    static GLNodeGraphDocument document(){var root=new GLNodeGraphAsset("effect-catalog.root",1,GLNodeGraphAssetKind.PROJECT,new GLNodeGraph().snapshot(),GLNodeEditorViewState.empty(),Map.of(DocumentSettings.PRESERVE,GLNodeValue.of(true),DocumentSettings.EXPERIMENTAL,GLNodeValue.of(true),EditorTemplates.KEY,GLNodeValue.of(templates.stream().map(t->t.value().toJavaValue()).toList())),null);return new GLNodeGraphDocument(libraryRoot==null?root:libraryRoot,assets,List.of());}
    static String validate(GLNodeGraphAsset a,GLNodeGraphDocument library){
        var g=new Graph();var source=g.add(new NoiseNode(),"seed",17.);var node=g.add(new GLGraphNode(GLNodeId.random(),a.compositeDescriptor().nodeTypeId(),Map.of()));
        for(var p:a.compositeDescriptor().portMappings())if(p.publicPort().direction()==GLPortDirection.INPUT&&(p.publicPort().valueTypeId().equals(SignalCategory.AUDIO.valueTypeId())||Set.of("audio-in","signal","modulator","MOD").contains(p.publicPort().id())))g.wire(source,"audio-out",node,p.publicPort().id());
        var port=a.compositeDescriptor().portMappings().stream().filter(p->p.publicPort().direction()==GLPortDirection.OUTPUT&&(p.publicPort().valueTypeId().equals(SignalCategory.AUDIO.valueTypeId())||p.publicPort().valueTypeId().equals(SignalCategory.VALUE.valueTypeId()))).findFirst().orElseThrow();
        var out=g.add(new OutputNode());g.wire(node,port.publicPort().id(),out,"audio-in");
        var root=new GLNodeGraphAsset("check",1,GLNodeGraphAssetKind.PROJECT,g.graph.snapshot(),new GLNodeEditorViewState(g.views),Map.of(DocumentSettings.EXPERIMENTAL,GLNodeValue.of(true)),null);
        try(var controller=new WorkspaceController()){controller.openDocument("Catalog check",new GLNodeGraphDocument(root,library.embeddedAssets(),List.of()));String graph=controller.audioGraph();if(!graph.startsWith("GRAPH "))throw new IllegalStateException(graph);return graph;}
    }
    static void removeOldScramble(GLNodeGraphDocument existing,Map<String,GLNodeGraphAsset> retained){
        // Remove the previous catalog entry and its private helpers only if unreferenced elsewhere.
        for(String title:List.of(SCRAMBLE_TITLE,"Internal - Scramble spectrum","Internal - Scramble permutation")){
            var matches=retained.values().stream().filter(a->a.compositeDescriptor()!=null
                && new NodeState(a.metadata()).text("easyknack.title","").equals(title)).toList();
            if(matches.size()>1)throw new IllegalArgumentException("Ambiguous existing group: "+title);
            if(matches.isEmpty())continue;
            var old=matches.get(0);
            String type=old.compositeDescriptor().nodeTypeId();
            boolean referenced=java.util.stream.Stream.concat(java.util.stream.Stream.of(existing.root()),retained.values().stream())
                .anyMatch(a->a.graph().nodes().stream().anyMatch(n->n.typeId().equals(type)));
            if(referenced&&title.equals(SCRAMBLE_TITLE))throw new IllegalArgumentException("Group 20 is in use");
            if(!referenced)retained.remove(old.id());
        }
    }
    public static void main(String[] args)throws Exception{
        if(args.length>=3&&Set.of("--append-stochastic","--append-digital-artifacts","--append-scramble").contains(args[0])){
            var codec=new KnackDocumentCodec();GLNodeGraphDocument existing;
            try(var in=Files.newInputStream(Path.of(args[1]))){existing=NodeDocuments.prepare(codec.read(in,codec.currentSchemaVersion()));}
            switch(args[0]){
                case "--append-stochastic" -> stochasticBins();
                case "--append-digital-artifacts" -> digitalArtifacts();
                case "--append-scramble" -> scramble();
            }
            var titles=top.stream().map(a->new NodeState(a.metadata()).text("easyknack.title","")).toList();
            var retained=new LinkedHashMap<>(existing.embeddedAssets());
            if(args[0].equals("--append-scramble"))removeOldScramble(existing,retained);
            if(retained.values().stream().anyMatch(a->titles.contains(new NodeState(a.metadata()).text("easyknack.title",""))))
                throw new IllegalArgumentException("An added group already exists");
            var addition=GroupImport.copyMany(ExampleLayout.arrange(document()),top.stream().map(GLNodeGraphAsset::id).toList(),"Effect Catalog");
            assets.clear();assets.putAll(retained);for(var a:addition.assets())assets.put(a.id(),a);
            top.clear();top.addAll(addition.selected());libraryRoot=existing.root();
            finish(Path.of(args[2]),args.length>3?args[3]:null);System.exit(0);
        }
        if(args.length>=2&&args[0].equals("--stochastic")){stochasticBins();finish(Path.of(args[1]),args.length>2?args[2]:null);System.exit(0);}
        if(args.length>=2&&args[0].equals("--ablinger")){ablinger();finish(Path.of(args[1]),args.length>2?args[2]:null);System.exit(0);}

        if(Path.of(args[0]).toAbsolutePath().normalize().equals(Path.of(args[1]).toAbsolutePath().normalize()))throw new IllegalArgumentException("Source and output must differ");
        var sourceHash=java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(Path.of(args[0])));
        var codec=new KnackDocumentCodec();GLNodeGraphDocument source;try(var in=Files.newInputStream(Path.of(args[0]))){source=NodeDocuments.prepare(codec.read(in,codec.currentSchemaVersion()));}
        var selected=new LinkedHashMap<String,String>();
        selected.put("Dottoro Flanger","11 Flanger - original setup");selected.put("Dottoro Chorus","10 Chorus - original setup");selected.put("Buffer-Noise","12 Buffer Noise - original setup");selected.put("FFT-Blur","19b Extended Logarithmic Blur");selected.put("Time Shuffling","15 Time Shuffling - two readers");selected.put("Granulation","16 Granulation - original group");selected.put("Whisperization","22a Original Phase and Magnitude Variation");selected.put("Ring Modulator","09 Ring and Amplitude Modulation");selected.put("Freq MOD","12 Variable Speed Modulation");selected.put("Phase MOD","07 Position Modulation - external modulator");selected.put("Partial Noise","32a Partial and Residual Processing");selected.put("Residual Model Noise","32b Whole-Spectrum Noise Envelope");selected.put("Time Warping","Extra - Frequency Warping");selected.put("Distortion","Extra - Original DAFx Waveshapers");
        var originals=new ArrayList<GLNodeGraphAsset>();
        for(var e:selected.entrySet())originals.add(source.embeddedAssets().values().stream().filter(a->a.compositeDescriptor()!=null&&!SpectralGroups.spectral(a)&&new NodeState(a.metadata()).text("easyknack.title","").equals(e.getKey())).findFirst().orElseThrow());
        var copy=GroupImport.copyMany(source,originals.stream().map(GLNodeGraphAsset::id).toList(),"Effect Catalog");templates=copy.templates();for(var a:copy.assets())assets.put(a.id(),a);
        var names=new ArrayList<>(selected.values());for(int i=0;i<originals.size();i++){
            var a=copy.selected().get(i);var m=new HashMap<>(a.metadata());m.put("easyknack.title",GLNodeValue.of(names.get(i)));keep(new GLNodeGraphAsset(a.id(),a.version(),a.kind(),a.graph(),a.viewState(),m,a.compositeDescriptor()));
        }
        var gain=new Control("gain",4,1,100);var limit=new Control("threshold",1,.001,4);
        keep(formula("01 Hard Clipping","result = clamp(gain * signal, -threshold, threshold);",gain,limit));
        keep(formula("02 Soft Clipping - tanh","result = (float) tanh((double) gain * signal);",gain));
        keep(formula("03 Asymmetric Clipping","result = clamp(gain * signal, min(lower, upper), max(lower, upper));",gain,new Control("lower",-.8,-4,0),new Control("upper",.3,0,4)));
        keep(formula("04 Wavefolding - triangular","float x = gain * signal / threshold;\nfloat p = x + 1;\np -= 4 * floor(p / 4);\nresult = threshold * (1 - abs(p - 2));",gain,limit));
        keep(formula("13 Dropout - Bernoulli starts","state double remaining = 0;\nif (remaining <= 0 && rand(0, 1) < rate / sampleRate) remaining = durationMs * sampleRate / 1000;\nresult = signal;\nif (remaining > 0) result = 0;\nremaining -= 1;",new Control("rate",5,0,1000),new Control("durationMs",20,.1,1000)));
        spectral("17 Spectral Gate - hard threshold","result = signal;\nif (signal < threshold) result = 0;",false,new Control("threshold",5,0,1024));
        spectral("18 Spectral Contrast - fixed reference","result = (float) (reference * pow(max(0.0, (double) signal / reference), exponent));",false,new Control("reference",512,.0001,65536),new Control("exponent",2,.01,8));
        spectral("23 Robotization - zero phase","result = signal;",true);
        blurStandard();whisper();ablinger();stochasticBins();digitalArtifacts();scramble();
        finish(Path.of(args[1]),args.length>2?args[2]:null);
        if(!Arrays.equals(sourceHash,java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(Path.of(args[0])))))throw new AssertionError("Source document changed");
        System.exit(0);
    }
    static void finish(Path output,String hostPath)throws Exception{
        var codec=new KnackDocumentCodec();
        var library=NodeDocuments.prepare(document());var programs=new LinkedHashMap<String,String>();final var checkingLibrary=library;
        SwingUtilities.invokeAndWait(()->{for(var a:top){var title=new NodeState(a.metadata()).text("easyknack.title",a.id());programs.put(title,validate(a,checkingLibrary));System.out.println("Compiled: "+title);}});
        Files.createDirectories(output.toAbsolutePath().getParent());
        if(libraryRoot==null)library=ExampleLayout.arrange(library);try(var out=Files.newOutputStream(output,StandardOpenOption.CREATE_NEW)){codec.write(DocumentSettings.forSave(library),out);}
        try(var in=Files.newInputStream(output)){var restored=NodeDocuments.prepare(codec.read(in,codec.currentSchemaVersion()));if(restored.embeddedAssets().size()!=library.embeddedAssets().size())throw new AssertionError("Lost groups");}
        if(hostPath!=null){try(var host=new com.vin.easyknack.audio.AudioHostClient()){host.start(Path.of(hostPath),true);for(var e:programs.entrySet()){if(!host.command(e.getValue()).equals("OK"))throw new AssertionError(e.getKey());System.out.println("Host accepted: "+e.getKey());}}}
        Files.writeString(output.resolveSibling("groups.txt"),String.join("\n",programs.keySet())+"\n");
        System.out.println("Saved "+top.size()+" examples and "+library.embeddedAssets().size()+" total groups: "+output);
    }
}
