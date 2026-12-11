package com.vin.easyknack.ui;

import com.vin.easyknack.audio.OscInput;
import java.util.*;
import java.util.function.LongSupplier;

/** Session discovery, not configuration: latest values, five-minute TTL and 256 command LRU. */
final class OscMonitor {
    static final int CAPACITY=256;
    static final long TTL=300_000_000_000L;
    private static final OscMonitor SHARED=new OscMonitor();
    static OscMonitor shared(){return SHARED;}
    record Command(OscInput.Endpoint endpoint,String sender,String address) { }
    record Key(OscInput.Endpoint endpoint,String sender,String address,int argument) { }
    static final class Row {
        final Key key;OscInput.Event lastEvent;Object value;double minimum=Double.POSITIVE_INFINITY,maximum=Double.NEGATIVE_INFINITY;long received,count;
        Row(Key key){this.key=key;}
        boolean numeric(){return OscDriverBinding.number(value)!=null;}
        String displayValue(){String s=String.valueOf(value);return s.length()>120?s.substring(0,120)+"…":s;}
        String type(){return value instanceof Integer?"int32":value instanceof Float?"float32":value instanceof Double?"float64":value instanceof Long?"int64":value instanceof Boolean?"bool":"text/blob";}
        String text(){return key.sender()+"  "+key.address()+"  ["+(key.argument()+1)+" · "+type()+"] = "+displayValue();}
    }
    private final Map<Command,List<Row>> commands=new LinkedHashMap<>(16,.75f,true);
    private final LongSupplier clock;
    OscMonitor(){this(System::nanoTime);}
    OscMonitor(LongSupplier clock){this.clock=clock;}
    void accept(OscInput.Event event){
        expire();var key=new Command(event.endpoint(),event.sender(),event.message().address());
        var rows=commands.computeIfAbsent(key,k->new ArrayList<>());
        int size=Math.max(1,event.message().arguments().size());
        while(rows.size()>size)rows.remove(rows.size()-1);
        for(int i=0;i<size;i++){
            if(rows.size()<=i)rows.add(new Row(new Key(key.endpoint(),key.sender(),key.address(),i)));
            var row=rows.get(i);if(row.lastEvent==event)continue;row.lastEvent=event;
            row.value=event.message().arguments().isEmpty()?"(no arguments)":event.message().arguments().get(i);row.received=event.receivedNanos();row.count++;
            var n=OscDriverBinding.number(row.value);if(n!=null){row.minimum=Math.min(row.minimum,n);row.maximum=Math.max(row.maximum,n);}
        }
        while(commands.size()>CAPACITY)commands.remove(commands.keySet().iterator().next());
    }
    private void expire(){long now=clock.getAsLong();commands.values().removeIf(rows->!rows.isEmpty()&&now-rows.get(0).received>TTL);}
    List<Row> rows(String filter){expire();String query=filter.toLowerCase(Locale.ROOT);return commands.values().stream().flatMap(List::stream).filter(r->(r.key.sender()+" "+r.key.address()).toLowerCase(Locale.ROOT).contains(query)).toList();}
    void clear(){commands.clear();}
    void clear(OscInput.Endpoint endpoint){commands.keySet().removeIf(k->k.endpoint().equals(endpoint));}
}
