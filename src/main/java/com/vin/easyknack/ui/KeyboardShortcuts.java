package com.vin.easyknack.ui;

import java.awt.event.*;
import java.util.*;
import com.vingame.glswing.input.*;

/** Application actions extend the external Core input map; no key dispatch owns a second binding. */
final class KeyboardShortcuts {
    static final String DOCUMENTATION="app.node-documentation", INSPECTOR="app.inspector", UNGROUP="app.ungroup",
        START="app.audio.start", STOP="app.audio.stop", FIT="app.view.fit", ZOOM_IN="app.view.zoom-in",
        ZOOM_OUT="app.view.zoom-out", RESET_VIEW="app.view.reset", BACK="app.view.back", FORWARD="app.view.forward",
        EXIT="app.exit", SETTINGS="app.settings";
    static GLShortcutRegistry create() {
        var registry=new GLShortcutRegistry(GLInputMaps.DEFAULT);
        GLInputMaps.DEFAULT.getKeyBindings().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e->{
            var id=e.getKey();String prefix=id.substring(0,id.indexOf('.'));
            registry.register(id,()->label(id),Set.of("node","history","document").contains(prefix)?"node":prefix,e.getValue());
        });
        int ctrl=InputEvent.CTRL_DOWN_MASK,alt=InputEvent.ALT_DOWN_MASK,shift=InputEvent.SHIFT_DOWN_MASK;
        add(registry,DOCUMENTATION,alt,KeyEvent.VK_D);add(registry,INSPECTOR,0,KeyEvent.VK_N);
        add(registry,UNGROUP,alt,KeyEvent.VK_G);add(registry,START,ctrl,KeyEvent.VK_ENTER);add(registry,STOP,ctrl|shift,KeyEvent.VK_ENTER);
        add(registry,FIT,ctrl|shift,KeyEvent.VK_C);add(registry,RESET_VIEW,ctrl,KeyEvent.VK_0);
        add(registry,BACK,alt,KeyEvent.VK_LEFT);add(registry,FORWARD,alt,KeyEvent.VK_RIGHT);
        registry.register(ZOOM_IN,()->label(ZOOM_IN),"node",List.of(new GLKeyBinding(KeyEvent.VK_PLUS,ctrl),new GLKeyBinding(KeyEvent.VK_ADD,ctrl),new GLKeyBinding(KeyEvent.VK_EQUALS,ctrl)));
        registry.register(ZOOM_OUT,()->label(ZOOM_OUT),"node",List.of(new GLKeyBinding(KeyEvent.VK_MINUS,ctrl),new GLKeyBinding(KeyEvent.VK_SUBTRACT,ctrl)));
        add(registry,EXIT,alt,KeyEvent.VK_F4);add(registry,SETTINGS,ctrl,KeyEvent.VK_COMMA);
        var saved=com.vin.easyknack.app.ApplicationSettings.shortcutOverrides();
        for(var a:registry.actions())if(saved.containsKey(a.id())&&!registry.isSystemAction(a.id()))registry.setBindings(a.id(),saved.get(a.id()));
        return registry;
    }
    private static void add(GLShortcutRegistry registry,String id,int modifiers,int code){registry.register(id,()->label(id),"node",List.of(new GLKeyBinding(code,modifiers)));}
    static String label(String id){
        String key=switch(id){
            case "document.new"->"new";case "document.open"->"open";case "document.save"->"save";case "document.save-as"->"saveAs";
            case "history.undo"->"undo";case "history.redo"->"redo";
            case "node.copy"->"copy";case "node.cut"->"cut";case "node.paste"->"paste";case "node.duplicate"->"duplicate";
            case "node.edit-title"->"rename";case "node.move-selection"->"move";case "node.arrange-all"->"arrange";
            case "node.create"->"addNode";case "node.select-all"->"selectAll";case "node.delete-selection"->"delete";
            case "node.exclude-selection"->"exclude";case "node.extract-composite"->"group.create";case "node.open-composite"->"group.open";
            case "node.toggle-hidden"->"hide";case "node.toggle-muted"->"mute";case "node.toggle-mirrored"->"shortcuts.mirror";
            case DOCUMENTATION->"help.nodeDocumentation";case INSPECTOR->"inspector";case UNGROUP->"ungroup";
            case START->"shortcuts.audioStart";case STOP->"shortcuts.audioStop";case FIT->"view.fitAll";
            case ZOOM_IN->"shortcuts.zoomIn";case ZOOM_OUT->"shortcuts.zoomOut";case RESET_VIEW->"shortcuts.resetView";
            case BACK->"shortcuts.back";case FORWARD->"shortcuts.forward";case EXIT->"shortcuts.exit";case SETTINGS->"settings.preferences";
            default->"shortcut."+id;
        };
        String translated=AppText.text(key);
        return translated.equals(key)?id:translated;
    }
}
