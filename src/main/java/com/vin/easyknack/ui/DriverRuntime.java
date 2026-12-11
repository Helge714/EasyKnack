package com.vin.easyknack.ui;

import com.vingame.glswing.ui.*;
import java.util.List;

/** Common MIDI/OSC pickup, hysteresis and choice dispatch. EDT-owned. */
final class DriverRuntime {
    private final GLDriverMapping.Pickup pickup=new GLDriverMapping.Pickup();
    private boolean high;
    void reset(){pickup.reset();high=false;}
    void accept(DriverBinding binding,double raw,GLDriverTarget target,List<DriverChoices.Choice> choices){
        var c=binding.controls();if(!c.enabled()||!Double.isFinite(raw)){reset();return;}
        double t=c.normalized(raw);
        if(target.kind()==GLDriverTarget.Kind.NUMBER){
            if(c.direct())target.set(raw);
            else if(pickup.accepts(binding.mapping(),t,target.read())){target.set(binding.mapping().map(t));pickup.output(target.read());}
            return;
        }
        if(target.kind()==GLDriverTarget.Kind.CHOICE){
            if(c.mode()==DriverControlSettings.Mode.EXACT){for(int i=0;i<choices.size();i++){Double value=c.choices().get(choices.get(i).id());if(value!=null&&value==raw){target.set(i);break;}}return;}
            if(c.mode()!=DriverControlSettings.Mode.ADVANCE){if(c.direct())target.set(raw);else target.normalized(binding.mapping().reversed()?1-t:t);return;}
        }
        boolean previous=high;
        if(!high&&raw>=c.on())high=true;else if(high&&raw<=c.off()&&raw<c.on())high=false;
        if(target.kind()==GLDriverTarget.Kind.TOGGLE&&c.mode()!=DriverControlSettings.Mode.TOGGLE)target.set(high?1:0);
        else if(high&&!previous)target.pulse();
    }
}
