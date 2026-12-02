package com.vin.easyknack.nodes;

@RegisterNode(id="easyknack.analysis.spectrumviewer",title="Analysis Viewer",category=NodeCategory.ANALYSIS,kind=NodeKind.ANALYSIS)
public final class SpectrumViewerNode extends BasicNode {
    public static final PropertyId IN=new PropertyId("analysis"),VIEW=new PropertyId("view"),GRAPH=new PropertyId("graph"),RANGE=new PropertyId("range");
    public static final PropertyId MIRROR=new PropertyId("mirror-lags"),FULL_LAG=new PropertyId("full-lag-range"),MAX_LAG=new PropertyId("maximum-lag");
    /** Read-only presentation hint supplied by the workspace, never persisted. */
    public static final String SOURCE_KIND="easyknack.presentation.analysis-kind";
    @Override public com.vingame.glswing.node.GLNodeResizeMode resizeMode(){return com.vingame.glswing.node.GLNodeResizeMode.BOTH;}
    @Override public void updateEditor(PropertyId id,com.vingame.glswing.component.GLContainer control,NodeState state){
        if(control instanceof AnalysisEditor.Plot plot){plot.configure(state.number(RANGE,1),0,0);plot.setSpectrumPhase(state.text(VIEW,"auto").equals("phase"));plot.setCorrelationView(state.flag(MIRROR,true),state.flag(FULL_LAG,true)?0:state.number(MAX_LAG,.1));}
    }
    public void define(NodeBuilder n,NodeState s){
        n.addEditor(GRAPH,"Analysis",new AnalysisEditor(true,true)).keepVisibleOnHide().growVertically();
        n.addInput(IN,"Analysis").dataType(PortDataType.ANALYSIS).signal(SignalCategory.ANALYSIS).rate(ProcessingRate.CONTROL);
        n.addEditor(VIEW,"Data",Editor.comboBox(java.util.List.of("Auto","Magnitude","Phase","Power","Correlation"),"Auto",v->v.toLowerCase(java.util.Locale.ROOT)))
            .tooltip(com.vin.easyknack.i18n.AppText.literal("Auto follows the incoming analysis: spectrum or autocorrelation. Unsupported selections fall back to the source's default view."));
        n.addEditor(RANGE,"Vertical range",Editor.Slider.button(s.text(VIEW,"magnitude").equals("phase")?Math.PI:1,.001,null));
        boolean lags=s.text(VIEW,"auto").equals("correlation")||s.text(VIEW,"auto").equals("auto")&&!s.text(SOURCE_KIND,"unknown").equals("spectrum");
        n.addEditor(MIRROR,"Mirror lags",Editor.checkBox(true)).inspectorOnly().visible(lags)
            .tooltip(NodeText.text("analysis.lags.help","Autocorrelation only: show negative and positive lags, or only nonnegative lags. Auto follows the connected source; unknown sources keep these settings available."));
        n.addEditor(FULL_LAG,"Entire lag range",Editor.checkBox(true)).inspectorOnly().visible(lags);
        n.addEditor(MAX_LAG,"Maximum lag",Editor.Slider.button(.1,.000001,null).formats(UnitFormats.TIME_SECONDS)).inspectorOnly().visible(lags&&!s.flag(FULL_LAG,true))
            .tooltip(NodeText.text("analysis.maxLag.help","Display up to this lag on each shown side, limited to available data. Does not change the correlation calculation."));
    }
    public NativeProcessor processor(){return new NativeProcessor("spectrumviewer","nodes/SpectrumViewerNode.hpp",ParameterContract.builder().source(IN).value(VIEW).build());}
}
