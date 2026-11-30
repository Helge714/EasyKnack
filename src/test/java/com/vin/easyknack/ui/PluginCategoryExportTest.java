package com.vin.easyknack.ui;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.document.*;
import com.vingame.glswing.node.model.*;

class PluginCategoryExportTest {
    @RegisterNode(id="test.custom.category",title="Custom",categoryPath="User Tools",kind=NodeKind.VALUE)
    public static class Custom extends BasicNode {
        public void define(NodeBuilder node,NodeState state){new MathNode().define(node,state);}
        public NativeProcessor processor(){return new MathNode().processor();}
    }
    @Test void pluginsCanDeclareTheirOwnCatalogCategory(){
        var prior=NodeRegistry.definitionsList().stream().filter(n->NodeRegistry.builtinDefinitions().stream().noneMatch(b->b.registration().id().equals(n.registration().id()))).toList();
        try{NodeRegistry.installPlugins(List.of(new Custom()));var catalog=new GLNodeCatalog();var registry=new NodeRegistry(new GLNodeTypeRegistry(),catalog);
            assertEquals("User Tools",catalog.find("test.custom.category").orElseThrow().category());registry.refreshLanguage(catalog,List.of());assertEquals("User Tools",catalog.find("test.custom.category").orElseThrow().category());
        }finally{NodeRegistry.installPlugins(prior);}
    }
    @Test void exportedCategoriesRetainBuiltInAndPluginDefinedCategories()throws Exception{
        for(String category:List.of("ROUTING","Groups","Audio / Groups","My DSP")){
            var fixture=PortEditorExportTest.vector();var original=fixture.document().embeddedAssets().values().iterator().next();var metadata=new HashMap<>(original.metadata());metadata.put("easyknack.category",GLNodeValue.of(category));
            var asset=new GLNodeGraphAsset(original.id(),original.version(),original.kind(),original.graph(),original.viewState(),metadata,original.compositeDescriptor());var document=new GLNodeGraphDocument(fixture.document().root(),Map.of(asset.id(),asset),List.of());
            var definition=GroupBakeTest.definition(GroupSourceExporter.create(document,fixture.instance()));assertEquals(category.equals("My DSP")?"My DSP":NodeCategory.ROUTING.path(),definition.categoryPath());
        }
    }
    @Test void groupCategoryIsRoutingImmediatelyAndSurvivesReload()throws Exception{
        javax.swing.SwingUtilities.invokeAndWait(()->{try(var controller=new WorkspaceController()){
            var editor=controller.workspace().editor();editor.setSelectedNodes(editor.getNodes().subList(0,1));controller.actions().extractComposite();
            var saved=controller.snapshotDocument();var group=saved.embeddedAssets().values().iterator().next();assertEquals("ROUTING",new NodeState(group.metadata()).text("easyknack.category",""));
            controller.openDocument("Reload",saved);assertEquals("ROUTING",new NodeState(controller.snapshotDocument().embeddedAssets().get(group.id()).metadata()).text("easyknack.category",""));
        }});
    }
    @Test void localizedCategoriesHaveStableIds(){assertEquals("EFFECT",NodeCategory.stableId("Effekte"));assertEquals("ROUTING",NodeCategory.stableId("Groups"));assertEquals("My DSP",NodeCategory.stableId("My DSP"));}
}
