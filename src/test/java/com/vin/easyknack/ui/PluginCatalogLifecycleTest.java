package com.vin.easyknack.ui;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.vin.easyknack.nodes.*;
import com.vin.easyknack.plugins.*;
import com.vingame.glswing.node.model.*;
import com.vingame.glswing.component.GLContainer;
import com.vingame.glswing.rendering.GLContext2D;
class PluginCatalogLifecycleTest {
 @TempDir Path home;
 @RegisterNode(id="test.plugin.other",title="Other",category=NodeCategory.INPUT,kind=NodeKind.VALUE)
 public static class Other extends MissingPluginsTest.Source {
  static boolean fail;
  @Override public void define(NodeBuilder b,NodeState s){if(fail)throw new IllegalStateException("Injected catalog failure");super.define(b,s);}
 }
 private PluginManager manager()throws Exception{
  var manager=new PluginManager(home);
  for(var entry:Map.of("first",MissingPluginsTest.Source.class.getName(),"second",Other.class.getName()).entrySet()){
   var dir=home.resolve("sources").resolve(entry.getKey());Files.createDirectories(dir);Files.writeString(dir.resolve("plugin.properties"),new PluginManifest(entry.getKey(),"1",List.of(entry.getValue())).text());
  }
  manager.activate(new PluginManager.Build(home,List.of(new MissingPluginsTest.Source(),new Other()),Map.of("first","a","second","b"),true));return manager;
 }
 @Test void survivingPluginCanBeRefreshedRepeatedlyAfterRemovalAndDisable()throws Exception{
  SwingUtilities.invokeAndWait(()->{try{
   var manager=manager();var types=new GLNodeTypeRegistry();var catalog=new GLNodeCatalog();var registry=new NodeRegistry(types,catalog);
   manager.retire(Set.of("first"));registry.refreshPlugins(catalog);registry.refreshPlugins(catalog);
   assertTrue(catalog.find("test.plugin.source").isEmpty());assertTrue(catalog.find("test.plugin.other").isPresent());
   manager.changeEnabled("second",false,p->fail("No compile"));manager.applyEnabled(null);registry.refreshPlugins(catalog);assertTrue(catalog.find("test.plugin.other").isEmpty());
   manager.changeEnabled("second",true,p->fail("No compile"));manager.applyEnabled(null);registry.refreshPlugins(catalog);registry.refreshPlugins(catalog);assertTrue(catalog.find("test.plugin.other").isPresent());
  }catch(Exception e){throw new AssertionError(e);}finally{NodeRegistry.installPlugins(List.of());}});
 }
 @Test void deletionCompletesWithAnotherPluginInstalled()throws Exception{checkRemoval(false);}
 @Test void projectionFailureCompletesExceptionallyAndReleasesBusyState()throws Exception{checkRemoval(true);}
 private void checkRemoval(boolean failProjection)throws Exception{
  var controller=new AtomicReference<WorkspaceController>();var docs=new AtomicReference<DocumentActions>();var frame=new AtomicReference<JFrame>();var future=new AtomicReference<CompletionStage<Boolean>>();
  try{
   SwingUtilities.invokeAndWait(()->{try{
    var manager=manager();controller.set(new WorkspaceController());frame.set(new JFrame());var owner=new GLContainer(){protected void record(GLContext2D c){}};
    docs.set(new DocumentActions(controller.get(),owner,frame.get(),s->{},home.resolve("recovery")));manager.markForDeletion("first",true);Other.fail=failProjection;
    future.set(docs.get().finishPluginDeletions(owner,()->fail("No references to confirm"),manager));
   }catch(Exception e){throw new AssertionError(e);}});
   if(failProjection){var error=assertThrows(ExecutionException.class,()->future.get().toCompletableFuture().get(10,TimeUnit.SECONDS));assertTrue(error.getCause().getMessage().contains("Injected catalog failure"));}
   else assertTrue(future.get().toCompletableFuture().get(10,TimeUnit.SECONDS));
   SwingUtilities.invokeAndWait(()->{try{var busy=DocumentActions.class.getDeclaredField("busy");busy.setAccessible(true);assertFalse(busy.getBoolean(docs.get()));}catch(Exception e){throw new AssertionError(e);}});
   assertFalse(Files.exists(home.resolve("sources/first")));assertTrue(Files.exists(home.resolve("sources/second")));
  }finally{SwingUtilities.invokeAndWait(()->{Other.fail=false;if(docs.get()!=null)docs.get().close();if(controller.get()!=null)controller.get().close();if(frame.get()!=null)frame.get().dispose();NodeRegistry.installPlugins(List.of());});}
 }
}
