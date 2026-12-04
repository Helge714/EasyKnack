package com.vin.easyknack.nodes;

@RegisterNode(id="easyknack.audio.impulsenoise",title="Impulse Noise",category=NodeCategory.GENERATOR,kind=NodeKind.AUDIO)
public final class ImpulseNoiseNode extends BasicNode {
    public static final PropertyId DENSITY=new PropertyId("density"),SEED=new PropertyId("seed"),MODE=new PropertyId("mode");
    private enum Mode {
        INDEPENDENT,VELVET;
        String id(){return name().toLowerCase(java.util.Locale.ROOT);}
        @Override public String toString(){return NodeText.text("impulsenoise.mode."+id(),this==VELVET?"Velvet":"Independent");}
    }
    @Override public boolean supportsSampleFeedback(){return true;}
    @Override public void define(NodeBuilder n,NodeState s){
        n.addOutput(new PropertyId("audio-out"),"Audio Out").signal(SignalCategory.AUDIO).rate(ProcessingRate.AUDIO);
        n.addOutput(new PropertyId("trigger"),"Trigger").dataType(PortDataType.TRIGGER).signal(SignalCategory.TRIGGER).rate(ProcessingRate.EVENT);
        n.addInput(DENSITY,"Density",Editor.Slider.button(1000,0.,com.vin.easyknack.audio.AudioProcessing.SAMPLE_RATE).formats(UnitFormats.CLOCK))
            .signal(SignalCategory.VALUE).rates(PortRates.AUDIO_CONTROL)
            .tooltip(NodeText.text("impulsenoise.density.help","Mean impulses per second, capped at the sample rate. Zero stops and clears the pending cell. Velvet samples density at each new cell."));
        n.addInput(SEED,"Seed",Editor.Slider.button(-1,-1.,16777215.).integers().discrete()).signal(SignalCategory.VALUE).rate(ProcessingRate.CONTROL);
        n.addEditor(MODE,"Distribution",Editor.comboBox(java.util.List.of(Mode.values()),Mode.INDEPENDENT,Mode::id));
    }
    @Override public NativeProcessor processor(){return new NativeProcessor("impulsenoise","nodes/ImpulseNoiseNode.hpp",
        ParameterContract.builder().source(DENSITY).value(DENSITY).source(SEED).integer(SEED).value(MODE).build());}
}
