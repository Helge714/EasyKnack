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
    default double mapRaw(double raw){
        var settings=controls();
        if(settings.direct())return raw;
        var mapping=mapping();
        double t=settings.normalized(raw);
        if(settings.clampToMin()&&settings.clampToMax() || t>=0&&t<=1)return mapping.map(t);
        if(mapping.reversed())t=1-t;
        double low=mapping.minimum(),high=mapping.maximum();
        if(low==high)return low;
        double value=mapping.logarithmic()
                ? Math.exp(Math.log(low)+t*(Math.log(high)-Math.log(low)))
                : low+t*(high-low);
        if(Double.isNaN(value))value=t<0?-Double.MAX_VALUE:Double.MAX_VALUE;
        if(settings.clampToMin())value=Math.max(low,value);
        if(settings.clampToMax())value=Math.min(high,value);
        return Math.max(-Double.MAX_VALUE,Math.min(Double.MAX_VALUE,value));
    }
    static DriverBinding read(GLNodeValue value) {
        return OscDriverBinding.isOsc(value)?OscDriverBinding.read(value):MidiDriverBinding.read(value);
    }
}
