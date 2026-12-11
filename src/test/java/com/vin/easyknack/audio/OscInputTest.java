package com.vin.easyknack.audio;

import java.io.*;
import java.net.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OscInputTest {
    static void string(DataOutputStream out,String value)throws IOException {out.write(value.getBytes(StandardCharsets.UTF_8));out.writeByte(0);while(out.size()%4!=0)out.writeByte(0);}
    static byte[] message(String address,float value)throws IOException {var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);string(out,address);string(out,",f");out.writeFloat(value);return bytes.toByteArray();}
    static byte[] bundle(long time,byte[]... messages)throws IOException {var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);string(out,"#bundle");out.writeLong(time);for(var m:messages){out.writeInt(m.length);out.write(m);}return bytes.toByteArray();}
    @Test void decodesTypedArgumentsAndNestedImmediateBundles()throws Exception {
        var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);string(out,"/pad/xy");string(out,",ifdhTFs");out.writeInt(-12);out.writeFloat(.25f);out.writeDouble(.123456789012);out.writeLong(9000000000L);string(out,"hello");
        var values=OscInput.decode(bytes.toByteArray()).get(0);assertEquals("/pad/xy",values.address());assertEquals(List.of(-12,.25f,.123456789012,9000000000L,true,false,"hello"),values.arguments());
        var decoded=OscInput.decode(bundle(1,message("/one",1),bundle(1,message("/two",2))));assertEquals(List.of("/one","/two"),decoded.stream().map(OscInput.Message::address).toList());
    }
    @Test void rejectsMalformedPacketsAndUnsupportedSchedulingAtomically()throws Exception {
        byte[] valid=message("/test",1);
        for(int size=0;size<valid.length;size++){byte[] truncated=Arrays.copyOf(valid,size);assertThrows(IllegalArgumentException.class,()->OscInput.decode(truncated));}
        assertThrows(IllegalArgumentException.class,()->OscInput.decode(bundle(42,valid)));
        assertThrows(IllegalArgumentException.class,()->OscInput.decode(bundle(1,valid,new byte[4])));
        byte[] trailing=Arrays.copyOf(valid,valid.length+4);assertThrows(IllegalArgumentException.class,()->OscInput.decode(trailing));
        assertThrows(IllegalArgumentException.class,()->OscInput.decode(message("/foo/*",1)));
        byte[] malformed=valid.clone();malformed[7]=7;assertThrows(IllegalArgumentException.class,()->OscInput.decode(malformed));
        byte[] deep=valid;for(int i=0;i<10;i++)deep=bundle(1,deep);byte[] nested=deep;assertThrows(IllegalArgumentException.class,()->OscInput.decode(nested));
    }
    @Test void sharedUdpListenersDeliverOnEdtAndReleasePort()throws Exception {
        int port;try(var socket=new DatagramSocket(0,InetAddress.getLoopbackAddress())){port=socket.getLocalPort();}
        var endpoint=new OscInput.Endpoint("127.0.0.1",port);var arrived=new CountDownLatch(2);var edt=new CopyOnWriteArrayList<Boolean>();var leases=new OscInput.Subscription[2];
        SwingUtilities.invokeAndWait(()->{for(int i=0;i<2;i++)leases[i]=OscInput.subscribe(endpoint,e->{edt.add(SwingUtilities.isEventDispatchThread());arrived.countDown();});assertEquals("",leases[0].error());});
        try(var sender=new DatagramSocket()) {byte[] bytes=message("/test",.75f);sender.send(new DatagramPacket(bytes,bytes.length,InetAddress.getLoopbackAddress(),port));assertTrue(arrived.await(3,TimeUnit.SECONDS));assertEquals(List.of(true,true),edt);}
        finally{SwingUtilities.invokeAndWait(()->{for(var lease:leases)lease.close();});}
        try(var rebound=new DatagramSocket(port,InetAddress.getLoopbackAddress())){assertEquals(port,rebound.getLocalPort());}
    }
    @Test void occupiedPortReportsAnError()throws Exception {
        var occupied=new DatagramSocket(0,InetAddress.getLoopbackAddress());var endpoint=new OscInput.Endpoint("127.0.0.1",occupied.getLocalPort());var sub=new OscInput.Subscription[1];
        try {
            SwingUtilities.invokeAndWait(()->{sub[0]=OscInput.subscribe(endpoint,e->{});assertFalse(sub[0].error().isEmpty());});occupied.close();
            SwingUtilities.invokeAndWait(()->{sub[0].retry();assertEquals("",sub[0].error());});
        } finally {occupied.close();SwingUtilities.invokeAndWait(()->{if(sub[0]!=null)sub[0].close();});}
    }
}
