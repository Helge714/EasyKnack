package com.vin.easyknack.ui;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
class GraphImageAppearanceTest {
 @Test void selectedHiddenNodeKeepsItsConnectedRows()throws Exception{
  javax.swing.SwingUtilities.invokeAndWait(()->{try(var source=new WorkspaceController()){
   source.openDocument("Export",StarterDocument.create());
   var live=source.workspace().editor();var connection=live.getConnections().get(0);var target=connection.getInput().getNode();
   live.setSelectedNode(target);source.actions().toggleHidden();
   assertTrue(target.isContentHidden());assertTrue(connection.getInput().isVisible());
   var id=AudioNodeFactory.idOf(target).orElseThrow();
   for(var area:java.util.List.of(GraphImageExport.Area.ALL,GraphImageExport.Area.SELECTED))
    try(var export=GraphImageExport.prepare(source,area,false)){
     var copy=export.controller().workspace().editor().getNodes().stream().filter(n->AudioNodeFactory.idOf(n).filter(id::equals).isPresent()).findFirst().orElseThrow();
     assertTrue(copy.isContentHidden());assertTrue(copy.findPort(connection.getInput().getId()).isVisible(),area.toString());
     assertEquals(target.getHeight(),copy.getHeight(),.01,area.toString());
     if(area==GraphImageExport.Area.SELECTED)assertEquals(1,export.controller().workspace().editor().getNodes().stream().filter(export.controller().workspace().editor()::isNodeRendered).count());
    }
  }});
 }
 @Test void openGroupExportsItsBoundaryPortsAndTheirSavedGeometry()throws Exception{
  javax.swing.SwingUtilities.invokeAndWait(()->{try(var source=new WorkspaceController()){
   source.openDocument("Export",StarterDocument.create());var live=source.workspace().editor();
   var generator=live.getConnections().get(0).getOutput().getNode();live.setSelectedNode(generator);source.actions().extractComposite();source.actions().openSelectedComposite();
   var boundary=live.getNodes().stream().filter(n->AudioNodeFactory.idOf(n).isEmpty()&&!n.getPorts().isEmpty()).findFirst().orElseThrow();
   boundary.setLocation(875,215);boundary.setContentHidden(true);
   try(var export=GraphImageExport.prepare(source,GraphImageExport.Area.ALL,false)){
    var copy=export.controller().workspace().editor().getNodes().stream().filter(n->AudioNodeFactory.idOf(n).isEmpty()&&n.findPort(boundary.getPorts().get(0).getId())!=null).findFirst().orElseThrow();
    assertEquals(boundary.getX(),copy.getX());assertEquals(boundary.getY(),copy.getY());
    assertEquals(boundary.isContentHidden(),copy.isContentHidden());
   }
   live.setSelectedNode(boundary);assertTrue(GraphImageExport.availableAreas(source).contains(GraphImageExport.Area.SELECTED));
   try(var export=GraphImageExport.prepare(source,GraphImageExport.Area.SELECTED,false)){
    var editor=export.controller().workspace().editor();assertEquals(source.workspace().currentAssetId(),export.controller().workspace().currentAssetId());
    assertEquals(1,editor.getNodes().stream().filter(editor::isNodeRendered).count());
    assertTrue(editor.getNodes().stream().filter(editor::isNodeRendered).allMatch(n->AudioNodeFactory.idOf(n).isEmpty()));
   }
  }});
 }
 @Test void exportUsesLiveConnectionCurvatureWithoutChangingTheSource()throws Exception{
  javax.swing.SwingUtilities.invokeAndWait(()->{try(var source=new WorkspaceController()){
   source.openDocument("Export",StarterDocument.create());source.workspace().setBounds(0,0,1000,700);
   var live=source.workspace().editor();live.setZoom(1.5f);live.setPan(120,80);
   for(double curvature:new double[]{0,.35,1}){
    ConnectionAppearance.apply(live,curvature);
    for(var area:java.util.List.of(GraphImageExport.Area.ALL,GraphImageExport.Area.VISIBLE))
     try(var export=GraphImageExport.prepare(source,area,false)){
      var editor=export.controller().workspace().editor();
      assertEquals(live.getConnectionHandleFactor(),editor.getConnectionHandleFactor());
      assertEquals(live.getMinimumConnectionHandleLength(),editor.getMinimumConnectionHandleLength());
      assertSame(live.getGLTheme(),editor.getGLTheme());
      assertEquals(1.5f,live.getZoom());assertEquals(120,live.getPanX());assertEquals(80,live.getPanY());
     }
   }
  }});
 }
}
