package com.vin.easyknack.nodes;

import java.util.List;

@RegisterNode(id="easyknack.audio.granulator",title="Granulator",category=NodeCategory.EFFECT,kind=NodeKind.AUDIO)
public final class GranulatorNode extends BasicNode {
    public static final PropertyId BUFFER=new PropertyId("buffer"),OUT=new PropertyId("audio-out"),
        POSITION=new PropertyId("position"),SPREAD=new PropertyId("spread"),DURATION=new PropertyId("duration"),
        VARIATION=new PropertyId("variation"),DENSITY=new PropertyId("density"),SPEED=new PropertyId("speed"),
        JITTER=new PropertyId("jitter"),SEED=new PropertyId("seed"),
        WINDOW=new PropertyId("window"),NORMALIZE=new PropertyId("normalize");
    public enum Window {
        HANN,TRIANGLE;
        public String id(){return name().toLowerCase(java.util.Locale.ROOT);}
        @Override public String toString(){return NodeText.text("granulator.window."+id(),name());}
    }
    @Override public void define(NodeBuilder n,NodeState s){
        n.addOutput(OUT,"Audio Out").rate(ProcessingRate.AUDIO);
        n.addInput(BUFFER,"Buffer").dataType(PortDataType.HISTORY).signal(SignalCategory.HISTORY).rate(ProcessingRate.CONTROL);
        n.addInput(POSITION,"Position",Editor.Slider.bar(.5,0,1)).signal(SignalCategory.VALUE).rates(PortRates.AUDIO_CONTROL)
            .tooltip(NodeText.text("granulator.position.hint","File: beginning to end. Recording: oldest to newest safe grain start. Sampled at grain start."));
        n.addInput(SPREAD,"Position spread",Editor.Slider.bar(1,0,1)).signal(SignalCategory.VALUE).rates(PortRates.AUDIO_CONTROL)
            .tooltip(NodeText.text("granulator.spread.hint","Width of the random start-position interval, as a fraction of the available buffer. Clipped at its edges."));
        n.addInput(DURATION,"Grain duration",Editor.Slider.button(50,.1,10000.).formats(UnitFormats.TIME_MS)).signal(SignalCategory.VALUE).rates(PortRates.AUDIO_CONTROL);
        n.addInput(VARIATION,"Duration variation",Editor.Slider.bar(0,0,1)).signal(SignalCategory.VALUE).rates(PortRates.AUDIO_CONTROL)
            .tooltip(NodeText.text("granulator.variation.hint","Uniform duration variation: Duration × (1 ± Variation). Sampled at grain start."));
        n.addInput(DENSITY,"Density",Editor.Slider.button(40,0.,1000.).formats(UnitFormats.FREQUENCY)).signal(SignalCategory.VALUE).rates(PortRates.AUDIO_CONTROL)
            .tooltip(NodeText.text("granulator.density.hint","Requested grain starts per second across all voices. 0 stops new grains; existing grains finish."));
        n.addInput(SPEED,"Speed",Editor.Slider.button(1,-8.,8.)).signal(SignalCategory.VALUE).rates(PortRates.AUDIO_CONTROL)
            .tooltip(NodeText.text("granulator.speed.hint","Playback ratio held per grain; negative reverses playback, 0 holds a sample."));
        n.addInput(JITTER,"Timing randomness",Editor.Slider.bar(0,0,1)).signal(SignalCategory.VALUE).rates(PortRates.AUDIO_CONTROL);
        n.addInput(SEED,"Seed",Editor.Slider.button(-1,-1.,16777215.).integers().discrete()).signal(SignalCategory.VALUE).rate(ProcessingRate.CONTROL)
            .tooltip(NodeText.text("granulator.seed.hint","-1 uses the node identity. Changing Seed restarts the grain sequence. Stereo copies share the sequence."));
        n.addEditor(WINDOW,"Envelope",Editor.comboBox(List.of(Window.values()),Window.HANN,Window::id)).inspectorOnly();
        n.addEditor(NORMALIZE,"Normalize overlap",new Editor.CheckBox(true)).inspectorOnly()
            .tooltip(NodeText.text("granulator.normalize.hint","Reduce overlapping grains by 1 / sqrt(max(1, sum of squared envelope weights)). This is not a limiter or measured loudness matching."));
    }
    @Override public NativeProcessor processor(){return new NativeProcessor("granulator","nodes/GranulatorNode.hpp",ParameterContract.builder()
        .source(BUFFER).source(POSITION).value(POSITION).source(SPREAD).value(SPREAD)
        .source(DURATION).value(DURATION).source(VARIATION).value(VARIATION).source(DENSITY).value(DENSITY)
        .source(SPEED).value(SPEED).source(JITTER).value(JITTER).source(SEED).integer(SEED)
        .value(WINDOW).value(NORMALIZE).build());}
}
