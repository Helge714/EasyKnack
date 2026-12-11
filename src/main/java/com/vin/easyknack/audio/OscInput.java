package com.vin.easyknack.audio;

import java.net.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/** Shared UDP listeners. Bounded network work; monitor subscriptions run on the EDT and driver subscriptions run on the receiver thread. */
public final class OscInput {
    public record Endpoint(String host, int port) {
        public Endpoint {
            if (!Set.of("127.0.0.1", "0.0.0.0").contains(host) || port < 1 || port > 65535)
                throw new IllegalArgumentException("Invalid OSC endpoint");
        }
    }
    public record Message(String address, List<Object> arguments) { }
    public record Event(Endpoint endpoint, String sender, Message message, long receivedNanos) { }
    private static final Map<Endpoint, Receiver> RECEIVERS = new HashMap<>();
    private OscInput() { }
    public static boolean exactAddress(String address) {
        return address!=null&&address.startsWith("/")&&address.length()<=1024
                &&address.chars().noneMatch(c->Character.isWhitespace(c)||c==0||"*?[]{},#".indexOf(c)>=0);
    }

    public static final class Subscription implements AutoCloseable {
        private final Receiver receiver;
        private final Consumer<Event> listener;
        private final boolean direct;
        private boolean closed;
        private Subscription(Receiver receiver, Consumer<Event> listener, boolean direct) { this.receiver=receiver; this.listener=listener; this.direct=direct; }
        public String error() { return receiver.error; }
        public long dropped() { return receiver.dropped.get(); }
        public void retry() { requireEdt();if(!closed&&!receiver.error.isEmpty())receiver.start(); }
        @Override public void close() {
            requireEdt();
            if (closed) return;
            closed=true; (direct?receiver.directListeners:receiver.listeners).remove(listener);
            if (receiver.listeners.isEmpty()&&receiver.directListeners.isEmpty()) { RECEIVERS.remove(receiver.endpoint); receiver.close(); }
        }
    }
    public static Subscription subscribe(Endpoint endpoint, Consumer<Event> listener) {
        return subscribe(endpoint,listener,false);
    }
    public static Subscription subscribeDriver(Endpoint endpoint, Consumer<Event> listener) {
        return subscribe(endpoint,listener,true);
    }
    private static Subscription subscribe(Endpoint endpoint,Consumer<Event> listener,boolean direct){
        requireEdt();
        var receiver=RECEIVERS.computeIfAbsent(endpoint, Receiver::new);
        (direct?receiver.directListeners:receiver.listeners).add(listener);
        return new Subscription(receiver,listener,direct);
    }
    private static void requireEdt() {
        if (!java.awt.EventQueue.isDispatchThread()) throw new IllegalStateException("OSC subscriptions require EDT");
    }
    private static final class Receiver implements AutoCloseable {
        final Endpoint endpoint;
        final List<Consumer<Event>> listeners=new java.util.concurrent.CopyOnWriteArrayList<>();
        final List<Consumer<Event>> directListeners=new java.util.concurrent.CopyOnWriteArrayList<>();
        final ArrayBlockingQueue<Event> queue=new ArrayBlockingQueue<>(4096);
        final AtomicLong dropped=new AtomicLong();
        final javax.swing.Timer timer=new javax.swing.Timer(16, e->drain());
        volatile String error="";
        volatile boolean closed;
        volatile DatagramSocket socket;
        Receiver(Endpoint endpoint) {
            this.endpoint=endpoint;
            start();
        }
        void start() {
            var previous=socket;socket=null;if(previous!=null)previous.close();queue.clear();error="";
            try {
                socket=new DatagramSocket(null);
                socket.bind(new InetSocketAddress(InetAddress.getByName(endpoint.host()),endpoint.port()));
                var active=socket;var thread=new Thread(()->receive(active),"EasyKnack OSC "+endpoint.port());
                thread.setDaemon(true); thread.start(); timer.start();
            } catch (Exception ex) { error=ex.toString(); if(socket!=null)socket.close(); }
        }
        void receive(DatagramSocket active) {
            byte[] bytes=new byte[65507];
            while(!closed) {
                var packet=new DatagramPacket(bytes,bytes.length);
                try {
                    active.receive(packet);
                    var messages=decode(Arrays.copyOfRange(packet.getData(),packet.getOffset(),packet.getOffset()+packet.getLength()));
                    long now=System.nanoTime(); String sender=packet.getAddress().getHostAddress();
                    for(var message:messages){
                        var event=new Event(endpoint,sender,message,now);
                        for(var listener:directListeners)listener.accept(event);
                        if(!listeners.isEmpty()&&!queue.offer(event))dropped.incrementAndGet();
                    }
                } catch(IllegalArgumentException ex) { dropped.incrementAndGet(); }
                catch(java.io.IOException ex) { if(!closed&&active==socket)error=ex.toString(); break; }
            }
        }
        void drain() {
            for(int i=0;i<256;i++) { var event=queue.poll(); if(event==null)break;
                for(var listener:List.copyOf(listeners))listener.accept(event);
            }
        }
        public void close(){closed=true;timer.stop();if(socket!=null)socket.close();queue.clear();}
    }

