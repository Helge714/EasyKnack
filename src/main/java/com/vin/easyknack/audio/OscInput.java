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
    private static final Map<Integer, Receiver> RECEIVERS = new HashMap<>();
    private OscInput() { }
    public static boolean exactAddress(String address) {
        return address!=null&&address.startsWith("/")&&address.length()<=1024
                &&address.chars().noneMatch(c->Character.isWhitespace(c)||c==0||"*?[]{},#".indexOf(c)>=0);
    }

    public static final class Subscription implements AutoCloseable {
        private final Receiver receiver;
        private final Listener listener;
        private boolean closed;
        private Subscription(Receiver receiver, Listener listener) {
            this.receiver=receiver;
            this.listener=listener;
        }
        public String error() { return receiver.error; }
        public List<String> portOwners() { return receiver.portOwners; }
        public long dropped() { return receiver.dropped.get(); }
        public void retry() { requireEdt();if(!closed)receiver.bind(); }
        @Override public void close() {
            requireEdt();
            if (closed) return;
            closed=true;
            receiver.listeners.remove(listener);
            if(receiver.listeners.isEmpty()){
                RECEIVERS.remove(receiver.port);
                receiver.close();
            }else receiver.bind();
        }
    }

    private record Listener(Endpoint endpoint, Consumer<Event> consumer, boolean direct) {}
    private record Delivery(Event event, List<Listener> listeners) {}

    public static Subscription subscribe(Endpoint endpoint, Consumer<Event> listener) {
        return subscribe(endpoint,listener,false);
    }
    public static Subscription subscribeDriver(Endpoint endpoint, Consumer<Event> listener) {
        return subscribe(endpoint,listener,true);
    }
    private static Subscription subscribe(Endpoint endpoint,Consumer<Event> listener,boolean direct){
        requireEdt();
        var receiver=RECEIVERS.computeIfAbsent(endpoint.port(), Receiver::new);
        var registration=new Listener(endpoint,listener,direct);
        receiver.listeners.add(registration);
        receiver.bind();
        return new Subscription(receiver,registration);
    }
    private static void requireEdt() {
        if (!java.awt.EventQueue.isDispatchThread()) throw new IllegalStateException("OSC subscriptions require EDT");
    }
    private static final class Receiver implements AutoCloseable {
        final int port;
        final List<Listener> listeners=new java.util.concurrent.CopyOnWriteArrayList<>();
        final ArrayBlockingQueue<Delivery> queue=new ArrayBlockingQueue<>(4096);
        final AtomicLong dropped=new AtomicLong();
        final javax.swing.Timer timer=new javax.swing.Timer(16,e->drain());
        volatile String error="";
        volatile DatagramSocket socket;
        private String boundHost;
        private volatile List<String> portOwners=List.of();
        private long bindAttempt;

        Receiver(int port){this.port=port;}

        void bind(){
            String host=listeners.stream().anyMatch(l->l.endpoint().host().equals("0.0.0.0"))
                    ?"0.0.0.0":"127.0.0.1";
            if(host.equals(boundHost)&&socket!=null&&error.isEmpty())return;
            if(socket!=null)socket.close();
            socket=null;
            boundHost=null;
            error="";
            portOwners=List.of();
            long attempt=++bindAttempt;
            try(var candidate=new SocketCandidate()){
                candidate.socket.bind(new InetSocketAddress(InetAddress.getByName(host),port));
                var active=candidate.socket;
                socket=active;
                candidate.adopted=true;
                boundHost=host;
                var thread=new Thread(()->receive(active),"EasyKnack OSC "+port);
                thread.setDaemon(true);
                thread.start();
                timer.start();
            }catch(java.io.IOException failure){
                error=host+":"+port+" · "+failure.getMessage();
                if(failure instanceof BindException && System.getProperty("os.name","").startsWith("Windows")){
                    java.util.concurrent.CompletableFuture.supplyAsync(()->windowsPortOwners(port))
                            .thenAccept(owners->java.awt.EventQueue.invokeLater(()->{
                                if(bindAttempt==attempt&&socket==null)portOwners=owners;
                            }));
                }
            }
        }

        private static final class SocketCandidate implements AutoCloseable {
            final DatagramSocket socket=new DatagramSocket(null);
            boolean adopted;
            SocketCandidate() throws SocketException {}
            public void close(){if(!adopted)socket.close();}
        }

        void receive(DatagramSocket active){
            byte[] bytes=new byte[65507];
            while(active==socket){
                var packet=new DatagramPacket(bytes,bytes.length);
                try{
                    active.receive(packet);
                    var messages=decode(Arrays.copyOfRange(packet.getData(),packet.getOffset(),packet.getOffset()+packet.getLength()));
                    long now=System.nanoTime();
                    String sender=packet.getAddress().getHostAddress();
                    boolean local=packet.getAddress().isLoopbackAddress();
                    for(var message:messages){
                        if(active!=socket)return;
                        var byScope=new LinkedHashMap<Endpoint,List<Listener>>();
                        for(var listener:listeners)
                            if(local||listener.endpoint().host().equals("0.0.0.0"))
                                byScope.computeIfAbsent(listener.endpoint(),key->new ArrayList<>()).add(listener);
                        for(var entry:byScope.entrySet()){
                            var event=new Event(entry.getKey(),sender,message,now);
                            var ui=new ArrayList<Listener>();
                            for(var listener:entry.getValue()){
                                if(listener.direct())listener.consumer().accept(event);
                                else ui.add(listener);
                            }
                            if(!ui.isEmpty()&&!queue.offer(new Delivery(event,ui)))dropped.incrementAndGet();
                        }
                    }
                }catch(IllegalArgumentException failure){dropped.incrementAndGet();}
                catch(java.io.IOException failure){if(active==socket)error=failure.toString();break;}
            }
        }

        void drain(){
            for(int i=0;i<256;i++){
                var delivery=queue.poll();
                if(delivery==null)break;
                for(var listener:delivery.listeners())
                    if(listeners.contains(listener))listener.consumer().accept(delivery.event());
            }
        }

        public void close(){
            ++bindAttempt;
            var active=socket;
            socket=null;
            if(active!=null)active.close();
            timer.stop();
            queue.clear();
        }
    }

    private static List<String> windowsPortOwners(int port){
        try {
            var executable=java.nio.file.Path.of(System.getenv("SystemRoot"),"System32","netstat.exe");
            var process=new ProcessBuilder(executable.toString(),"-ano","-p","udp").redirectErrorStream(true).start();
            process.onExit().orTimeout(3,java.util.concurrent.TimeUnit.SECONDS)
                    .exceptionally(failure->{process.destroyForcibly();return null;});
            try(var output=process.inputReader()){
                var owners=new LinkedHashSet<String>();
                for(String line;(line=output.readLine())!=null;){
                    var columns=line.strip().split("\\s+");
                    if(columns.length<4||!columns[0].equalsIgnoreCase("UDP")||!columns[1].endsWith(":"+port))continue;
                    long pid=Long.parseLong(columns[columns.length-1]);
                    var name=ProcessHandle.of(pid).flatMap(handle->handle.info().command())
                            .map(path->java.nio.file.Path.of(path).getFileName().toString()).orElse("");
                    owners.add(name.isEmpty()?"PID "+pid:name+" (PID "+pid+")");
                }
                return List.copyOf(owners);
            }
        }catch(java.io.IOException|RuntimeException unavailable){
            return List.of();
        }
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
