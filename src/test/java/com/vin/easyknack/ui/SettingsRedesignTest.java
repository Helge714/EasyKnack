package com.vin.easyknack.ui;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import javax.swing.*;
import java.awt.event.*;
import java.util.*;
import com.vingame.glswing.component.*;
import com.vingame.glswing.input.*;
import com.vingame.glswing.node.GLNodeWorkspace;

class SettingsRedesignTest {
    @Test void removedBindingsAndCornerFactorsPersistWithoutChangingDefaults()throws Exception{
        var old=com.vin.easyknack.app.ApplicationSettings.shortcutOverrides();
        double nodes=com.vin.easyknack.app.ApplicationSettings.nodeRounding(),editors=com.vin.easyknack.app.ApplicationSettings.editorRounding();
        try{
            com.vin.easyknack.app.ApplicationSettings.saveAppearanceAndShortcuts(.25,.75,Map.of(KeyboardShortcuts.INSPECTOR,List.of()));
            assertEquals(.25,com.vin.easyknack.app.ApplicationSettings.nodeRounding());
            assertEquals(.75,com.vin.easyknack.app.ApplicationSettings.editorRounding());
            var reopened=KeyboardShortcuts.create();assertTrue(reopened.bindings(KeyboardShortcuts.INSPECTOR).isEmpty());
            reopened.reset(KeyboardShortcuts.INSPECTOR);assertEquals(KeyEvent.VK_N,reopened.bindings(KeyboardShortcuts.INSPECTOR).get(0).keyCode());
        }finally{com.vin.easyknack.app.ApplicationSettings.saveAppearanceAndShortcuts(nodes,editors,old);}
    }
    @Test void categoriesRetainControlsAndCancelRestoresAppearanceAndShortcuts()throws Exception{
        SwingUtilities.invokeAndWait(()->{
            var frame=new JFrame();var host=new GLSwingPanel(){};var view=new WorkspaceView(frame);host.addGL(view);
            var before=ApplicationTheme.current();var old=view.shortcuts.overrides();
            try{
                var panel=new SettingsDialog.Panel(view,()->{});panel.setBounds(0,0,920,610);
                var navigation=(com.vingame.glswing.ui.GLList<?>)field(panel.pages,"navigation");
                var ids=new ArrayList<String>();for(int i=0;i<navigation.getModel().getSize();i++){
                    var page=navigation.getModel().getElementAt(i);try{var method=page.getClass().getDeclaredMethod("id");method.setAccessible(true);ids.add((String)method.invoke(page));}catch(ReflectiveOperationException failure){throw new AssertionError(failure);}
                }
                assertEquals(List.of("general","audio-midi","appearance","shortcuts","plugins"),ids);

                var menu=((com.vingame.glswing.ui.GLMenuBar)field(view,"menuBar")).getItems().stream().map(com.vingame.glswing.ui.GLMenuBarItem::getText).toList();
                int settings=menu.indexOf(AppText.text("settings"));assertTrue(settings>=0);assertEquals(AppText.literal("Plugins"),menu.get(settings+1));assertEquals(AppText.text("help"),menu.get(settings+2));
                assertEquals("general",panel.pages.selectedPage());
                if(Boolean.getBoolean("glswing.test.gl")){
                    panel.setGLTheme(before.theme());
                    for(String page:List.of("appearance","shortcuts","plugins")){
                        panel.pages.selectPage(page);
                        try{javax.imageio.ImageIO.write(com.vingame.glswing.rendering.GLComponentImageCapture.capture(panel,920,610,920,610,false),"png",new java.io.File("target/settings-"+page+".png"));}
                        catch(java.io.IOException failure){throw new AssertionError(failure);}
                    }
                }
                panel.pages.selectPage("appearance");panel.nodeRounding.setValue(0);
                assertEquals(0,ApplicationTheme.current().theme().values().getFloat("node.cornerRadius",-1));
                panel.nodeRounding.setValue(14);panel.editorRounding.setValue(8);
                var workspace=(GLNodeWorkspace)field(view,"workspace");
                assertEquals(14,workspace.editor().getNodes().get(0).getGLStyle().cornerRadius());
                assertEquals(8,panel.save.getGLStyle().cornerRadius());
                assertEquals(8,view.getGLTheme().menuStyle().cornerRadius());
                assertEquals(8,view.getGLTheme().values().getFloat("layoutGroup.cornerRadius",-1));
                float radius=ApplicationTheme.current().theme().sliderStyle().cornerRadius();
                view.previewRounding(14,8);assertEquals(radius,ApplicationTheme.current().theme().sliderStyle().cornerRadius());
                panel.pages.selectPage("shortcuts");
                view.shortcuts.setBindings(KeyboardShortcuts.INSPECTOR,List.of(new GLKeyBinding(KeyEvent.VK_K,0)));view.applyShortcutBindings();
                assertEquals(KeyEvent.VK_K,view.getGLInputMap().getKeyBindings(KeyboardShortcuts.INSPECTOR).get(0).keyCode());
                panel.pages.selectPage("appearance");assertEquals(14,panel.nodeRounding.getValue());
                panel.closed();assertEquals(old,view.shortcuts.overrides());assertEquals(before.theme(),ApplicationTheme.current().theme());
            }finally{ApplicationTheme.activate(before);view.close();host.destroy();frame.dispose();}
        });
    }
    @Test void remappedInspectorCommandUsesInputMapAndDefaultsRemainUnchanged()throws Exception{
        SwingUtilities.invokeAndWait(()->{
            var frame=new JFrame();var view=new WorkspaceView(frame);
            try{
                var field=WorkspaceView.class.getDeclaredField("workspace");field.setAccessible(true);var workspace=(GLNodeWorkspace)field.get(view);
                view.shortcuts.setBindings(KeyboardShortcuts.INSPECTOR,List.of(new GLKeyBinding(KeyEvent.VK_K,0)));view.applyShortcutBindings();
                workspace.setInspectorVisible(false);
                view.keyPressed(key(KeyEvent.VK_N));assertFalse(workspace.isInspectorVisible());
                var event=key(KeyEvent.VK_K);view.keyPressed(event);assertTrue(workspace.isInspectorVisible());assertTrue(event.isConsumed());
                assertEquals(KeyEvent.VK_N,KeyboardShortcuts.create().bindings(KeyboardShortcuts.INSPECTOR).get(0).keyCode());
                var node=workspace.editor().getNodes().get(0);workspace.editor().setSelectedNode(node);
                var mirror=key(KeyEvent.VK_M,InputEvent.ALT_DOWN_MASK);view.keyPressed(mirror);assertTrue(node.isMirrored());assertTrue(mirror.isConsumed());
                view.shortcuts.setBindings("node.toggle-mirrored",List.of(new GLKeyBinding(KeyEvent.VK_J,InputEvent.ALT_DOWN_MASK)));view.applyShortcutBindings();
                var item=node.getContextMenu().getItems().stream().filter(i->i.getText().equals(node.getGLLocalizer().text(com.vingame.glswing.ui.GLUiKeys.NODE_UNMIRROR))).findFirst().orElseThrow();
                assertEquals(new GLKeyBinding(KeyEvent.VK_J,InputEvent.ALT_DOWN_MASK).toDisplayString(),item.getAcceleratorText());
                assertFalse(view.shortcuts.bindings(KeyboardShortcuts.DOCUMENTATION).isEmpty());
                var help=node.getContextMenu().getItems().stream().filter(i->i.getText().equals(AppText.text("help.nodeDocumentation"))).findFirst().orElseThrow();
                assertEquals(view.shortcuts.bindings(KeyboardShortcuts.DOCUMENTATION).get(0).toDisplayString(),help.getAcceleratorText());
            }catch(ReflectiveOperationException e){throw new AssertionError(e);}finally{view.close();frame.dispose();}
        });
    }
    @Test void shortcutsSaveFromPluginEntryEvenWhileDocumentServiceIsBusy()throws Exception{
        var frame=new JFrame[1];var view=new WorkspaceView[1];var panel=new SettingsDialog.Panel[1];var finished=new java.util.concurrent.CountDownLatch(1);
        var old=com.vin.easyknack.app.ApplicationSettings.shortcutOverrides();double nodes=com.vin.easyknack.app.ApplicationSettings.nodeRounding(),controls=com.vin.easyknack.app.ApplicationSettings.editorRounding();
        var temp=java.nio.file.Files.createTempDirectory("settings-plugin-save-");var manager=new com.vin.easyknack.plugins.PluginManager(temp);
        var binding=new GLKeyBinding(KeyEvent.VK_9,InputEvent.CTRL_DOWN_MASK|InputEvent.ALT_DOWN_MASK|InputEvent.SHIFT_DOWN_MASK);
        try{
            SwingUtilities.invokeAndWait(()->{
                frame[0]=new JFrame();view[0]=new WorkspaceView(frame[0]);var documents=(DocumentActions)field(view[0],"documents");
                try{var busy=DocumentActions.class.getDeclaredField("busy");busy.setAccessible(true);busy.setBoolean(documents,true);}catch(ReflectiveOperationException e){throw new AssertionError(e);}
                panel[0]=new SettingsDialog.Panel(view[0],finished::countDown,(parent,cancelled)->documents.finishPluginDeletions(parent,cancelled,manager));panel[0].setBounds(0,0,920,610);panel[0].pages.selectPage("plugins");panel[0].pages.selectPage("shortcuts");
                view[0].shortcuts.setBindings(KeyboardShortcuts.INSPECTOR,List.of(binding));panel[0].save.doClick();
            });
            assertTrue(finished.await(10,java.util.concurrent.TimeUnit.SECONDS),"Settings Save should complete without plugin work");
            assertEquals(List.of(binding),KeyboardShortcuts.create().bindings(KeyboardShortcuts.INSPECTOR));
            SwingUtilities.invokeAndWait(()->assertEquals("shortcuts",panel[0].pages.selectedPage()));
        }finally{
            SwingUtilities.invokeAndWait(()->{if(panel[0]!=null)panel[0].closed();if(view[0]!=null)view[0].close();if(frame[0]!=null)frame[0].dispose();});
            com.vin.easyknack.app.ApplicationSettings.saveCornerRadiiAndShortcuts(nodes,controls,old);
        }
    }
    private static Object field(Object o,String name){try{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}catch(ReflectiveOperationException e){throw new AssertionError(e);}}
    private static GLKeyEvent key(int code){return new GLKeyEvent(new KeyEvent(new java.awt.Canvas(),KeyEvent.KEY_PRESSED,0,0,code,(char)code));}
    private static GLKeyEvent key(int code,int modifiers){return new GLKeyEvent(new KeyEvent(new java.awt.Canvas(),KeyEvent.KEY_PRESSED,0,modifiers,code,KeyEvent.CHAR_UNDEFINED));}
}
