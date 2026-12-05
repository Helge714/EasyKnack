package com.vin.easyknack.nodes;

@RegisterNode(id="easyknack.audio.sinecloud", title="Sine Cloud", category=NodeCategory.GENERATOR, kind=NodeKind.AUDIO)
public final class SineCloudNode extends BasicNode {
    private static final double NYQUIST=com.vin.easyknack.audio.AudioProcessing.SAMPLE_RATE*.5;
    public static final PropertyId COUNT=new PropertyId("count"), MIN=new PropertyId("minimum"),
        MAX=new PropertyId("maximum"), SEED=new PropertyId("seed"), SPACING=new PropertyId("bin-spacing"), RANDOMIZE=new PropertyId("randomize"), MODE=new PropertyId("mode"),
        DISTRIBUTION=new PropertyId("distribution"), AMPLITUDE=new PropertyId("amplitude-variation"),
        DRIFT=new PropertyId("drift"), DRIFT_TIME=new PropertyId("drift-time"), LIFE=new PropertyId("lifetime");
    @Override public void define(NodeBuilder node,NodeState state){
        node.addOutput(new PropertyId("audio-out"),"Audio Out").rate(ProcessingRate.AUDIO);
        node.addOutput(new PropertyId("actual-count"),"Actual count").signal(SignalCategory.VALUE).rate(ProcessingRate.CONTROL);
        node.addOutput(new PropertyId("period"),"Period").formats(UnitFormats.TIME_SECONDS).signal(SignalCategory.VALUE).rate(ProcessingRate.CONTROL);
        node.addInput(COUNT,"Count",Editor.Slider.button(10000,1d,10000000d).integers().discrete()).signal(SignalCategory.VALUE).rate(ProcessingRate.CONTROL);
        node.addInput(MIN,"Min Frequency",Editor.Slider.button(20,.00001,NYQUIST).formats(UnitFormats.FREQUENCY).discrete()).signal(SignalCategory.VALUE).rate(ProcessingRate.CONTROL);
        node.addInput(MAX,"Max Frequency",Editor.Slider.button(Math.min(20000,NYQUIST),.00001,NYQUIST).formats(UnitFormats.FREQUENCY).discrete()).signal(SignalCategory.VALUE).rate(ProcessingRate.CONTROL);
        node.addInput(SEED,"Seed",Editor.Slider.button(0,0d,16777215d).integers().discrete()).signal(SignalCategory.VALUE).rate(ProcessingRate.CONTROL);
        node.addEditor(MODE,"Synthesis",Editor.comboBox(java.util.List.of("Table","Live"),"Table",v->v.toLowerCase(java.util.Locale.ROOT)))
            .tooltip(NodeText.text("sinecloud.live.help","Table preserves the looping research stimulus (up to 10 million tones). Live uses continuous-frequency oscillators, capped at 16384; Actual count reports the limit. Live level is energy-scaled, not peak-normalized."));
        boolean live=state.text(MODE,"table").equals("live");
        node.addEditor(DISTRIBUTION,"Frequency distribution",Editor.comboBox(java.util.List.of("Even","Uniform","Log uniform"),"Uniform",v->v.toLowerCase(java.util.Locale.ROOT).replace(' ','-'))).inspectorOnly().visible(live);
        node.addEditor(AMPLITUDE,"Amplitude variation",Editor.Slider.bar(0,0,1).formats(UnitFormats.PROPORTION)).inspectorOnly().visible(live);
        node.addInput(DRIFT,"Drift [cents]",Editor.Slider.button(0,0d,2400d)).signal(SignalCategory.VALUE).rate(ProcessingRate.CONTROL).visible(live);
        node.addEditor(DRIFT_TIME,"Drift time",Editor.Slider.button(1,.01,60d).formats(UnitFormats.TIME_SECONDS)).inspectorOnly().visible(live);
        node.addInput(LIFE,"Lifetime",Editor.Slider.button(0,0d,60d).formats(UnitFormats.TIME_SECONDS)).signal(SignalCategory.VALUE).rate(ProcessingRate.CONTROL).visible(live)
            .tooltip(NodeText.text("sinecloud.lifetime.help","Zero sustains voices. Otherwise each voice receives a random lifetime between half and all of this duration, a Hann envelope and new frequency/amplitude/phase on rebirth."));
        node.addEditor(SPACING,"Max Bin Spacing",Editor.Slider.button(.01,.001,1000d).formats(UnitFormats.FREQUENCY).discrete()).visible(!live);
        node.addEditor(RANDOMIZE,"Randomize phases",new Editor.CheckBox(true));
    }
    @Override public NativeProcessor processor(){
        return new NativeProcessor("sinecloud","nodes/SineCloudNode.hpp",ParameterContract.builder()
            .source(COUNT).integer(COUNT).source(MIN).value(MIN).source(MAX).value(MAX).source(SEED).integer(SEED).value(RANDOMIZE).value(SPACING).value(MODE).value(DISTRIBUTION).value(AMPLITUDE).source(DRIFT).value(DRIFT).value(DRIFT_TIME).source(LIFE).value(LIFE).build());
    }
}
