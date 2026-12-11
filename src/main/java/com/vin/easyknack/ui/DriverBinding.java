package com.vin.easyknack.ui;

import com.vingame.glswing.node.model.GLNodeValue;
import com.vingame.glswing.ui.GLDriverMapping;

/** Common mapping and interpolation contract; transport identities stay separate. */
public interface DriverBinding {
    GLDriverMapping mapping();
    ControlInterpolationSettings interpolation();
    GLNodeValue value();
    DriverControlSettings controls();
    DriverBinding withEnabled(boolean enabled);
    default boolean enabled(){return controls().enabled();}
    default double mapRaw(double raw){return controls().direct()?raw:mapping().map(controls().normalized(raw));}
    static DriverBinding read(GLNodeValue value) {
        return OscDriverBinding.isOsc(value)?OscDriverBinding.read(value):MidiDriverBinding.read(value);
    }
}