    /** Strict OSC scalar decoder; immediate bundles only. Reject the entire malformed packet. */
    public static List<Message> decode(byte[] packet) {
        try {
            if(packet.length==0||packet.length>65507||packet.length%4!=0)throw new IllegalArgumentException("Invalid OSC packet size");
            var result=new ArrayList<Message>(); decode(ByteBuffer.wrap(packet).order(ByteOrder.BIG_ENDIAN),result,0);
            return List.copyOf(result);
        } catch(BufferUnderflowException|IndexOutOfBoundsException ex) { throw new IllegalArgumentException("Truncated OSC packet",ex); }
    }
    private static void decode(ByteBuffer b,List<Message> result,int depth) {
        if(depth>8||result.size()>=1024)throw new IllegalArgumentException("OSC packet limit");
        String address=string(b);
        if(address.equals("#bundle")) {
            if(b.getLong()!=1)throw new IllegalArgumentException("Only immediate OSC bundles are supported");
            while(b.hasRemaining()) {
                int size=b.getInt();if(size<=0||size%4!=0||size>b.remaining())throw new IllegalArgumentException("Invalid OSC bundle size");
                var child=b.slice().order(ByteOrder.BIG_ENDIAN);child.limit(size);decode(child,result,depth+1);b.position(b.position()+size);
            }
            return;
        }
        if(!exactAddress(address))throw new IllegalArgumentException("Expected an exact OSC address");
        String types=string(b);if(!types.startsWith(",")||types.length()>257)throw new IllegalArgumentException("Invalid OSC type tags");
        var args=new ArrayList<Object>();
        for(int i=1;i<types.length();i++)args.add(switch(types.charAt(i)) {
            case 'i' -> b.getInt(); case 'f' -> b.getFloat(); case 'h' -> b.getLong(); case 'd' -> b.getDouble();
            case 's' -> string(b); case 'T' -> true; case 'F' -> false; case 'N' -> "nil"; case 'I' -> "impulse";
            case 'b' -> { int size=b.getInt();if(size<0||size>b.remaining())throw new IllegalArgumentException("Invalid blob size"); b.position(b.position()+size);padding(b);yield "blob ("+size+")"; }
            default -> throw new IllegalArgumentException("Unsupported OSC type");
        });
        if(b.hasRemaining())throw new IllegalArgumentException("Trailing OSC bytes");
        result.add(new Message(address,List.copyOf(args)));
    }
    private static String string(ByteBuffer b) {
        int start=b.position();while(b.get()!=0) { }
        int end=b.position()-1;
        var data=b.duplicate();data.position(start);data.limit(end);byte[] bytes=new byte[end-start];data.get(bytes);
        padding(b);return new String(bytes,StandardCharsets.UTF_8);
    }
    private static void padding(ByteBuffer b) { while(b.position()%4!=0)if(b.get()!=0)throw new IllegalArgumentException("Invalid OSC padding"); }
}
