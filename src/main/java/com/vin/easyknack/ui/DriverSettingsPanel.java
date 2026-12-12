package com.vin.easyknack.ui;

import com.vin.easyknack.audio.*;
import com.vingame.glswing.component.*;
import com.vingame.glswing.node.model.GLNodeValue;
import com.vingame.glswing.ui.*;
import java.util.*;
import java.util.function.*;

/** One draft form for both transports. Network data and MIDI Learn never save a draft. */
public class DriverSettingsPanel extends GLContainer implements AutoCloseable {
    private record Row(GLLabel label,GLContainer control,BooleanSupplier visible,boolean heading) { }
    private record ChoiceMode(DriverControlSettings.Mode mode){public String toString(){return AppText.text("driver.mode."+mode.name());}}
    private final List<GLCheckBox> clamps = List.of(
            new GLCheckBox(AppText.text("driver.clampMin")), new GLCheckBox(AppText.text("driver.clampMax")));
    private final List<Row> rows=new ArrayList<>();
    private final GLDriverTarget target;
    private final List<DriverChoices.Choice> choices;
    private final Consumer<GLNodeValue> changed;
    private final boolean continuous;
    private GLNodeValue last;
    private boolean updating,layouting,activeUi,disposed,inlineActions=true;
    private String previousSource="MIDI";
    private ControlInterpolationSettings documentDefaults=ControlInterpolationSettings.DEFAULT;
    final GLCheckBox enabled=new GLCheckBox(AppText.text("driver.active"));
    final GLComboBox<String> source=new GLComboBox<>(List.of("MIDI","OSC"));
    final GLComboBox<MidiDevices.Device> device=new GLComboBox<>();
    final GLComboBox<String> midiType=new GLComboBox<>(List.of("CC","Note"));
    final GLNumberSpinner channel=integer(1,16,1),number=integer(0,127,0),port=integer(1,65535,9000),argument=integer(1,256,1);
    final GLCheckBox network=new GLCheckBox(AppText.text("driver.network"));
    final GLTextEditor sender=new GLTextEditor();
    final OscCommandPicker command;
    final GLButton learn=new GLButton(AppText.text("driver.learn"));
    final GLNumberSpinner fromMin=number(0),fromMax=number(127),toMin=number(0),toMax=number(1),on=number(76.2),off=number(50.8);
    final GLComboBox<ChoiceMode> mode=new GLComboBox<>();
    final GLComboBox<String> curve=new GLComboBox<>(List.of("linear","log","direct"));
    final GLCheckBox pickup=new GLCheckBox(AppText.text("driver.pickup")),defaults=new GLCheckBox(AppText.text("driver.documentDefaults"));
    final GLComboBox<String> smoothing=new GLComboBox<>(List.of("buffered","adaptive","off"));
    final GLNumberSpinner bufferMs=new GLNumberSpinner(0,1000,50),minimumMs=new GLNumberSpinner(0,60000,5),maximumMs=new GLNumberSpinner(0,60000,50),smoothMs=new GLNumberSpinner(0,100,5);
    private final Map<String,GLNumberSpinner> exact=new LinkedHashMap<>();
    private final GLLabel sourceStatus=new GLLabel(""),inherited=new GLLabel(""),status=new GLLabel(""),live=new GLLabel("");
    private final GLButton save=new GLButton(AppText.text("save"));
    private final javax.swing.Timer timer=new javax.swing.Timer(200,e->refreshSource());
    private OscInput.Subscription osc;
    private OscInput.Endpoint endpoint;
    private AutoCloseable midiSubscription;
    private final Runnable devicesChanged=this::refreshDevices;
    private Double received;

