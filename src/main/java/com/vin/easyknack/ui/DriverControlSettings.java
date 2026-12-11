package com.vin.easyknack.ui;

import com.vin.easyknack.nodes.NodeState;
import com.vingame.glswing.node.model.GLNodeValue;
import java.util.*;

/** Transport-independent input domain and discrete mapping policy. Thresholds use source units. */
public record DriverControlSettings(double fromMin,double fromMax,boolean enabled,boolean direct,
        Mode mode,double on,double off,Map<String,Double> choices,
        boolean clampToMin,boolean clampToMax) {
    public DriverControlSettings(double fromMin,double fromMax,boolean enabled,boolean direct,Mode mode,double on,double off,Map<String,Double> choices) {
        this(fromMin,fromMax,enabled,direct,mode,on,off,choices,true,true);
    }
    public enum Mode { AUTO, RANGE, EXACT, ADVANCE, GATE, TOGGLE, PULSE, LEGACY_NOTE }
    public DriverControlSettings {
        Objects.requireNonNull(mode);choices=Map.copyOf(choices);
        if(!Double.isFinite(fromMin)||!Double.isFinite(fromMax)||fromMin>=fromMax||!Double.isFinite(fromMax-fromMin)
                ||!Double.isFinite(on)||!Double.isFinite(off)||off>on||choices.size()>1024
                ||choices.values().stream().anyMatch(v->!Double.isFinite(v))||new HashSet<>(choices.values()).size()!=choices.size())
            throw new IllegalArgumentException(AppText.text("driver.invalidMapping"));
    }
    public double normalized(double raw){double t=(raw-fromMin)/(fromMax-fromMin);
        return t;}
    public DriverControlSettings enabled(boolean value){return new DriverControlSettings(fromMin,fromMax,value,direct,mode,on,off,choices,clampToMin,clampToMax);}
    public GLNodeValue value(){return GLNodeValue.of(Map.ofEntries(Map.entry("fromMin",fromMin),Map.entry("fromMax",fromMax),Map.entry("enabled",enabled),Map.entry("direct",direct),Map.entry("mode",mode.name()),Map.entry("on",on),Map.entry("off",off),Map.entry("choices",choices),Map.entry("clampToMin",clampToMin),Map.entry("clampToMax",clampToMax)));}
    public static DriverControlSettings read(GLNodeValue value){
        if(!(value instanceof GLNodeValue.MapValue map))throw new IllegalArgumentException("Invalid driver mapping");
        var s=new NodeState(map.values());var choices=new LinkedHashMap<String,Double>();
        if(map.values().get("choices") instanceof GLNodeValue.MapValue entries)entries.values().forEach((key,v)->choices.put(key,((Number)v.toJavaValue()).doubleValue()));
        return new DriverControlSettings(s.number("fromMin",0),s.number("fromMax",1),s.flag("enabled",true),s.flag("direct",false),Mode.valueOf(s.text("mode","AUTO")),s.number("on",.6),s.number("off",.4),choices,s.flag("clampToMin",true),s.flag("clampToMax",true));
    }
}
