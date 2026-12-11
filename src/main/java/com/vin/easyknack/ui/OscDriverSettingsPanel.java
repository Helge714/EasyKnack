package com.vin.easyknack.ui;

import com.vin.easyknack.audio.OscInput;
import com.vingame.glswing.component.GLContainer;
import com.vingame.glswing.node.model.GLNodeValue;
import com.vingame.glswing.ui.*;
import java.util.*;
import java.util.function.Consumer;

/** Explicit apply keeps source/range edits atomic and reports validation without changing the assignment. */
public final class OscDriverSettingsPanel extends GLContainer {
    private final List<GLContainer> rows=new ArrayList<>();
    private final GLNumberSpinner port=new GLNumberSpinner(1,65535,9000),argument=new GLNumberSpinner(1,256,1);
    private final GLNumberSpinner inputMin=new GLNumberSpinner(0),inputMax=new GLNumberSpinner(1),threshold=new GLNumberSpinner(0,1,.5);
    private final GLTextEditor address=new GLTextEditor(),sender=new GLTextEditor();
    private final GLCheckBox network=new GLCheckBox(AppText.text("osc.network")),direct=new GLCheckBox(AppText.text("osc.direct")),enabled=new GLCheckBox(AppText.text("osc.enabled")),toggle=new GLCheckBox(AppText.text("osc.toggle"));
    private final GLLabel status=new GLLabel("");
    private final MidiDriverSettingsPanel mapping;
    private MidiDriverBinding draft;
    public OscDriverSettingsPanel(OscDriverBinding binding,GLDriverTarget target,Consumer<GLNodeValue> changed,boolean continuous){this(binding,target,changed,continuous,null);}
    OscDriverSettingsPanel(OscDriverBinding binding,GLDriverTarget target,Consumer<GLNodeValue> changed,boolean continuous,OscMonitor.Row observed){
        port.setIntegerValuesOnly(true);argument.setIntegerValuesOnly(true);
        inputMin.setRange(-Double.MAX_VALUE,Double.MAX_VALUE);inputMax.setRange(-Double.MAX_VALUE,Double.MAX_VALUE);
        row(enabled);row(network);field("osc.port",port);field("osc.sender",sender);field("osc.address",address);field("osc.argument",argument);
        field("osc.inputMin",inputMin);field("osc.inputMax",inputMax);
        if(observed!=null){var calibrate=new GLButton(AppText.text("osc.calibrate"));calibrate.setEnabled(Double.isFinite(observed.minimum)&&observed.minimum<observed.maximum);calibrate.addActionListener(e->{inputMin.setValue(observed.minimum);inputMax.setValue(observed.maximum);});row(calibrate);}
        row(direct);
        if(target!=null&&(target.kind()==GLDriverTarget.Kind.TOGGLE||target.kind()==GLDriverTarget.Kind.ACTION)){field("osc.threshold",threshold);if(target.kind()==GLDriverTarget.Kind.TOGGLE)row(toggle);}
        draft=proxy(binding);
        mapping=new MidiDriverSettingsPanel(draft,target!=null&&target.kind()==GLDriverTarget.Kind.NUMBER?target:null,v->draft=MidiDriverBinding.read(v),continuous,false);
        addGL(mapping);
        var apply=new GLButton(AppText.text("osc.apply"));apply.addActionListener(e->{try{
            var value=new OscDriverBinding(new OscInput.Endpoint(network.isSelected()?"0.0.0.0":"127.0.0.1",(int)port.getValue()),sender.getText().strip(),address.getText().strip(),(int)argument.getValue()-1,
                inputMin.getValue(),inputMax.getValue(),direct.isSelected(),enabled.isSelected(),draft.mapping(),threshold.getValue(),toggle.isSelected(),draft.interpolation());
            changed.accept(value.value());status.setText(AppText.text("osc.saved"));
        }catch(RuntimeException ex){status.setText(ex.getMessage());}});
        row(apply);row(status);update(binding);setPreferredGLSize(500,rows.size()*32+mapping.getPreferredGLSize().height()+30);
    }
    private static MidiDriverBinding proxy(OscDriverBinding b){return new MidiDriverBinding("0","OSC",0,0,true,b.mapping(),false,64,b.interpolation());}
    public void update(OscDriverBinding b){
        network.setSelected(b.endpoint().host().equals("0.0.0.0"));port.setValue(b.endpoint().port());sender.setText(b.sender());address.setText(b.address());argument.setValue(b.argument()+1);
        inputMin.setValue(b.inputMin());inputMax.setValue(b.inputMax());direct.setSelected(b.direct());enabled.setSelected(b.enabled());threshold.setValue(b.threshold());toggle.setSelected(b.toggle());
        draft=proxy(b);mapping.update(draft);
    }
    private void row(GLContainer c){rows.add(c);addGL(c);}
    private void field(String key,GLContainer c){row(new GLLabel(AppText.text(key)));row(c);}
    @Override protected void resized(float w,float h){float y=8;for(int i=0;i<rows.size();i++){if(i==rows.size()-2){float height=mapping.getPreferredGLSize().height();mapping.setBounds(8,y,w-16,height);y+=height+8;}rows.get(i).setBounds(8,y,w-16,28);y+=32;}}
    @Override protected void record(com.vingame.glswing.rendering.GLContext2D c){}
}