    public DriverSettingsPanel(GLNodeValue value,GLDriverTarget target,Consumer<GLNodeValue> changed,boolean continuous){this(value,target,changed,continuous,List.of());}
    public DriverSettingsPanel(GLNodeValue value,GLDriverTarget target,Consumer<GLNodeValue> changed,boolean continuous,List<DriverChoices.Choice> choices){
        this.target=target;this.changed=changed;this.continuous=continuous;this.choices=List.copyOf(choices);pickup.setToolTipText(AppText.text("driver.pickupHint"));
        command=new OscCommandPicker(this::endpoint,address->refreshSource());
        sender.setToolTipText(AppText.text("driver.senderHint"));
        curve.setItemTextProvider(v->AppText.text("driver.curve."+v));smoothing.setItemTextProvider(v->AppText.text("driver.smoothing."+v));
        field(null,enabled,()->true);heading("driver.connection");field("driver.source",source,()->true);
        field("driver.device",device,()->!isOsc());field("driver.message",midiType,()->!isOsc());field(null,learn,()->!isOsc());
        field("driver.channel",channel,()->!isOsc());field("driver.number",number,()->!isOsc());
        field("driver.sender",sender,this::isOsc);field("osc.port",port,this::isOsc);field(null,network,this::isOsc);field("osc.address",command,this::isOsc);field("driver.argument",argument,this::isOsc);
        field(null,sourceStatus,()->!sourceStatus.getText().isBlank());
        var retry=new GLButton(AppText.text("osc.retry"));
        retry.addActionListener(e->{if(osc!=null){osc.retry();refreshSource();}});
        field(null,retry,()->isOsc()&&osc!=null&&!osc.error().isEmpty());
        heading("driver.mapping");field(null,new RangeFields(),()->true);
        field("driver.behavior",mode,()->kind()!=GLDriverTarget.Kind.NUMBER);
        field("driver.curve",curve,()->kind()==GLDriverTarget.Kind.NUMBER);field(null,pickup,()->kind()==GLDriverTarget.Kind.NUMBER);
        field("driver.thresholdOn",on,this::edges);field("driver.thresholdOff",off,this::edges);
        for(var choice:choices){var input=number(exact.size());exact.put(choice.id(),input);field(choice.label(),input,()->kind()==GLDriverTarget.Kind.CHOICE&&selectedMode()==DriverControlSettings.Mode.EXACT,true);}
        var ranges=new GLLabel("");field(null,ranges,()->kind()==GLDriverTarget.Kind.CHOICE&&selectedMode()==DriverControlSettings.Mode.RANGE);
        ranges.setText(AppText.text("driver.choiceRanges"));field(null,live,()->!live.getText().isBlank());
        heading("driver.smoothing");field(null,defaults,()->kind()==GLDriverTarget.Kind.NUMBER&&continuous);
        field(null,inherited,()->kind()!=GLDriverTarget.Kind.NUMBER||!continuous||defaults.isSelected());
        field("driver.smoothingMode",smoothing,this::customSmoothing);
        field("driver.bufferMs",bufferMs,()->customSmoothing()&&"buffered".equals(smoothing.getSelectedItem()));
        field("control.minimum",minimumMs,()->customSmoothing()&&"adaptive".equals(smoothing.getSelectedItem()));
        field("control.maximum",maximumMs,()->customSmoothing()&&"adaptive".equals(smoothing.getSelectedItem()));
        field("driver.roundMs",smoothMs,()->customSmoothing()&&!"off".equals(smoothing.getSelectedItem()));
        field(null,save,()->inlineActions);field(null,status,()->!status.getText().isBlank());
        source.addActionListener(e->{if(updating)return;stopLearn();if(!Objects.equals(previousSource,source.getSelectedItem())){double max=isOsc()?1:127;fromMin.setValue(0);fromMax.setValue(max);on.setValue(max*.6);off.setValue(max*.4);previousSource=source.getSelectedItem();}received=null;sourceStatus.setText("");refreshReceiver();relayout();});
        for(var box:List.of(enabled,defaults,network,pickup))box.addActionListener(e->{if(!updating){refreshReceiver();relayout();}});
        curve.addActionListener(e->relayout());mode.addActionListener(e->relayout());smoothing.addActionListener(e->relayout());
        port.addChangeListener(e->{if(!updating)refreshReceiver();});learn.addActionListener(e->{if(midiSubscription==null)startLearn();else stopLearn();});save.addActionListener(e->apply());
        for(var spin:List.of(fromMin,fromMax,toMin,toMax))spin.addChangeListener(e->preview());
        command.text.addTextChangeListener(e->{if(!updating)refreshSource();});
        MidiDevices.observe(devicesChanged);refreshDevices();update(value);setPreferredGLSize(560,preferredHeight(560));
    }
    private static GLNumberSpinner integer(int min,int max,int value){var s=new GLNumberSpinner(min,max,value);s.setIntegerValuesOnly(true);return s;}
    private static GLNumberSpinner number(double value){var s=new GLNumberSpinner(value);s.setRange(-Double.MAX_VALUE,Double.MAX_VALUE);return s;}
    private GLDriverTarget.Kind kind(){return target==null?GLDriverTarget.Kind.NUMBER:target.kind();}
    private boolean isOsc(){return "OSC".equals(source.getSelectedItem());}
    private boolean customSmoothing(){return kind()==GLDriverTarget.Kind.NUMBER&&continuous&&!defaults.isSelected();}
    private DriverControlSettings.Mode selectedMode(){return mode.getSelectedItem()==null?DriverControlSettings.Mode.RANGE:mode.getSelectedItem().mode();}
    private boolean edges(){return kind()==GLDriverTarget.Kind.TOGGLE||kind()==GLDriverTarget.Kind.ACTION||kind()==GLDriverTarget.Kind.CHOICE&&selectedMode()==DriverControlSettings.Mode.ADVANCE;}
    private OscInput.Endpoint endpoint(){return new OscInput.Endpoint(network.isSelected()?"0.0.0.0":"127.0.0.1",(int)port.getValue());}
    public DriverSettingsPanel withDocumentDefaults(ControlInterpolationSettings value){documentDefaults(value);return this;}
    public void documentDefaults(ControlInterpolationSettings value){documentDefaults=value;if(defaults.isSelected()){smoothing.setSelectedItem(!value.enabled()?"off":value.buffered()?"buffered":"adaptive");bufferMs.setValue(value.bufferMs());minimumMs.setValue(value.minimumMs());maximumMs.setValue(value.maximumMs());smoothMs.setValue(value.smoothing()?value.smoothingMs():0);}relayout();}
    void inlineActions(boolean value){inlineActions=value;relayout();}
    private void refreshDevices(){var selected=device.getSelectedItem();boolean before=updating;updating=true;try{device.removeAllItems();MidiDevices.current().forEach(device::addItem);if(selected!=null){var found=device.getItems().stream().filter(d->d.id().equals(selected.id())).findFirst().orElse(selected);if(!device.getItems().contains(found))device.addItem(found);device.setSelectedItem(found);}else device.setSelectedItem(MidiDevices.NONE);}finally{updating=before;}}
    private void startLearn(){
        if(isOsc()||disposed)return;MidiDriverInput.request(this,Set.of(),true);learn.setText(AppText.text("driver.stopLearn"));sourceStatus.setText(AppText.text("driver.learnHint"));relayout();
        midiSubscription=MidiDriverInput.listen(events->{for(var event:events)if(event.type()==0xb0||event.on()){
            updating=true;try{var d=MidiDevices.current().stream().filter(v->v.id().equals(event.device())).findFirst().orElse(new MidiDevices.Device(event.device(),"MIDI",true));if(!device.getItems().contains(d))device.addItem(d);device.setSelectedItem(d);channel.setValue(event.channel()+1);number.setValue(event.number());midiType.setSelectedItem(event.type()==0xb0?"CC":"Note");}finally{updating=false;}stopLearn();sourceStatus.setText(AppText.text("driver.learnedDraft"));relayout();break;}});
    }
    void stopLearn(){MidiDriverInput.release(this);if(midiSubscription!=null)try{midiSubscription.close();}catch(Exception ignored){}midiSubscription=null;learn.setText(AppText.text("driver.learn"));}
    private void refreshReceiver(){
        if(updating||!activeUi||disposed)return;
        var next=isOsc()?endpoint():null;
        if(!Objects.equals(next,endpoint)){if(osc!=null)osc.close();osc=null;endpoint=next;received=null;}
        if(next!=null&&osc==null){osc=OscInput.subscribe(next,OscMonitor.shared()::accept);osc.retry();}
        refreshSource();
    }
    private void refreshSource(){
        if(!isOsc()||disposed)return;
        command.refresh();
        if(osc!=null&&!osc.error().isEmpty()){sourceStatus.setText(AppText.format("osc.error",osc.error())+OscMonitorPanel.ownerHint(osc));received=null;preview();return;}
        var match=OscMonitor.shared().rows("").stream().filter(r->r.key.endpoint().equals(endpoint())&&r.key.address().equals(command.text.getText())&&r.key.argument()==(int)argument.getValue()-1&&(sender.getText().isBlank()||r.key.sender().equals(sender.getText().strip()))).max(Comparator.comparingLong(r->r.received)).orElse(null);
        received=match==null?null:OscDriverBinding.number(match.value);
        sourceStatus.setText(match==null?(osc==null?AppText.text("driver.waitingSource"):AppText.format("osc.listening",endpoint.host(),endpoint.port(),osc.dropped())):AppText.format("driver.lastSeen",Math.max(0,(System.nanoTime()-match.received)/1_000_000_000L))+" · "+match.displayValue());preview();
    }
    private void preview(){if(received==null){live.setText("");relayout();return;}try{var b=draft();live.setText(AppText.format("driver.preview",received,kind()==GLDriverTarget.Kind.NUMBER?b.mapRaw(received):received));}catch(RuntimeException ex){live.setText("");}relayout();}
    public DriverBinding draft(){
        double low=toMin.getValue(),high=toMax.getValue();boolean reverse=low>high;
        if(target!=null&&kind()==GLDriverTarget.Kind.NUMBER&&(Math.min(low,high)<target.minimum()||Math.max(low,high)>target.maximum()))throw new IllegalArgumentException(AppText.text("driver.targetRange"));
        if("log".equals(curve.getSelectedItem())&&Math.min(low,high)<=0)throw new IllegalArgumentException(AppText.text("driver.invalidMapping"));
        var map=new GLDriverMapping(Math.min(low,high),Math.max(low,high),reverse,"log".equals(curve.getSelectedItem()),pickup.isSelected());
        var values=new LinkedHashMap<String,Double>();if(selectedMode()==DriverControlSettings.Mode.EXACT)exact.forEach((key,spin)->values.put(key,spin.getValue()));
        if(edges()&&off.getValue()>=on.getValue())throw new IllegalArgumentException(AppText.text("driver.invalidThresholds"));
        var control=new DriverControlSettings(fromMin.getValue(),fromMax.getValue(),enabled.isSelected(),"direct".equals(curve.getSelectedItem()),kind()==GLDriverTarget.Kind.NUMBER?DriverControlSettings.Mode.RANGE:selectedMode(),on.getValue(),off.getValue(),values,clamps.get(0).isSelected(),clamps.get(1).isSelected());
        var timing=defaults.isSelected()?null:new ControlInterpolationSettings(!"off".equals(smoothing.getSelectedItem()),minimumMs.getValue(),maximumMs.getValue(),"buffered".equals(smoothing.getSelectedItem()),bufferMs.getValue(),smoothMs.getValue()>0,smoothMs.getValue());
        if(isOsc())return new OscDriverBinding(endpoint(),sender.getText().strip(),command.text.getText().strip(),(int)argument.getValue()-1,control.fromMin(),control.fromMax(),control.direct(),control.enabled(),map,.5,selectedMode()==DriverControlSettings.Mode.TOGGLE,timing,control);
        var d=device.getSelectedItem();if(d==null||d.id().equals("0"))throw new IllegalArgumentException(AppText.text("driver.chooseDevice"));
        return new MidiDriverBinding(d.id(),d.name(),(int)channel.getValue()-1,(int)number.getValue(),"CC".equals(midiType.getSelectedItem()),map,selectedMode()==DriverControlSettings.Mode.GATE,64,timing,control);
    }
    public boolean apply(){try{var value=draft().value();changed.accept(value);last=value;status.setText(AppText.text("driver.saved"));relayout();return true;}catch(RuntimeException ex){status.setText(ex.getMessage());relayout();return false;}}
    public void update(GLNodeValue value){
        if(value!=null&&value.equals(last))return;last=value;updating=true;
        try{
            DriverBinding b=value==null?initial():DriverBinding.read(value);var c=b.controls();
            boolean oscSource=b instanceof OscDriverBinding;source.setSelectedItem(oscSource?"OSC":"MIDI");previousSource=source.getSelectedItem();enabled.setSelected(c.enabled());
            if(b instanceof OscDriverBinding o){port.setValue(o.endpoint().port());network.setSelected(o.endpoint().host().equals("0.0.0.0"));command.text.setText(o.address());argument.setValue(o.argument()+1);sender.setText(o.sender());}
            else if(b instanceof MidiDriverBinding m){var d=device.getItems().stream().filter(v->v.id().equals(m.device())).findFirst().orElse(new MidiDevices.Device(m.device(),m.name(),false));if(!device.getItems().contains(d))device.addItem(d);device.setSelectedItem(d);channel.setValue(m.channel()+1);number.setValue(m.number());midiType.setSelectedItem(m.cc()?"CC":"Note");if(command.text.getText().isBlank())command.text.setText("/value");}
            clamps.get(0).setSelected(c.clampToMin());clamps.get(1).setSelected(c.clampToMax());
            fromMin.setValue(c.fromMin());fromMax.setValue(c.fromMax());toMin.setValue(b.mapping().reversed()?b.mapping().maximum():b.mapping().minimum());toMax.setValue(b.mapping().reversed()?b.mapping().minimum():b.mapping().maximum());
            curve.setSelectedItem(c.direct()?"direct":b.mapping().logarithmic()?"log":"linear");pickup.setSelected(b.mapping().pickup());on.setValue(c.on());off.setValue(c.off());
            mode.removeAllItems();var available=switch(kind()){case CHOICE->choices.isEmpty()?List.of(DriverControlSettings.Mode.RANGE,DriverControlSettings.Mode.ADVANCE):List.of(DriverControlSettings.Mode.RANGE,DriverControlSettings.Mode.EXACT,DriverControlSettings.Mode.ADVANCE);case TOGGLE->List.of(DriverControlSettings.Mode.GATE,DriverControlSettings.Mode.TOGGLE);case ACTION->List.of(DriverControlSettings.Mode.PULSE);default->List.of(DriverControlSettings.Mode.RANGE);};available.forEach(v->mode.addItem(new ChoiceMode(v)));
            var selected=c.mode();if(selected==DriverControlSettings.Mode.LEGACY_NOTE){selected=kind()==GLDriverTarget.Kind.CHOICE?DriverControlSettings.Mode.ADVANCE:kind()==GLDriverTarget.Kind.TOGGLE&&b instanceof MidiDriverBinding m&&!m.hold()?DriverControlSettings.Mode.TOGGLE:available.get(0);on.setValue(1);off.setValue(0);}if(!available.contains(selected))selected=available.get(0);mode.setSelectedItem(new ChoiceMode(selected));
            int i=0;for(var entry:exact.entrySet())entry.getValue().setValue(c.choices().getOrDefault(entry.getKey(),(double)i++));
            defaults.setSelected(b.interpolation()==null);var timing=b.interpolation()==null?documentDefaults:b.interpolation();smoothing.setSelectedItem(!timing.enabled()?"off":timing.buffered()?"buffered":"adaptive");bufferMs.setValue(timing.bufferMs());minimumMs.setValue(timing.minimumMs());maximumMs.setValue(timing.maximumMs());smoothMs.setValue(timing.smoothing()?timing.smoothingMs():0);
        }finally{updating=false;}
        refreshReceiver();relayout();
    }
    private DriverBinding initial(){double low=target==null?0:target.minimum(),high=target==null?1:target.maximum();if(!Double.isFinite(low)||low==-Double.MAX_VALUE)low=0;if(!Double.isFinite(high)||high==Double.MAX_VALUE)high=Math.max(1,target==null?1:target.read());return new MidiDriverBinding("0",MidiDevices.NONE.name(),0,0,true,new GLDriverMapping(low,high,false,false,false),false,64,null,new DriverControlSettings(0,127,true,false,DriverControlSettings.Mode.AUTO,76.2,50.8,Map.of()));}
    private void heading(String key) {
        var label = new GLLabel(AppText.text(key));
        label.setVerticalAlignment(GLLabel.VerticalAlignment.CENTER);
        rows.add(new Row(null, label, () -> true, true));
        addGL(label);
    }
    private void field(String key,GLContainer control,BooleanSupplier visible){field(key,control,visible,false);}
    private void field(String text,GLContainer control,BooleanSupplier visible,boolean literal){var label=text==null?null:new GLLabel(literal?text:AppText.text(text));rows.add(new Row(label,control,visible,false));if(label!=null){label.setVerticalAlignment(GLLabel.VerticalAlignment.CENTER);addGL(label);}addGL(control);}
    private float rowHeight(Row row,float w){return row.control() instanceof RangeFields?kind()==GLDriverTarget.Kind.NUMBER?156:62:row.label()!=null&&w<380?62:30;}
    private float preferredHeight(float w){float y=8;for(var row:rows)if(row.visible().getAsBoolean())y+=rowHeight(row,w)+(row.heading()?24:12);return y+8;}
    private void relayout(){
        if(updating||layouting)return;
        String description;
        if(kind()!=GLDriverTarget.Kind.NUMBER||!continuous)description=AppText.text("driver.discreteSmoothing");
        else if(!documentDefaults.enabled())description=AppText.text("driver.smoothing.off");
        else if(documentDefaults.buffered())description=AppText.format("driver.inherited",AppText.text("driver.smoothing.buffered"),documentDefaults.bufferMs(),documentDefaults.smoothing()?documentDefaults.smoothingMs():0);
        else description=AppText.format("driver.inheritedAdaptive",documentDefaults.minimumMs(),documentDefaults.maximumMs(),documentDefaults.smoothing()?documentDefaults.smoothingMs():0);
        inherited.setText(description);pickup.setEnabled(!"direct".equals(curve.getSelectedItem()));resized(getWidth(),getHeight());
    }
    @Override protected void resized(float w,float h){if(layouting)return;layouting=true;try{float y=8;for(var row:rows){boolean visible=row.visible().getAsBoolean();row.control().setVisible(visible);if(row.label()!=null)row.label().setVisible(visible);if(!visible)continue;if(row.heading()){
            y+=12;
            var label=(GLLabel)row.control();
            var style=getGLTheme().labelStyle();
            var font=style.font();
            label.setGLStyle(style.withFont(new GLFontSpec(font.family(), font.style() | java.awt.Font.BOLD, font.size())));
        }float height=rowHeight(row,w);if(row.label()==null)row.control().setBounds(12,y,Math.max(0,w-24),height);else if(w<380){row.label().setBounds(12,y,Math.max(0,w-24),24);row.control().setBounds(12,y+28,Math.max(0,w-24),30);}else{row.label().setBounds(12,y,150,30);row.control().setBounds(174,y,Math.max(0,w-186),30);}y+=height+12;}setPreferredGLSize(560,y+8);}finally{layouting=false;}}
    @Override protected void record(com.vingame.glswing.rendering.GLContext2D c){}
    @Override protected void attached(GLParent parent){super.attached(parent);if(!disposed){activeUi=true;var policy=MidiDrivers.documentDefaults(this);if(policy!=null)documentDefaults(policy);timer.start();refreshReceiver();}}
    @Override protected void detached(GLParent parent){stopMonitoring();super.detached(parent);}
    private void stopMonitoring(){activeUi=false;timer.stop();stopLearn();if(osc!=null)osc.close();osc=null;endpoint=null;}
    public void close(){disposed=true;stopMonitoring();}
    private final class RangeFields extends GLContainer {
        private final List<GLLabel> labels=List.of(new GLLabel("From min"),new GLLabel("From max"),new GLLabel("To min"),new GLLabel("To max"));
        private final List<GLNumberSpinner> inputs=List.of(fromMin,fromMax,toMin,toMax);
        RangeFields(){labels.forEach(this::addGL);inputs.forEach(this::addGL);clamps.forEach(this::addGL);}
        protected void resized(float w,float h){float col=Math.max(0,(w-20)/2);for(int i=0;i<4;i++){boolean visible=i<2||kind()==GLDriverTarget.Kind.NUMBER;labels.get(i).setVisible(visible);inputs.get(i).setVisible(visible);float x=i%2*(col+20),y=i/2*68;if(i>=2){var clamp=clamps.get(i-2);clamp.setVisible(visible&&!"direct".equals(curve.getSelectedItem()));clamp.setBounds(x,y+58,col,26);clamp.setToolTipText(AppText.text("driver.clampOutputHint"));}labels.get(i).setBounds(x,y,col,22);inputs.get(i).setBounds(x,y+26,col,30);}}
        protected void record(com.vingame.glswing.rendering.GLContext2D c){}
    }
}
