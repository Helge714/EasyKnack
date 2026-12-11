package com.vin.easyknack.ui;

import com.vingame.glswing.component.GLContainer;
import com.vingame.glswing.node.model.GLNodeValue;
import com.vingame.glswing.ui.GLDriverTarget;
import java.util.function.Consumer;

/** Transport-aware inspector factory shared by ordinary nodes and group inputs. */
public final class DriverSettingsPanel extends GLContainer {
    private GLContainer content;
    private final GLDriverTarget target;
    private final Consumer<GLNodeValue> changed;
    private final boolean continuous;
    private GLNodeValue last;
    public DriverSettingsPanel(GLNodeValue value,GLDriverTarget target,Consumer<GLNodeValue> changed,boolean continuous){
        this.target=target;this.changed=changed;this.continuous=continuous;update(value);
    }
    public void update(GLNodeValue value){
        if(value.equals(last))return;
        if(content==null||(content instanceof OscDriverSettingsPanel)!=OscDriverBinding.isOsc(value)){
            if(content!=null)removeGL(content);
            content=OscDriverBinding.isOsc(value)?new OscDriverSettingsPanel(OscDriverBinding.read(value),target,changed,continuous):new MidiDriverSettingsPanel(MidiDriverBinding.read(value),target,changed,continuous);
            addGL(content);setPreferredGLSize(content.getPreferredGLSize().width(),content.getPreferredGLSize().height());content.setBounds(0,0,getWidth(),getHeight());
        }else if(content instanceof OscDriverSettingsPanel panel)panel.update(OscDriverBinding.read(value));
        else ((MidiDriverSettingsPanel)content).update(MidiDriverBinding.read(value));
        last=value;
    }
    @Override protected void resized(float w,float h){if(content!=null)content.setBounds(0,0,w,h);}
    @Override protected void record(com.vingame.glswing.rendering.GLContext2D c){}
}
