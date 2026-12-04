package com.vin.easyknack.nodes;

import com.vin.easyknack.analysis.MeasurementTable;
import com.vin.easyknack.ui.MeasurementRecorderPanel;
import com.vingame.glswing.node.model.GLNodeValue;

@RegisterNode(id="easyknack.analysis.recorder",title="Measurement Recorder",category=NodeCategory.ANALYSIS,kind=NodeKind.ANALYSIS)
public final class MeasurementRecorderNode extends BasicNode {
    public static final PropertyId COUNT=new PropertyId("inputs"),RECORD=new PropertyId("record"),TABLE=new PropertyId("table"),CHANNEL=new PropertyId("channel");
    public static PropertyId input(int i){return new PropertyId("value-"+i);}
    public static int count(NodeState s){return Math.max(1,ParameterContract.inputCount(s,COUNT.value(),1));}
    public void define(NodeBuilder n,NodeState s){
        n.addEditor(TABLE,"Measurements",new TableEditor()).keepVisibleOnHide().editorCopyable(false);
        n.addInput(RECORD,"Record",new Editor.Trigger()).dataType(PortDataType.TRIGGER).signal(SignalCategory.TRIGGER).rate(ProcessingRate.EVENT)
            .tooltip("Append one row with all current input values at the trigger's sample position. Measurements are saved in this document.");
        n.addEditor(COUNT,"Inputs",Editor.Slider.button(1,1.,null).integers().discrete()).editorCopyable(false);
        n.addEditor(CHANNEL,"Channel",Editor.comboBox(java.util.List.of("Left","Right","Mix"),"Left",v->v.toLowerCase(java.util.Locale.ROOT))).inspectorOnly();
        n.addEditor(ValueSeries.SETTINGS,"Values",new ValueSeriesEditor(s,count(s))).inspectorOnly().editorCopyable(false);
        for(var entry:ValueSeries.visible(s,count(s))){
            n.addInput(input(entry.input()),entry.name()).signal(SignalCategory.VALUE).rates(PortRates.AUDIO_CONTROL);
        }
    }
    @Override public void updateEditor(PropertyId id,com.vingame.glswing.component.GLContainer control,NodeState state){
        if(control instanceof MeasurementRecorderPanel panel)panel.configure(state);
        if(control instanceof com.vin.easyknack.ui.ValueSeriesSettingsPanel panel)panel.configure(state);
    }
    private static final ParameterContract CONTRACT=contract();
    private static ParameterContract contract(){
        var b=ParameterContract.builder().source(RECORD).integer(COUNT).value(CHANNEL)
            .mapped(new PropertyId("generation"),s->MeasurementTable.generation(s.values().get(TABLE.value())));
        return b.sources(new PropertyId("values"),s->java.util.stream.IntStream.range(0,count(s)).mapToObj(MeasurementRecorderNode::input).toList())
            .mapped(new PropertyId("fallbacks"),s->java.util.stream.IntStream.range(0,count(s)).mapToObj(i->Double.toString(s.number(input(i),0))).collect(java.util.stream.Collectors.joining(":"))).build();
    }
    @Override public NativeProcessor processor(){return new NativeProcessor("measurementrecorder","nodes/MeasurementRecorderNode.hpp",CONTRACT);}
    private record TableEditor() implements Editor {
        public GLNodeValue defaultValue(){return MeasurementTable.empty();}
        public Control create(String label,java.util.function.Consumer<GLNodeValue> changed){
            var panel=new MeasurementRecorderPanel(changed);return new Control(panel,panel::update);
        }
    }
}
