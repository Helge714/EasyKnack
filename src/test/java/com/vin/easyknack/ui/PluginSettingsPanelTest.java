package com.vin.easyknack.ui;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.vin.easyknack.plugins.*;
class PluginSettingsPanelTest {
    @TempDir Path home;
    @Test void selectedPluginCanBeDisabledAndReenabledFromSettings()throws Exception{
        var source=home.resolve("sources/test_plugin");Files.createDirectories(source);Files.writeString(source.resolve("plugin.properties"),new PluginManifest("test_plugin","1",List.of("com.vin.easyknack.nodes.TestPlugin")).text());var other=home.resolve("sources/second_plugin");Files.createDirectories(other);Files.writeString(other.resolve("plugin.properties"),new PluginManifest("second_plugin","1",List.of("com.vin.easyknack.nodes.OtherPlugin")).text());var manager=new PluginManager(home);var panel=new AtomicReference<PluginSettingsPanel>();var save=new AtomicReference<java.util.concurrent.CompletionStage<Boolean>>();
        try{
            SwingUtilities.invokeAndWait(()->{panel.set(new PluginSettingsPanel(manager));assertEquals(2,panel.get().rows.size());assertTrue(panel.get().rows.get(1).enabled.isEnabled());
                var row=panel.get().rows.get(1);row.mousePressed(new com.vingame.glswing.input.GLMouseEvent(new java.awt.event.MouseEvent(new javax.swing.JPanel(),java.awt.event.MouseEvent.MOUSE_PRESSED,0,0,12,12,1,false,java.awt.event.MouseEvent.BUTTON1),com.vingame.glswing.input.GLPickResult.none(),0,0));
                assertEquals("test_plugin",panel.get().selectedPlugin().orElseThrow().id());
                row.enabled.doClick();assertFalse(panel.get().rows.get(1).enabled.isSelected());});
            assertTrue(manager.entries().get(1).enabled());SwingUtilities.invokeAndWait(()->save.set(panel.get().saveChanges()));assertTrue(save.get().toCompletableFuture().get(10,java.util.concurrent.TimeUnit.SECONDS));
            long end=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(5);while(manager.entries().get(1).enabled()&&System.nanoTime()<end)Thread.sleep(10);assertFalse(manager.entries().get(1).enabled());assertTrue(manager.entries().get(0).enabled());
            SwingUtilities.invokeAndWait(()->panel.get().refresh());SwingUtilities.invokeAndWait(()->{assertEquals("test_plugin",panel.get().selectedPlugin().orElseThrow().id());assertFalse(panel.get().rows.get(1).entry.enabled());assertTrue(panel.get().rows.get(1).delete.isEnabled());});
        }finally{SwingUtilities.invokeAndWait(()->{if(panel.get()!=null)panel.get().close();});}
    }
    @Test void pluginRowsUseAlignedCompactActionsAndKeyboardSelection()throws Exception{
        for(String id:List.of("first","second")){var source=home.resolve("sources/"+id);Files.createDirectories(source);Files.writeString(source.resolve("plugin.properties"),new PluginManifest(id,"1",List.of("com.example.Plugin")).text());}
        SwingUtilities.invokeAndWait(()->{var panel=new PluginSettingsPanel(new PluginManager(home));try{
            panel.setBounds(0,0,640,400);var first=panel.rows.get(0);var second=panel.rows.get(1);
            assertEquals(first.enabled.getWidth(),first.delete.getWidth());assertEquals(first.enabled.getHeight(),first.delete.getHeight());
            assertEquals(first.enabled.getY(),first.delete.getY());
            first.keyPressed(new com.vingame.glswing.input.GLKeyEvent(new java.awt.event.KeyEvent(new javax.swing.JPanel(),java.awt.event.KeyEvent.KEY_PRESSED,0,0,java.awt.event.KeyEvent.VK_DOWN,java.awt.event.KeyEvent.CHAR_UNDEFINED)));
            assertEquals("second",panel.selectedPlugin().orElseThrow().id());assertTrue(second.enabled.isSelected());
            panel.refresh();assertEquals("second",panel.selectedPlugin().orElseThrow().id());
            if(Boolean.getBoolean("glswing.test.gl"))try{javax.imageio.ImageIO.write(com.vingame.glswing.rendering.GLComponentImageCapture.capture(panel,640,400,640,400,false),"png",new java.io.File("target/settings-plugin-rows.png"));}catch(java.io.IOException e){throw new AssertionError(e);}
        }finally{panel.close();}});
    }

    @Test void installationAppearsInListAndCanBeCancelled()throws Exception{
        SwingUtilities.invokeAndWait(()->{var panel=new PluginSettingsPanel(new PluginManager(home));try{
            panel.setBounds(0,0,640,400);var cancelled=new java.util.concurrent.atomic.AtomicBoolean();panel.beginInstallation("Example Plugin",()->{cancelled.set(true);return true;});panel.installationProgress("Compiling C++");
            assertNotNull(panel.installationRow);assertFalse(panel.installationRow.enabled.isVisible());assertTrue(panel.installationRow.delete.isEnabled());assertTrue(panel.installationRow.getHeight()>0);
            if(Boolean.getBoolean("glswing.test.gl"))try{javax.imageio.ImageIO.write(com.vingame.glswing.rendering.GLComponentImageCapture.capture(panel,640,400,640,400,false),"png",new java.io.File("target/settings-plugin-install.png"));}catch(java.io.IOException e){throw new AssertionError(e);}
            panel.installationRow.delete.doClick();assertTrue(cancelled.get());assertFalse(panel.installationRow.delete.isEnabled());
            panel.finishInstallation("Cancelled");assertNull(panel.installationRow);assertTrue(panel.install.isEnabled());
        }finally{panel.close();}});
    }

