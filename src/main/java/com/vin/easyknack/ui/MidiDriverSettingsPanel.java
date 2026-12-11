package com.vin.easyknack.ui;

import com.vingame.glswing.node.model.GLNodeValue;
import com.vingame.glswing.ui.GLDriverTarget;
import java.util.function.Consumer;

/** Compatibility entry point; both transports use the common draft form. */
public final class MidiDriverSettingsPanel extends DriverSettingsPanel {
    public MidiDriverSettingsPanel(MidiDriverBinding binding,GLDriverTarget target,Consumer<GLNodeValue> changed,boolean continuous){super(binding==null?null:binding.value(),target,changed,continuous);}
    public void update(MidiDriverBinding binding){super.update(binding==null?null:binding.value());}

    public MidiDriverSettingsPanel(MidiDriverBinding binding,GLDriverTarget target,Consumer<GLNodeValue> changed){this(binding,target,changed,true);}
}
