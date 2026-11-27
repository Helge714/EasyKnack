package com.vin.easyknack.audio;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import com.vin.easyknack.app.ApplicationSettings;
class AudioFormatSettingsTest {
 @Test void storedFormatUpdatesUnitsAndFeedbackClockAndRejectsInvalidBlocks()throws Exception{
  int rate=ApplicationSettings.audioSampleRate(),frames=ApplicationSettings.audioBlockFrames();
  try{
   ApplicationSettings.saveAudioFormat(96000,512);AudioProcessing.refresh();assertEquals(96000,AudioProcessing.SAMPLE_RATE);assertEquals(512,AudioProcessing.BLOCK_FRAMES);
   assertEquals(96000,ApplicationSettings.audioSampleRate());assertThrows(IllegalArgumentException.class,()->ApplicationSettings.saveAudioFormat(48000,511));
  }finally{ApplicationSettings.saveAudioFormat(rate,frames);AudioProcessing.refresh();}
 }
 @Test @EnabledIfSystemProperty(named="easyknack.test.audioformat",matches="true")
 void nativeHostActuallyRendersAtTheRequestedFormat()throws Exception{
  var executable=java.nio.file.Path.of(System.getProperty("easyknack.audio.host"));
  for(int[] format:new int[][]{{44100,64},{96000,512},{48000,2048}})try(var client=new AudioHostClient()){
   client.start(executable,true,format[0],format[1]);client.command("GRAPH 2 a value 1 @ c - out out 0 0 @ a a");client.command("PLAY");
   AudioDiagnostics diagnostics=null;long end=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
   while(System.nanoTime()<end){diagnostics=AudioDiagnostics.parse(client.command("DIAGNOSTICS"));if(diagnostics.blocks()>0)break;Thread.sleep(20);}
   assertNotNull(diagnostics);assertTrue(diagnostics.blocks()>0);assertEquals(format[0],diagnostics.sampleRate());assertEquals(format[1],diagnostics.frames());client.command("STOP");
  }
 }
}
