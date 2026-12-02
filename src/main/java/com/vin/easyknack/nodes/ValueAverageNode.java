package com.vin.easyknack.nodes;

@RegisterNode(id="easyknack.analysis.valueaverage",title="Value Average",category=NodeCategory.ANALYSIS,kind=NodeKind.ANALYSIS)
public final class ValueAverageNode extends BasicNode {
    public static final PropertyId IN=new PropertyId("in"),OUT=new PropertyId("out");
    public static final PropertyId MEASURE=new PropertyId("measure");
    public static final PropertyId DEVIATION=new PropertyId("deviation"),MINIMUM=new PropertyId("minimum"),MAXIMUM=new PropertyId("maximum");
    public void define(NodeBuilder n,NodeState s){
        n.addOutput(OUT,"Mean").signal(SignalCategory.VALUE).rate(ProcessingRate.AUDIO);
        AverageMeasurement.outputs(n);
        n.addOutput(DEVIATION,"Standard Deviation").signal(SignalCategory.VALUE).rate(ProcessingRate.AUDIO)
            .tooltip("Population standard deviation of accepted values, in the same unit as the input. Zero until at least two values are accepted.");
        n.addOutput(MINIMUM,"Minimum").signal(SignalCategory.VALUE).rate(ProcessingRate.AUDIO);
        n.addOutput(MAXIMUM,"Maximum").signal(SignalCategory.VALUE).rate(ProcessingRate.AUDIO);
        n.addInput(IN,"Value",Editor.Slider.button(0)).signal(SignalCategory.VALUE).rates(PortRates.AUDIO_CONTROL);
        AverageMeasurement.settings(n,s);
        n.addInput(MEASURE,"Measure").optional().signal(SignalCategory.TRIGGER).dataType(PortDataType.TRIGGER).rate(ProcessingRate.EVENT)
            .tooltip(NodeText.text("average.measure.help","Connected: accept one value per trigger during acquisition. Unconnected: measure each audio sample or once per control block. Connect FFT Frame to measure each window."));
    }
    public NativeProcessor processor(){return new NativeProcessor("valueaverage","nodes/ValueAverageNode.hpp",AverageMeasurement.contract(IN,true,MEASURE));}
    @Override public void mute(MuteRouting r,NodeState s){r.connect(IN,OUT);}
    @Override public void insert(InsertionRouting r,NodeState s){r.connect(IN,OUT);}
}
