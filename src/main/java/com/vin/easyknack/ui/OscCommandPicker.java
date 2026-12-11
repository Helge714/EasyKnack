package com.vin.easyknack.ui;

import com.vin.easyknack.audio.OscInput;
import com.vingame.glswing.component.GLContainer;
import com.vingame.glswing.ui.*;
import com.vingame.glswing.rendering.GLBuiltinIcons;
import java.util.function.*;

/** Editable command combo composed from existing Core controls. Discovery never changes its text. */
final class OscCommandPicker extends GLContainer {
    final GLTextEditor text=new GLTextEditor();
    private final GLButton arrow=new GLButton("");
    OscCommandPicker(Supplier<OscInput.Endpoint> endpoint,Consumer<OscMonitor.Row> selected){
        addGL(text);addGL(arrow);arrow.setIcon(GLBuiltinIcons.MOVE_DOWN.icon());arrow.setToolTipText(AppText.text("driver.osc.choose"));
        arrow.addActionListener(e->{var menu=new GLPopupMenu();var rows=OscMonitor.shared().rows("").stream().filter(r->r.key.argument()==0&&r.key.endpoint().equals(endpoint.get())).toList();
            for(var row:rows){long age=Math.max(0,(System.nanoTime()-row.received)/1_000_000_000L);menu.addItem(row.key.address()+" · "+row.key.sender()+" · "+AppText.format("driver.lastSeen",age),event->{text.setText(row.key.address());selected.accept(row);});}
            if(rows.isEmpty())menu.addItem(AppText.text("driver.osc.empty")).setEnabled(false);
            menu.setRootWidth(Math.max(320,getWidth()));menu.show(this,0,getHeight());
        });
    }
    @Override protected void resized(float w,float h){text.setBounds(0,0,Math.max(0,w-32),h);arrow.setBounds(Math.max(0,w-32),0,32,h);}
    @Override protected void record(com.vingame.glswing.rendering.GLContext2D c){}
}
