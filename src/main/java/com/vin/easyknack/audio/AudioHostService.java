package com.vin.easyknack.audio;

import java.util.concurrent.*;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;
import com.vin.easyknack.app.ApplicationSettings;
import com.vin.easyknack.app.ApplicationSettings.AudioRenderMode;

/** Coalesces live graph updates; owns the child process and its control connection. */
public final class AudioHostService implements AutoCloseable {
    public enum State { STOPPED, STARTING, RUNNING, PAUSED, STOPPING, CLOSED }
    public record VolumeKeyEvent(int percent,int targets) { }
    private volatile State state=State.STOPPED;
    private volatile Consumer<State> stateListener=value->{ };
    private volatile Consumer<VolumeKeyEvent> volumeKeyListener=value->{ };
    private long lastVolumeKey;
    public State state() { return state; }
    public void setStateListener(Consumer<State> listener) { stateListener=listener; SwingUtilities.invokeLater(()->listener.accept(state)); }
    public void setVolumeKeyListener(Consumer<VolumeKeyEvent> listener) { volumeKeyListener=listener; }
    private void state(State value) {
        if(closed && value!=State.CLOSED) return;
        if(state==value) return;
        state=value;
        SwingUtilities.invokeLater(()->{
            if(state!=State.RUNNING)AudioAnalysis.clear();
            stateListener.accept(state);
        });
    }
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "EasyKnack audio control"); thread.setDaemon(true); return thread;
    });
    private volatile boolean wanted;
    private volatile boolean closed;
    private record GraphUpdate(String command, String error, java.nio.file.Path executable) { }
    private java.nio.file.Path openedExecutable;
    private int openedRate,openedFrames;
    private AudioRenderMode openedMode;
    private volatile GraphUpdate graph = new GraphUpdate("GRAPH 0", null, null);
    private GraphUpdate rejectedGraph;
    private final boolean nullDevice;
    private volatile Consumer<String> listener = text -> { };
    private volatile Consumer<String> loadListener = text -> { };
    private volatile Consumer<AudioDiagnostics> diagnosticsListener=value->{};
    private boolean diagnosticsUnavailable, formulaConsoleUnavailable;
    public void setDiagnosticsListener(Consumer<AudioDiagnostics> listener){diagnosticsListener=listener;}
    public void resetDiagnostics(){worker.execute(()->{if(client!=null)try{client.command("DIAGNOSTICS_RESET");}catch(java.io.IOException e){status(com.vin.easyknack.i18n.AppText.literal("Diagnostics reset failed: ")+e.getMessage());}});}
    private AudioHostClient client;
    private boolean playing;
    private boolean retainedGraph;
    public void trigger(String nodeId){trigger(nodeId, "TRIGGER ");}
    public void driverTrigger(String nodeId){trigger(nodeId, "DRIVER_TRIGGER ");}
    private void trigger(String nodeId, String command){
        if(closed||!wanted)return;
        if(!nodeId.matches("[A-Za-z0-9_.:/-]+"))throw new IllegalArgumentException(com.vin.easyknack.i18n.AppText.literal("Invalid trigger node ID"));
        worker.execute(()->{
            if(!closed&&wanted&&graph.error()==null&&!java.util.Objects.equals(graph.command(),sent))tick();
            if(!closed&&wanted&&playing&&client!=null)try{client.command(command+nodeId);}
            catch(java.io.IOException failure){status(com.vin.easyknack.i18n.AppText.literal("Trigger failed: ")+failure.getMessage());}
        });
    }
    private record DriverFrame(GraphUpdate graph, String command) {}
    private final java.util.concurrent.ArrayBlockingQueue<DriverFrame> driverFrames =
            new java.util.concurrent.ArrayBlockingQueue<>(4096);

    public void driverValues(long receivedNanos,int clock,String values) {
        if (closed || !wanted) return;
        if (!driverFrames.offer(new DriverFrame(graph, receivedNanos==0 ? "DRIVER_VALUES " + values : "DRIVER_VALUES_AT " + clock + " " + receivedNanos + " " + values))) {
            status("Driver input queue full");
        }
    }

    private void sendDriverFrames(GraphUpdate latest) throws java.io.IOException {
        if (!playing) {
            driverFrames.clear();
            return;
        }
        for (int i = 0; i < 128; i++) {
            var frame = driverFrames.peek();
            if (frame == null) return;
            if (frame.graph() != latest) {
                if (graph != latest) return;
                driverFrames.poll();
                continue;
            }
            if (!latest.command().equals(sent)) return;
            try {
                if ("OK BUSY".equals(client.command(frame.command()))) return;
            } catch(AudioHostClient.CommandRejectedException rejected){
                driverConfigurationError(rejected.getMessage());
            }
            driverFrames.poll();
        }
    }

    public void driverConfiguration(String command){
        if(closed)return;
        if(!driverFrames.offer(new DriverFrame(graph,command)))driverConfigurationError("Driver input queue full");
    }

    public void driverConfigurationError(String reason){status("Driver configuration: "+reason);}

    private String sent;
    private String sentDrivers;
    private volatile boolean discoveryRequested = true;
    private long nextDiscovery, nextMeters, nextVolumes, nextAnalysis;
    private String sentAudioLevels;
    private boolean audioLevelsUnsupported;
    private long clipUntil;
    private String routingStatus = "";
    private volatile String volumeLinks="VOLUME_LINKS";
    private String sentVolumeLinks;
    private boolean volumeKeysUnavailable;
    public void setVolumeLinks(java.util.Set<String> ids) {
        volumeLinks="VOLUME_LINKS"+ids.stream().sorted().map(id->" "+AudioEndpoint.hex(id)).collect(java.util.stream.Collectors.joining());
    }
    @FunctionalInterface interface CommandSender {void send(String command)throws java.io.IOException;}
    void sendVolumeLinks(CommandSender sender)throws java.io.IOException{
        String requested=volumeLinks;
        if(!requested.equals(sentVolumeLinks)){sender.send(requested);sentVolumeLinks=requested;}
    }

    public AudioHostService() { this(true); }
    AudioHostService(boolean poll) { this(poll, false); }
    AudioHostService(boolean poll, boolean nullDevice) {
        this.nullDevice = nullDevice;
        MidiDevices.setKeyboardWakeup(()->{if(!closed)try{worker.execute(()->{try{sendKeyboard();}catch(Exception failure){status(com.vin.easyknack.i18n.AppText.literal("MIDI keyboard: ")+failure.getMessage());MidiDevices.requestPanic();}});}catch(RejectedExecutionException ignored){}});
        if(poll) worker.scheduleWithFixedDelay(this::tick, 0, 20, TimeUnit.MILLISECONDS);
    }
    private void sendKeyboard() throws java.io.IOException {
        var events=MidiDevices.drainKeyboard();
        if(client!=null&&!events.isEmpty())client.command("MIDI_KEYBOARD "+events.size()+events.stream().map(e->" "+e).collect(java.util.stream.Collectors.joining()));
    }
    public void setStatusListener(Consumer<String> listener) { this.listener = listener; }
    public void setLoadListener(Consumer<String> listener) { loadListener = listener; }
    private void loadStatus(String text) { SwingUtilities.invokeLater(() -> { if (!closed) loadListener.accept(text); }); }
    public void update(String graph) { update(graph,null); }
    public void update(String graph,java.nio.file.Path executable) {
        var next=new GraphUpdate(graph,null,executable);
        if(!next.equals(this.graph))this.graph=next;
    }
    public synchronized void start() {
        if(closed || state!=State.STOPPED) return;
        wanted=true; state(State.STARTING); status(graph.error()==null?com.vin.easyknack.i18n.AppText.literal("Audio startet ..."):"Audio pausiert: "+graph.error());
    }
    public synchronized void stop() {
        if(closed || !wanted) return;
        wanted=false; state(State.STOPPING);
    }
    public void refreshEndpoints() { discoveryRequested = true; }
    /** Reopen the matched plugin host on the control worker, preserving the requested play state. */
    public void reloadHost() {
        worker.execute(()->{
            if(closed)return;
            if(client!=null)client.close();client=null;playing=false;sent=null;sentVolumeLinks=null;
            rejectedGraph=null;discoveryRequested=true;lastVolumeKey=0;
        });
    }
    public void invalidGraph(String message) { graph = new GraphUpdate(null, message,graph.executable()); status(com.vin.easyknack.i18n.AppText.literal("Audio pausiert: ") + message); }
    private void status(String text) { SwingUtilities.invokeLater(() -> { if (!closed) listener.accept(text); }); }

    void tick() {
        if (closed) return;
        try {
            GraphUpdate latest=graph;
            var executable=latest.executable()==null?AudioHostClient.defaultExecutable():latest.executable();
            var format=AudioProcessing.format();int rate=format.sampleRate(),frames=format.blockFrames();
            var mode=nullDevice?AudioRenderMode.REALTIME:ApplicationSettings.audioRenderMode();
            if(client!=null&&(!java.util.Objects.equals(openedExecutable,executable)||openedRate!=rate||openedFrames!=frames||openedMode!=mode)){
                client.close();client=null;playing=false;sent=null;sentVolumeLinks=null;
                rejectedGraph=null;discoveryRequested=true;lastVolumeKey=0;
            }
            if (client == null && (wanted || discoveryRequested)) {
                discoveryRequested = false;
                client = new AudioHostClient();
                client.start(executable,nullDevice,rate,frames,mode);openedMode=mode;openedExecutable=executable;openedRate=rate;openedFrames=frames;sentDrivers=null;
                diagnosticsUnavailable=false;
                sentAudioLevels=null;audioLevelsUnsupported=false;clipUntil=0;
                SwingUtilities.invokeLater(()->diagnosticsListener.accept(null));
                nextDiscovery = 0;
            }
            if (client == null) return;
            double outputDb=nullDevice?ApplicationSettings.DEFAULT_OUTPUT_DB:ApplicationSettings.audioOutputDb();
            boolean limitRecording=!nullDevice&&ApplicationSettings.limitRecordingPeak();
            String levels="AUDIO_LEVELS "+outputDb+" "+(limitRecording?1:0);
            if(!audioLevelsUnsupported&&!levels.equals(sentAudioLevels)){
                try{client.command(levels);sentAudioLevels=levels;}
                catch(AudioHostClient.CommandRejectedException unsupported){audioLevelsUnsupported=true;}
            }
            String drivers=MidiDriverInput.command();
            if(!drivers.equals(sentDrivers)){client.command(drivers);sentDrivers=drivers;}
            var driverEvents=MidiDriverInput.parse(client.command("MIDI_DRIVER_EVENTS"));
            MidiDriverInput.publishDriver(driverEvents);
            if(!driverEvents.isEmpty())SwingUtilities.invokeLater(()->{if(!closed)MidiDriverInput.publish(driverEvents);});
            if(MidiDevices.takePanic())client.command("MIDI_PANIC");
            sendKeyboard();
            if (latest.error() == null && latest != rejectedGraph && !latest.command().equals(sent)) {
                try { client.command(latest.command()); sent = latest.command(); rejectedGraph = null; retainedGraph=false; }
                catch (AudioHostClient.CommandRejectedException failure) {
                    // File-buffer load failures retain the previous graph and playback.
                    retainedGraph=failure.getMessage().contains("FILE_BUFFER_LOAD:") && sent!=null;
                    if(!retainedGraph){playing = false; sent = null;} rejectedGraph = latest;
                    status((retainedGraph?com.vin.easyknack.i18n.AppText.text("buffer.previousGraph"):com.vin.easyknack.i18n.AppText.literal("Audio pausiert: ")) + failure.getMessage());
                }
            }
            boolean valid = latest.error() == null && (latest != rejectedGraph || retainedGraph);
            boolean next = wanted && valid;
            boolean stopped=playing&&!next;
            if (playing != next) {
                client.command(next ? "PLAY" : "STOP"); playing = next;
                status(next ? com.vin.easyknack.i18n.AppText.format(mode==AudioRenderMode.REALTIME?"settings.audioActive":"settings.offlineActive",rate,frames) : valid ? com.vin.easyknack.i18n.AppText.literal("Audio gestoppt") : "Audio pausiert: " + latest.error());
            }
            state(wanted && !valid ? State.PAUSED : playing ? State.RUNNING : State.STOPPED);
            sendDriverFrames(latest);
            if(stopped){
                var finalAnalysis=AudioAnalysis.parse(client.command("ANALYSIS"));
                if(!finalAnalysis.isEmpty())SwingUtilities.invokeLater(()->{if(!closed)AudioAnalysis.publish(finalAnalysis);});
            }

            sendVolumeLinks(client::command);
            for(var request:AudioDeviceVolumes.drain().entrySet()) {
                try { client.command("VOLUME "+AudioEndpoint.hex(request.getKey())+" "+request.getValue()); }
                catch(java.io.IOException failure) { status(com.vin.easyknack.i18n.AppText.literal("Gerätelautstärke: ")+failure.getMessage()); }
            }
            if (System.nanoTime() >= nextVolumes) {
            nextVolumes = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(100);
            String volumeResponse=client.command("VOLUMES");
            var volumes=AudioDeviceVolumes.parse(volumeResponse);
            String[] key=client.command("VOLUME_KEY_EVENT").split(" ");
            if(key.length!=4 || !key[0].equals("OK")) throw new IllegalArgumentException(com.vin.easyknack.i18n.AppText.literal("Invalid volume key event"));
            long sequence=Long.parseLong(key[1]);
            if(sequence!=lastVolumeKey) {
                lastVolumeKey=sequence;
                var event=new VolumeKeyEvent((int)Math.round(Double.parseDouble(key[2])*100),Integer.parseInt(key[3]));
                SwingUtilities.invokeLater(()->{ if(!closed) volumeKeyListener.accept(event); });
            }
            boolean unavailable=!volumeLinks.equals("VOLUME_LINKS") && volumeResponse.startsWith("OK 0");
            if(unavailable && !volumeKeysUnavailable) status(com.vin.easyknack.i18n.AppText.literal("Lautstärketasten: Kopplung oder ausgewähltes Windows-Gerät nicht verfügbar"));
            volumeKeysUnavailable=unavailable;
            SwingUtilities.invokeLater(()->{ if(!closed) AudioDeviceVolumes.publish(volumes); });
            }
            if (discoveryRequested || System.nanoTime() >= nextDiscovery) {
                discoveryRequested = false;
                var endpoints = AudioEndpoints.parse(client.command("ENDPOINTS"));
                var midiDevices = MidiDevices.parse(client.command("MIDI_INPUTS"));
                SwingUtilities.invokeLater(() -> {if(!closed)MidiDevices.publish(midiDevices);});
                SwingUtilities.invokeLater(() -> { if (!closed) AudioEndpoints.publish(endpoints); });
                nextDiscovery = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
            }
            if(System.nanoTime()>=nextAnalysis){
                if(!formulaConsoleUnavailable)try{
                    var response=client.command("FORMULA_CONSOLE");
                    if(response.length()>3){
                        var lines=java.util.Arrays.stream(response.substring(3).split(" ")).map(AudioEndpoint::unhex).toList();
                        SwingUtilities.invokeLater(()->{if(!closed)FormulaConsole.append(lines);});
                    }
                }catch(AudioHostClient.CommandRejectedException unsupported){formulaConsoleUnavailable=true;}
                nextAnalysis=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(playing?50:250);
                var analysis=AudioAnalysis.parse(client.command("ANALYSIS"));
                if(!analysis.isEmpty())SwingUtilities.invokeLater(()->{if(!closed){
                    if(state==State.RUNNING)AudioAnalysis.publish(analysis);
                    else {var recordings=new java.util.HashMap<String,AudioAnalysis.Frame>();analysis.forEach((id,frame)->{if(frame.values().length>0&&frame.values()[0]==-9151)recordings.put(id,frame);});if(!recordings.isEmpty())AudioAnalysis.publish(recordings);}
                }});
            }
            if (System.nanoTime() < nextMeters) return;
            nextMeters = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(250);
            String meter=playing?AudioLoad.parse(client.command("STATS")).label():"Render — "+state;
            if(!diagnosticsUnavailable)try{
                var diagnostic=AudioDiagnostics.parse(client.command("DIAGNOSTICS"));
                SwingUtilities.invokeLater(()->{if(!closed)diagnosticsListener.accept(diagnostic);});
                meter=playing&&diagnostic.frames()>0?diagnostic.label():"Render — "+state;
            }catch(java.io.IOException unsupported){diagnosticsUnavailable=true;SwingUtilities.invokeLater(()->diagnosticsListener.accept(null));}
            if(!audioLevelsUnsupported){
                if(client.command("OUTPUT_CLIP").equals("OK 1"))clipUntil=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
                if(playing&&mode==AudioRenderMode.REALTIME&&System.nanoTime()<clipUntil)
                    meter+=" · "+com.vin.easyknack.i18n.AppText.text("audio.outputClip");
            }else if(outputDb!=ApplicationSettings.DEFAULT_OUTPUT_DB||limitRecording){
                meter+=" · "+com.vin.easyknack.i18n.AppText.text("audio.levelsUnsupported");
            }
            loadStatus(meter);
            String routing = AudioEndpoint.unhex(client.command("ROUTING_STATUS").substring(3));
            if (state != State.PAUSED && !routing.equals(routingStatus)) {
                routingStatus = routing;
                status(routing.isEmpty() ? (playing ? com.vin.easyknack.i18n.AppText.format("settings.audioActive",rate,frames) : com.vin.easyknack.i18n.AppText.literal("Audio gestoppt")) : routing);
            }
        } catch (Exception failure) {
            wanted = false; playing = false; sent = null; sentVolumeLinks=null;
            lastVolumeKey=0; state(State.STOPPED);
            SwingUtilities.invokeLater(()->AudioDeviceVolumes.publish(java.util.Map.of()));
            SwingUtilities.invokeLater(MidiDevices::unavailable);
            if (client != null) client.close(); client = null;
            status(com.vin.easyknack.i18n.AppText.literal("Audiohost: ") + failure.getMessage());
            loadStatus("DSP —");
            SwingUtilities.invokeLater(() -> {
                if (!closed) AudioEndpoints.publish(new AudioEndpoints.Snapshot(
                        new AudioEndpoints.Capabilities(false, false, false, false, false),
                        AudioEndpoints.current().endpoints().stream().map(e -> new AudioEndpoint(e.id(), e.name(), e.type(), e.input(), false, false)).toList()));
            });
        }
    }

    @Override public synchronized void close() {
        if(closed) return;
        closed = true; wanted = false;
        MidiDevices.setKeyboardWakeup(()->{});MidiDevices.drainKeyboard();
        state(State.CLOSED);
        AudioDeviceVolumes.drain();
        SwingUtilities.invokeLater(()->AudioDeviceVolumes.publish(java.util.Map.of()));
        SwingUtilities.invokeLater(MidiDevices::unavailable);
        worker.execute(() -> {
            try { if (client != null) client.close(); }
            finally { client = null; driverFrames.clear(); }
        });
        worker.shutdown();
        // Closing the last window can end the JVM before the daemon worker
        // reaches the queued cleanup. Keep the JVM alive until it finishes.
        var shutdown = new Thread(() -> {
            boolean interrupted = false;
            try {
                while (!worker.isTerminated()) {
                    try { worker.awaitTermination(1, TimeUnit.SECONDS); }
                    catch (InterruptedException failure) { interrupted = true; }
                }
            } finally {
                if (interrupted) Thread.currentThread().interrupt();
            }
        }, "EasyKnack audio shutdown");
        shutdown.setDaemon(false);
        shutdown.start();
    }
}

