package com.vin.easyknack.ui;

import com.vin.easyknack.audio.OscInput;
import com.vin.easyknack.nodes.NodeState;
import com.vingame.glswing.node.model.GLNodeValue;
import com.vingame.glswing.ui.GLDriverMapping;
import java.util.*;

/** One exact OSC address/argument assignment. Input bounds are independent of target bounds. */
public record OscDriverBinding(OscInput.Endpoint endpoint,String sender,String address,int argument,
        double inputMin,double inputMax,boolean direct,boolean enabled,GLDriverMapping mapping,
        double threshold,boolean toggle,ControlInterpolationSettings interpolation,DriverControlSettings control) implements DriverBinding {
    public OscDriverBinding(OscInput.Endpoint endpoint,String sender,String address,int argument,double inputMin,double inputMax,boolean direct,boolean enabled,GLDriverMapping mapping,double threshold,boolean toggle,ControlInterpolationSettings interpolation){this(endpoint,sender,address,argument,inputMin,inputMax,direct,enabled,mapping,threshold,toggle,interpolation,null);}
    public OscDriverBinding {
        Objects.requireNonNull(endpoint);Objects.requireNonNull(sender);Objects.requireNonNull(mapping);
        if(control!=null){inputMin=control.fromMin();inputMax=control.fromMax();direct=control.direct();enabled=control.enabled();}
        if(!OscInput.exactAddress(address)||argument<0||argument>255
                ||!Double.isFinite(inputMin)||!Double.isFinite(inputMax)||inputMin>=inputMax
                ||!Double.isFinite(inputMax-inputMin)||!Double.isFinite(threshold)||threshold<0||threshold>1)
            throw new IllegalArgumentException(AppText.text("osc.invalid"));
    }
    public static boolean isOsc(GLNodeValue value) {
        return value instanceof GLNodeValue.MapValue map && GLNodeValue.of("osc").equals(map.values().get("source"));
    }
    public GLNodeValue value() {
        var values=new LinkedHashMap<String,Object>();
        values.put("source","osc");values.put("host",endpoint.host());values.put("port",endpoint.port());
        values.put("sender",sender);values.put("address",address);values.put("argument",argument);
        values.put("inputMin",inputMin);values.put("inputMax",inputMax);values.put("direct",direct);values.put("enabled",enabled);
        values.put("minimum",mapping.minimum());values.put("maximum",mapping.maximum());values.put("reverse",mapping.reversed());
        values.put("log",mapping.logarithmic());values.put("pickup",mapping.pickup());values.put("threshold",threshold);values.put("toggle",toggle);
        if(interpolation!=null)values.put("timing",interpolation.value().toJavaValue());
        if(control!=null)values.put("control",control.value().toJavaValue());
        return GLNodeValue.of(values);
    }
    public static OscDriverBinding read(GLNodeValue value) {
        if(!isOsc(value))throw new IllegalArgumentException("Invalid OSC assignment");
        var map=((GLNodeValue.MapValue)value).values();var s=new NodeState(map);
        double port=s.number("port",9000),argument=s.number("argument",0);
        if(port!=Math.rint(port)||argument!=Math.rint(argument))throw new IllegalArgumentException("Invalid OSC source");
        return new OscDriverBinding(new OscInput.Endpoint(s.text("host","127.0.0.1"),(int)port),s.text("sender",""),s.text("address","/value"),(int)argument,
            s.number("inputMin",0),s.number("inputMax",1),s.flag("direct",false),s.flag("enabled",true),
            new GLDriverMapping(s.number("minimum",0),s.number("maximum",1),s.flag("reverse",false),s.flag("log",false),s.flag("pickup",false)),
            s.number("threshold",.5),s.flag("toggle",false),map.containsKey("timing")?ControlInterpolationSettings.read(map.get("timing")):null,map.containsKey("control")?DriverControlSettings.read(map.get("control")):null);
    }
    public double normalized(double value){return Math.max(0,Math.min(1,(value-inputMin)/(inputMax-inputMin)));}
    public boolean matches(OscInput.Event event){return enabled&&endpoint.equals(event.endpoint())&&(sender.isEmpty()||sender.equals(event.sender()))&&address.equals(event.message().address())&&argument<event.message().arguments().size();}
    public static Double number(Object value){double n=value instanceof Number x?x.doubleValue():value instanceof Boolean b?b?1:0:Double.NaN;return Double.isFinite(n)?n:null;}
    public DriverControlSettings controls(){double on=inputMin+threshold*(inputMax-inputMin);return control!=null?control:new DriverControlSettings(inputMin,inputMax,enabled,direct,toggle?DriverControlSettings.Mode.TOGGLE:DriverControlSettings.Mode.AUTO,on,Math.max(-Double.MAX_VALUE,Math.nextDown(on)),Map.of());}
    public OscDriverBinding withEnabled(boolean enabled){return new OscDriverBinding(endpoint,sender,address,argument,inputMin,inputMax,direct,enabled,mapping,threshold,toggle,interpolation,controls().enabled(enabled));}
}
