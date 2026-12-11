package com.vin.easyknack.ui;

import com.vingame.glswing.node.model.GLNodeValue;
import com.vingame.glswing.ui.GLDriverMapping;

/** Common mapping and interpolation contract; transport identities stay separate. */
public interface DriverBinding {
    GLDriverMapping mapping();
    ControlInterpolationSettings interpolation();
    GLNodeValue value();
    static DriverBinding read(GLNodeValue value) {
        return OscDriverBinding.isOsc(value)?OscDriverBinding.read(value):MidiDriverBinding.read(value);
    }
}