    @Test void deleteMarksAndUndoRestoresSelectablePluginRow()throws Exception{
        var source=home.resolve("sources/example");Files.createDirectories(source);Files.writeString(source.resolve("plugin.properties"),new PluginManifest("example","1",List.of("com.example.Plugin")).text());
        var manager=new PluginManager(home);var ref=new AtomicReference<PluginSettingsPanel>();
        try{
            SwingUtilities.invokeAndWait(()->{ref.set(new PluginSettingsPanel(manager));ref.get().rows.get(0).delete.doClick();});
            assertFalse(manager.entries().get(0).pendingDeletion());
            SwingUtilities.invokeAndWait(()->{ref.get().refresh();var row=ref.get().rows.get(0);assertTrue(row.entry.pendingDeletion());assertFalse(row.enabled.isEnabled());assertTrue(row.delete.isEnabled());assertEquals("example",ref.get().selectedPlugin().orElseThrow().id());
                if(Boolean.getBoolean("glswing.test.gl"))try{ref.get().setBounds(0,0,640,400);javax.imageio.ImageIO.write(com.vingame.glswing.rendering.GLComponentImageCapture.capture(ref.get(),640,400,640,400,false),"png",new java.io.File("target/settings-plugin-pending.png"));}catch(java.io.IOException e){throw new AssertionError(e);}
                row.delete.doClick();});
            assertFalse(manager.entries().get(0).pendingDeletion());
            SwingUtilities.invokeAndWait(()->{ref.get().refresh();assertTrue(ref.get().rows.get(0).enabled.isEnabled());assertTrue(ref.get().rows.get(0).enabled.isSelected());});
            assertTrue(Files.exists(source.resolve("plugin.properties")));
        }finally{SwingUtilities.invokeAndWait(()->{if(ref.get()!=null)ref.get().close();});}
    }
    @Test void advancedActionsExpandInlineAndCollapseAgain()throws Exception{
        SwingUtilities.invokeAndWait(()->{var panel=new PluginSettingsPanel(new PluginManager(home));try{
            panel.setBounds(0,0,640,400);assertFalse(panel.rebuild.isVisible());assertFalse(panel.compiler.isVisible());
            float collapsedY=panel.install.getY();panel.advanced.doClick();
            assertTrue(panel.rebuild.isVisible());assertTrue(panel.compiler.isVisible());assertTrue(panel.install.getY()<collapsedY);
            assertTrue(panel.rebuild.getY()>=panel.advanced.getY()+panel.advanced.getHeight());assertTrue(panel.compiler.getY()>=panel.rebuild.getY()+panel.rebuild.getHeight());
            if(Boolean.getBoolean("glswing.test.gl"))try{javax.imageio.ImageIO.write(com.vingame.glswing.rendering.GLComponentImageCapture.capture(panel,640,400,640,400,false),"png",new java.io.File("target/settings-plugin-advanced.png"));}catch(java.io.IOException e){throw new AssertionError(e);}
            panel.advanced.doClick();assertFalse(panel.rebuild.isVisible());assertFalse(panel.compiler.isVisible());assertEquals(collapsedY,panel.install.getY());
        }finally{panel.close();}});
    }
    @Test void cancelDiscardsPluginDraftAndSaveCommitsBothFlags()throws Exception{
        var source=home.resolve("sources/example");Files.createDirectories(source);Files.writeString(source.resolve("plugin.properties"),new PluginManifest("example","1",List.of("com.example.Plugin")).text());
        var manager=new PluginManager(home);var panel=new AtomicReference<PluginSettingsPanel>();var saving=new AtomicReference<java.util.concurrent.CompletionStage<Boolean>>();
        SwingUtilities.invokeAndWait(()->{var p=new PluginSettingsPanel(manager);p.rows.get(0).enabled.doClick();p.rows.get(0).delete.doClick();assertFalse(p.rows.get(0).entry.enabled());assertTrue(p.rows.get(0).entry.pendingDeletion());p.close();});
        var stored=manager.entries().get(0);assertTrue(stored.enabled());assertFalse(stored.pendingDeletion());
        try{
            SwingUtilities.invokeAndWait(()->{var p=new PluginSettingsPanel(manager);panel.set(p);assertTrue(p.rows.get(0).enabled.isSelected());assertFalse(p.rows.get(0).entry.pendingDeletion());p.rows.get(0).enabled.doClick();p.rows.get(0).delete.doClick();saving.set(p.saveChanges());});
            assertTrue(saving.get().toCompletableFuture().get(10,java.util.concurrent.TimeUnit.SECONDS));assertFalse(manager.entries().get(0).enabled());assertTrue(manager.entries().get(0).pendingDeletion());
        }finally{SwingUtilities.invokeAndWait(()->panel.get().close());}
    }
}
