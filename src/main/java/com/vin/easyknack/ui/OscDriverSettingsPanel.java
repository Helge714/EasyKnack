package com.vin.easyknack.ui;

import com.vingame.glswing.node.model.GLNodeValue;
import com.vingame.glswing.ui.GLDriverTarget;
import java.util.function.Consumer;

/** Compatibility entry point; both transports use the common draft form. */
public final class OscDriverSettingsPanel extends DriverSettingsPanel {
    public OscDriverSettingsPanel(OscDriverBinding binding,GLDriverTarget target,Consumer<GLNodeValue> changed,boolean continuous){super(binding==null?null:binding.value(),target,changed,continuous);}
    public void update(OscDriverBinding binding){super.update(binding==null?null:binding.value());}

    OscDriverSettingsPanel(OscDriverBinding binding,GLDriverTarget target,Consumer<GLNodeValue> changed,boolean continuous,OscMonitor.Row observed){this(binding,target,changed,continuous);}
}
