package com.vin.easyknack.ui;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.vingame.glswing.node.document.*;
import com.vingame.glswing.node.binding.GLNodeEditorViewState;
import com.vingame.glswing.node.model.*;

class DocumentCompatibilityTest {
    @TempDir Path directory;
    private GLNodeGraphDocument missingDocument(){
        var id=GLNodeId.random();var node=new GLGraphNode(id,"test.missing",Map.of("amount",GLNodeValue.of(0.7)));
        var second=new GLGraphNode(GLNodeId.random(),"test.missing",Map.of("amount",GLNodeValue.of(0.3)));
        var wire=new GLGraphConnection(GLNodeConnectionId.random(),new GLNodeEndpoint(id,"out"),new GLNodeEndpoint(second.id(),"in"));
        var graph=new GLNodeGraphSnapshot(GLNodeGraphId.random(),0,List.of(node,second),List.of(wire));
        var port=Map.of("id","out","direction","OUTPUT","type","easyknack.value.signal","timing","CURRENT","maximum",Integer.MAX_VALUE);
        var metadata=Map.of(DocumentCompatibility.PLUGINS,GLNodeValue.of(Map.of("test.missing",Map.of("id","test_plugin","version","2","name","Test Plugin","ports",List.of(port,Map.of("id","in","direction","INPUT","type","easyknack.value.signal","timing","CURRENT","maximum",1))))));
        return new GLNodeGraphDocument(new GLNodeGraphAsset("root",1,GLNodeGraphAssetKind.PROJECT,graph,GLNodeEditorViewState.empty(),metadata),Map.of(),List.of());
    }
    @Test void reportsMissingPluginAndPreservesItsModelAndSavedContract()throws Exception{
        var document=missingDocument();assertTrue(DocumentCompatibility.warnings(document).get(0).contains("Test Plugin"));
        try(var files=new NodeDocuments()){
            var path=directory.resolve("missing.knack");files.write(path,document).toCompletableFuture().get(10,TimeUnit.SECONDS);
            var read=files.read(path).toCompletableFuture().get(10,TimeUnit.SECONDS);
            assertEquals(document.root().graph(),read.root().graph());assertEquals(document.root().metadata().get(DocumentCompatibility.PLUGINS),read.root().metadata().get(DocumentCompatibility.PLUGINS));
            var types=new GLNodeTypeRegistry();DocumentCompatibility.registerMissing(read,types);
            assertTrue(types.find("test.missing").orElseThrow().findPort("out").isPresent());
            SwingUtilities.invokeAndWait(()->{
                var controller=new WorkspaceController();try{
                    controller.openDocument("Missing plugin",read);
                    assertEquals(2,controller.workspace().editor().getNodes().size());
                    var captured=controller.snapshotDocument();assertEquals(document.root().graph().connections(),captured.root().graph().connections());assertEquals(document.root().graph().nodes(),captured.root().graph().nodes());
                    assertEquals(document.root().metadata().get(DocumentCompatibility.PLUGINS),captured.root().metadata().get(DocumentCompatibility.PLUGINS));
                }finally{controller.close();}
            });
        }
    }
    @Test void newSnapshotsRecordOnlyUsedPluginIdentitiesAndTheirPorts(){
        var document=missingDocument();var types=new GLNodeTypeRegistry();DocumentCompatibility.registerMissing(document,types);
        var dependencies=Map.of("test.missing",new com.vin.easyknack.plugins.PluginManager.Requirement("test_plugin","3","Test Plugin"),"unused.node",new com.vin.easyknack.plugins.PluginManager.Requirement("unused_plugin","1","Unused"));
        var root=document.root();var unstamped=new GLNodeGraphDocument(new GLNodeGraphAsset(root.id(),root.version(),root.kind(),root.graph(),root.viewState()),document.embeddedAssets(),List.of());
        var stamped=DocumentCompatibility.stamp(unstamped,types,dependencies);
        var saved=(GLNodeValue.MapValue)stamped.root().metadata().get(DocumentCompatibility.PLUGINS);
        assertEquals(Set.of("test.missing"),saved.values().keySet());
        var entry=(GLNodeValue.MapValue)saved.values().get("test.missing");assertEquals(GLNodeValue.of("3"),entry.values().get("version"));
        assertEquals(2,((GLNodeValue.ListValue)entry.values().get("ports")).values().size());
    }
    @Test void placeholderContractsRefreshWhenAnotherDocumentUsesTheSameMissingType(){
        var types=new GLNodeTypeRegistry();types.register(new GLNodeTypeDescriptor("test.missing",GLNodePortDescriptor.output("obsolete","easyknack.value.signal")));
        DocumentCompatibility.registerMissing(missingDocument(),types);
        assertTrue(types.find("test.missing").orElseThrow().findPort("out").isPresent());
        assertTrue(types.find("test.missing").orElseThrow().findPort("obsolete").isEmpty());
    }
    @Test void legacyUnknownTypesStillOpenAndReportTheirType(){
        var doc=missingDocument();var root=doc.root();
        var legacy=new GLNodeGraphDocument(new GLNodeGraphAsset(root.id(),root.version(),root.kind(),root.graph(),root.viewState()),Map.of(),List.of());
        assertTrue(DocumentCompatibility.warnings(legacy).get(0).contains("test.missing"));
        assertEquals(root.graph(),NodeDocuments.prepare(legacy).root().graph());
    }
    @Test void productCompatibilityUsesIndependentDevelopmentMinorLines(){
        assertTrue(DocumentCompatibility.compatible("0.5.0","0.5.1"));assertFalse(DocumentCompatibility.compatible("0.4.9","0.5.0"));
        assertTrue(DocumentCompatibility.compatible("1.2.0","1.3.0"));assertFalse(DocumentCompatibility.compatible("1.2.0","2.0.0"));assertFalse(DocumentCompatibility.compatible("1.3.0","1.2.0"));
    }
    @Test void savingUnavailableNodesKeepsOriginalDependencyContractRatherThanPlaceholderRelaxations(){
        var document=missingDocument();var types=new GLNodeTypeRegistry();DocumentCompatibility.registerMissing(document,types);
        var retained=Map.of("test.missing",new com.vin.easyknack.plugins.PluginManager.Requirement("test_plugin","9","Changed Name"));
        assertEquals(document.root().metadata().get(DocumentCompatibility.PLUGINS),DocumentCompatibility.stamp(document,types,retained).root().metadata().get(DocumentCompatibility.PLUGINS));
    }
}
