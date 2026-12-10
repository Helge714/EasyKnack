package com.vin.easyknack.nodes;

@RegisterNode(id="easyknack.audio.recorder",title="Audio Recorder",category=NodeCategory.OUTPUT,kind=NodeKind.AUDIO)
public final class AudioRecorderNode extends BasicNode {
 public static final PropertyId FORMAT=new PropertyId("format"),PEAK=new PropertyId("peak-mode"),CEILING=new PropertyId("peak-ceiling");
 public static final PropertyId FILE=new PropertyId("file"),CHANNELS=new PropertyId("channels"),OVERWRITE=new PropertyId("overwrite"),DIGITS=new PropertyId("digits"),AUDIO=new PropertyId("audio-in"),START=new PropertyId("start"),STOP=new PropertyId("stop"),STATUS=new PropertyId("status");
 public void define(NodeBuilder n,NodeState s){
  var format=s.text(FORMAT,"auto");
  n.addEditor(FILE,"Recording file",new com.vin.easyknack.ui.RecordingFileEditor(format.equals("auto")?"":format.equals("mp3")?"mp3":"wav")).editorCopyable(false).keepVisibleOnHide();
  n.addEditor(FORMAT,"File format",Editor.comboBox(java.util.List.of("From filename","Float WAV","PCM WAV 16 bit","PCM WAV 24 bit","MP3"),"From filename",
    option->switch(option){case "Float WAV"->"float";case "PCM WAV 16 bit"->"pcm16";case "PCM WAV 24 bit"->"pcm24";case "MP3"->"mp3";default->"auto";}));
  n.addEditor(PEAK,"Recording level",Editor.comboBox(java.util.List.of("Original level","Attenuate peaks"),"Original level",
    option->option.equals("Original level")?"original":"limit")).inspectorOnly();
  n.addEditor(CEILING,"Peak ceiling",Editor.Slider.button(-1,-24.,0.).formats(new UnitFormats(UnitFormat.DB,UnitFormat.DB,java.util.List.of(UnitFormat.DB))))
    .inspectorOnly().visible(s.text(PEAK,"original").equals("limit"));
  n.addEditor(STATUS,"Recording status",new com.vin.easyknack.ui.RecordingStatusEditor()).editorCopyable(false).keepVisibleOnHide();
  n.addEditor(new PropertyId("save-recording"),"Save recording as",new com.vin.easyknack.ui.RecordingExportEditor()).inspectorOnly().editorCopyable(false);
  n.addEditor(CHANNELS,"Channels",new Editor.ComboBox<String>(java.util.List.of("Mono","Stereo"),"Stereo",v->v));
  n.addEditor(OVERWRITE,"Overwrite",new Editor.CheckBox(false));
  n.addEditor(DIGITS,"Index digits",Editor.Slider.button(4,1.,12.).integers().discrete()).inspectorOnly().enabled(!s.flag(OVERWRITE,false));
  n.addInput(AUDIO,"Audio In");
  n.addInput(START,"Start",new Editor.Trigger()).dataType(PortDataType.TRIGGER).signal(SignalCategory.TRIGGER).rate(ProcessingRate.EVENT);
  n.addInput(STOP,"Stop",new Editor.Trigger()).dataType(PortDataType.TRIGGER).signal(SignalCategory.TRIGGER).rate(ProcessingRate.EVENT);
 }
 public NativeProcessor processor(){return new NativeProcessor("audiorecorder","nodes/AudioRecorderNode.hpp",ParameterContract.builder()
  .source(AUDIO).source(START).source(STOP)
  .mapped(FILE,AudioRecorderNode::recordingTarget)
  .mapped(CHANNELS,s->s.text(CHANNELS,"Stereo").equals("Mono")?"1":"2").value(OVERWRITE).integer(DIGITS).build());}
 private static String recordingTarget(NodeState state){
  var path=state.text(FILE,"");
  if(path.isBlank())return "none";
  var format=state.text(FORMAT,"auto");
  if(!format.equals("auto")){
   var file=java.nio.file.Path.of(path);
   var name=file.getFileName().toString().replaceFirst("(?i)\\.(wav|mp3)$","");
   path=file.resolveSibling(name+(format.equals("mp3")?".mp3":".wav")).toString();
  }
  var bits=format.equals("pcm16")?16:format.equals("pcm24")?24:32;
  var ceiling=state.number(CEILING,-1);
  var limit=state.text(PEAK,"original").equals("limit")&&Double.isFinite(ceiling)?Double.toString(Math.max(-24,Math.min(0,ceiling))):"off";
  return bits+":"+limit+":"+java.util.HexFormat.of().formatHex(path.getBytes(java.nio.charset.StandardCharsets.UTF_8));
 }
}
