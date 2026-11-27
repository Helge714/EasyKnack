package com.vin.easyknack.audio;
/** Requested DSP clock; a host process uses one immutable format for its lifetime. */
public final class AudioProcessing {
    public static volatile double SAMPLE_RATE=com.vin.easyknack.app.ApplicationSettings.audioSampleRate();
    public static volatile int BLOCK_FRAMES=com.vin.easyknack.app.ApplicationSettings.audioBlockFrames();
    public record Format(int sampleRate,int blockFrames){}
    private static volatile Format format=new Format((int)SAMPLE_RATE,BLOCK_FRAMES);
    public static Format format(){return format;}
    private static final java.util.concurrent.CopyOnWriteArrayList<Runnable> listeners=new java.util.concurrent.CopyOnWriteArrayList<>();
    public static void addFormatListener(Runnable listener){listeners.addIfAbsent(listener);}
    public static void removeFormatListener(Runnable listener){listeners.remove(listener);}
    public static void refresh(){
        int rate=com.vin.easyknack.app.ApplicationSettings.audioSampleRate(),frames=com.vin.easyknack.app.ApplicationSettings.audioBlockFrames();
        if(format.sampleRate()==rate&&format.blockFrames()==frames)return;SAMPLE_RATE=rate;BLOCK_FRAMES=frames;format=new Format(rate,frames);
        for(var listener:listeners){if(javax.swing.SwingUtilities.isEventDispatchThread())listener.run();else javax.swing.SwingUtilities.invokeLater(listener);}
    }
    private AudioProcessing(){}
}
