package com.vin.easyknack.ui;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.*;
import com.vingame.glswing.node.binding.GLNodeEditorViewState;
import com.vingame.glswing.node.document.*;
import com.vingame.glswing.node.model.*;
class MissingPluginsTest {
 @RegisterNode(id="test.plugin.source",title="Test source",category=NodeCategory.INPUT,kind=NodeKind.VALUE)
 public static class Source extends BasicNode {
  public void define(NodeBuilder b,NodeState s){b.addOutput(new PropertyId("out"),"Out").signal(SignalCategory.VALUE);b.addEditor(new PropertyId("value"),"Value",Editor.Slider.bar(2,0,10));}
  public NativeProcessor processor(){return new NativeProcessor("value","nodes/ValueNode.hpp",ParameterContract.builder().value(new PropertyId("value")).build());}
 }
 static GLNodeGraphDocument document(){
  var source=new Source();var math=new MathNode();var a=new GLGraphNode(GLNodeId.random(),source.registration().id(),source.defaults());var b=new GLGraphNode(GLNodeId.random(),math.registration().id(),math.defaults());
  var wire=new GLGraphConnection(GLNodeConnectionId.random(),new GLNodeEndpoint(a.id(),"out"),new GLNodeEndpoint(b.id(),"a"));
  var output=new OutputNode();var o=new GLGraphNode(GLNodeId.random(),output.registration().id(),output.defaults());
  var toOutput=new GLGraphConnection(GLNodeConnectionId.random(),new GLNodeEndpoint(b.id(),"audio-out"),new GLNodeEndpoint(o.id(),"audio-in"));
  var graph=new GLNodeGraphSnapshot(GLNodeGraphId.random(),0,List.of(a,b,o),List.of(wire,toOutput));
  var ports=List.of(Map.of("id","out","direction","OUTPUT","type",SignalCategory.VALUE.valueTypeId(),"timing","CURRENT","maximum",Integer.MAX_VALUE));
  var meta=Map.of(DocumentCompatibility.PLUGINS,GLNodeValue.of(Map.of(a.typeId(),Map.of("id","test_plugin","name","Test Plugin","version","1","ports",ports))));
  return new GLNodeGraphDocument(new GLNodeGraphAsset("root",1,GLNodeGraphAssetKind.PROJECT,graph,GLNodeEditorViewState.empty(),meta),Map.of(),List.of());
 }
 @Test void missingNodeIsLockedMutedAndIgnoredButPersistenceAndHistoryAreLossless()throws Exception{
  SwingUtilities.invokeAndWait(()->{try(var c=new WorkspaceController()){
   var doc=document();c.openDocument("Missing",doc);var model=doc.root().graph().nodes().get(0);var view=c.workspace().editor().getNodes().stream().filter(n->AudioNodeFactory.idOf(n).filter(model.id()::equals).isPresent()).findFirst().orElseThrow();
   assertTrue(view.isMuted(),"placeholder mute");view.setMuted(false);assertTrue(view.isMuted(),"placeholder mute");assertFalse(view.isTitleEditable());assertEquals(GLNodeConnectionStatus.ERROR,view.getDiagnosticStatus());assertTrue(view.getDiagnosticMessage().contains("Test Plugin"),view.getDiagnosticMessage());
   assertEquals(GLNodeConnectionStatus.ERROR,c.workspace().editor().getConnections().get(0).getStatus());assertFalse(c.workspace().editor().getConnections().get(0).isActive());assertEquals(0,c.workspace().editor().getConnections().get(0).getInput().getActiveConnectionCount());
   c.workspace().editor().setSelectedNodes(List.of(view));assertFalse(c.actions().canToggleMuted());c.setNodeProperty(model.id(),new PropertyId("value"),GLNodeValue.of(8));
   assertEquals(model,c.snapshotDocument().root().graph().findNode(model.id()).orElseThrow());assertFalse(GLNodeState.isMuted(model));
   assertDoesNotThrow(c::audioGraph);assertEquals(doc.root().graph().connections(),c.snapshotDocument().root().graph().connections());
   assertTrue(WorkspaceController.referencedPlugins().contains("test_plugin"));c.actions().delete();assertTrue(WorkspaceController.referencedPlugins().contains("test_plugin"));
   c.history().undo();assertEquals(model,c.snapshotDocument().root().graph().findNode(model.id()).orElseThrow());c.history().redo();assertTrue(WorkspaceController.referencedPlugins().contains("test_plugin"));c.history().reset();assertFalse(WorkspaceController.referencedPlugins().contains("test_plugin"));
  }});
 }
 @Test void reinstallReplacesPlaceholderAndRestoresValuesAndWiringInEveryWorkspace()throws Exception{
  SwingUtilities.invokeAndWait(()->{try(var a=new WorkspaceController();var b=new WorkspaceController()){
   var doc=document();a.openDocument("A",doc);b.openDocument("B",doc);NodeRegistry.installPlugins(List.of(new Source()));WorkspaceController.refreshPluginAvailability();
   for(var c:List.of(a,b)){var view=c.workspace().editor().getNodes().stream().filter(n->AudioNodeFactory.idOf(n).filter(doc.root().graph().nodes().get(0).id()::equals).isPresent()).findFirst().orElseThrow();assertInstanceOf(BasicNodeView.class,view);assertFalse(view.isMuted());assertEquals(doc.root().graph().connections(),c.snapshotDocument().root().graph().connections());}
   WorkspaceController.rememberPluginContracts();NodeRegistry.installPlugins(List.of());WorkspaceController.refreshPluginAvailability();assertTrue(a.workspace().editor().getNodes().stream().filter(n->AudioNodeFactory.idOf(n).filter(doc.root().graph().nodes().get(0).id()::equals).isPresent()).findFirst().orElseThrow().isMuted());
  }finally{NodeRegistry.installPlugins(List.of());}});
 }
 @Test void nestedMissingNodesDoNotBlockUnrelatedAudio()throws Exception{
  SwingUtilities.invokeAndWait(()->{try(var c=new WorkspaceController()){
   NodeRegistry.installPlugins(List.of(new Source()));c.openDocument("Original",document());c.workspace().editor().setSelectedNodes(List.of(c.workspace().editor().getNodes().get(0)));c.actions().extractComposite();
   var saved=c.snapshotDocument();NodeRegistry.installPlugins(List.of());c.openDocument("Missing nested",saved);assertDoesNotThrow(c::audioGraph);assertEquals(1,c.snapshotDocument().embeddedAssets().size());
  }finally{NodeRegistry.installPlugins(List.of());}});
 }
 @org.junit.jupiter.api.io.TempDir java.nio.file.Path pluginHome;
 @Test void disableAndEnableImmediatelyReprojectsAllWorkspacesWithoutRecompiling()throws Exception{
  var dir=pluginHome.resolve("sources/test_plugin");java.nio.file.Files.createDirectories(dir);
  java.nio.file.Files.writeString(dir.resolve("plugin.properties"),new com.vin.easyknack.plugins.PluginManifest("test_plugin","1",List.of(Source.class.getName())).text());
  var manager=new com.vin.easyknack.plugins.PluginManager(pluginHome);
  SwingUtilities.invokeAndWait(()->{try(var a=new WorkspaceController();var b=new WorkspaceController()){
   manager.activate(new com.vin.easyknack.plugins.PluginManager.Build(pluginHome,List.of(new Source()),Map.of("test_plugin","cached"),true));
   var doc=document();a.openDocument("A",doc);b.openDocument("B",doc);WorkspaceController.rememberPluginContracts();
   assertNull(manager.changeEnabled("test_plugin",false,p->fail("Disabling must not compile")));manager.applyEnabled(null);WorkspaceController.refreshPluginAvailability();
   assertTrue(manager.isDisabled("test_plugin"));assertTrue(NodeRegistry.find("test.plugin.source").isEmpty());
   for(var c:List.of(a,b)){var view=c.workspace().editor().getNodes().stream().filter(n->AudioNodeFactory.idOf(n).filter(doc.root().graph().nodes().get(0).id()::equals).isPresent()).findFirst().orElseThrow();assertTrue(view.isMuted());assertFalse(view instanceof BasicNodeView);assertFalse(c.workspace().editor().getConnections().stream().filter(w->w.getOutput().getNode()==view).findFirst().orElseThrow().isActive());assertDoesNotThrow(c::audioGraph);assertEquals(doc.root().graph().nodes().get(0),c.snapshotDocument().root().graph().nodes().get(0));}
   assertNull(manager.changeEnabled("test_plugin",true,p->fail("Cached definitions must not compile")));manager.applyEnabled(null);WorkspaceController.refreshPluginAvailability();
   assertFalse(manager.isDisabled("test_plugin"));assertTrue(NodeRegistry.find("test.plugin.source").isPresent());
   for(var c:List.of(a,b)){var view=c.workspace().editor().getNodes().stream().filter(n->AudioNodeFactory.idOf(n).filter(doc.root().graph().nodes().get(0).id()::equals).isPresent()).findFirst().orElseThrow();assertInstanceOf(BasicNodeView.class,view);assertFalse(view.isMuted());assertTrue(c.workspace().editor().getConnections().stream().filter(w->w.getOutput().getNode()==view).findFirst().orElseThrow().isActive());assertEquals(doc.root().graph().connections(),c.snapshotDocument().root().graph().connections());}
  }catch(Exception e){throw new AssertionError(e);}finally{NodeRegistry.installPlugins(List.of());}});
 }
 @Test void cancelledPanelDraftDoesNotAffectLivePluginAndSaveDoes()throws Exception{
  var dir=pluginHome.resolve("sources/test_plugin");java.nio.file.Files.createDirectories(dir);java.nio.file.Files.writeString(dir.resolve("plugin.properties"),new com.vin.easyknack.plugins.PluginManifest("test_plugin","1",List.of(Source.class.getName())).text());
  var manager=new com.vin.easyknack.plugins.PluginManager(pluginHome);var controller=new java.util.concurrent.atomic.AtomicReference<WorkspaceController>();var panel=new java.util.concurrent.atomic.AtomicReference<PluginSettingsPanel>();var save=new java.util.concurrent.atomic.AtomicReference<java.util.concurrent.CompletionStage<Boolean>>();
  try{
   SwingUtilities.invokeAndWait(()->{
    manager.activate(new com.vin.easyknack.plugins.PluginManager.Build(pluginHome,List.of(new Source()),Map.of("test_plugin","cached"),true));var c=new WorkspaceController();controller.set(c);c.openDocument("Draft",document());
    var cancelled=new PluginSettingsPanel(manager);cancelled.rows.get(0).enabled.doClick();cancelled.rows.get(0).delete.doClick();cancelled.close();
    assertTrue(NodeRegistry.find("test.plugin.source").isPresent());assertTrue(c.workspace().editor().getNodes().stream().allMatch(n->n instanceof BasicNodeView));
    var accepted=new PluginSettingsPanel(manager);panel.set(accepted);accepted.rows.get(0).enabled.doClick();assertTrue(NodeRegistry.find("test.plugin.source").isPresent());save.set(accepted.saveChanges());
   });
   assertTrue(save.get().toCompletableFuture().get(10,java.util.concurrent.TimeUnit.SECONDS));assertFalse(manager.entries().get(0).enabled());assertFalse(manager.entries().get(0).pendingDeletion());
   SwingUtilities.invokeAndWait(()->assertTrue(NodeRegistry.find("test.plugin.source").isEmpty()));
  }finally{SwingUtilities.invokeAndWait(()->{if(panel.get()!=null)panel.get().close();if(controller.get()!=null)controller.get().close();NodeRegistry.installPlugins(List.of());});}
 }
}
