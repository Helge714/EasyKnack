package com.vin.easyknack.ui;
import java.nio.file.*;
import java.util.*;
import javax.swing.SwingUtilities;
import com.vin.easyknack.document.KnackDocumentCodec;
import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.model.*;
import com.vingame.glswing.node.document.*;
import com.vingame.glswing.node.binding.*;

/** Offline complementarity regression for the generated, importable Ablinger library. */
public final class TestAblingerCatalog {
    static String graph(GLNodeGraphDocument library,GLNodeGraphAsset splitter,String band){
        var g=new BuildEffectCatalogLibrary.Graph();var noise=g.add(new NoiseNode(),"seed",123.);
        var split=g.add(new GLGraphNode(GLNodeId.random(),splitter.compositeDescriptor().nodeTypeId(),Map.of()));g.wire(noise,"audio-out",split,"audio-in");
        var selected=split;String output=band;
        if(band.equals("difference")){
            selected=split;output=BuildEffectCatalogLibrary.ABLINGER_BANDS[0];
            for(int i=1;i<12;i++){var sum=g.add(new MathNode(),"operation","add");g.wire(selected,output,sum,"a");g.wire(split,BuildEffectCatalogLibrary.ABLINGER_BANDS[i],sum,"b");selected=sum;output="audio-out";}
            var difference=g.add(new MathNode(),"operation","subtract");g.wire(selected,output,difference,"a");g.wire(split,"reference-out",difference,"b");selected=difference;output="audio-out";
        }
        var sink=g.add(new OutputNode());g.wire(selected,output,sink,"audio-in");
        var root=new GLNodeGraphAsset("check",1,GLNodeGraphAssetKind.PROJECT,g.graph.snapshot(),new GLNodeEditorViewState(g.views),Map.of(DocumentSettings.EXPERIMENTAL,GLNodeValue.of(true)),null);
        try(var controller=new WorkspaceController()){controller.openDocument("Ablinger test",new GLNodeGraphDocument(root,library.embeddedAssets(),List.of()));return controller.audioGraph();}
    }
    public static void main(String[] args)throws Exception{
        var codec=new KnackDocumentCodec();GLNodeGraphDocument library;try(var in=Files.newInputStream(Path.of(args[0]))){library=NodeDocuments.prepare(codec.read(in,codec.currentSchemaVersion()));}
        var splitter=library.embeddedAssets().values().stream().filter(a->new NodeState(a.metadata()).text("easyknack.title","").equals("29 Ablinger - Complementary Band Splitter")).findFirst().orElseThrow();
        var programs=new LinkedHashMap<String,String>();SwingUtilities.invokeAndWait(()->{for(String b:BuildEffectCatalogLibrary.ABLINGER_BANDS)programs.put(b,graph(library,splitter,b));programs.put("reference-out",graph(library,splitter,"reference-out"));programs.put("difference",graph(library,splitter,"difference"));});
        var code=new StringBuilder("#include \"AudioGraph.hpp\"\n#include \"").append(Path.of("native/audio-host/tests/FilterMidiTest.hpp").toAbsolutePath().toString().replace('\\','/')).append("\"\n#include <cassert>\n#include <iostream>\nusing namespace easyknack;int main(){\n");
        for(var e:programs.entrySet()){
            code.append("{auto graph=AudioGraph::parse(").append(AdvancedSourceExportTest.quote(e.getValue())).append(");std::array<float,256> out{};double energy=0,peak=0;for(int b=0;b<400;b++){graph.process(out.data(),256,0,nullptr);if(b>128)for(float x:out){assert(std::isfinite(x));energy+=x*x;peak=std::max(peak,double(std::abs(x)));}}std::cout<<").append(AdvancedSourceExportTest.quote(e.getKey())).append("<<\" peak=\"<<peak<<\" energy=\"<<energy<<std::endl;");
            code.append(e.getKey().equals("difference")?"assert(peak<1.e-5&&energy<1.e-6);}":"assert(energy>1.e-4);}");
        }
        code.append("}\n");Files.writeString(Path.of(args[1]),code);System.exit(0);
    }
}
