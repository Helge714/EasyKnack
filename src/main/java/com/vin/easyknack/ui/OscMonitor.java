package com.vin.easyknack.ui;

import com.vin.easyknack.audio.OscInput;
import java.util.*;

/** Bounded latest-value inventory. Entries retain identity while values update. EDT-owned. */
final class OscMonitor {
    record Key(OscInput.Endpoint endpoint,String sender,String address,int argument) { }
    static final class Row {
        final Key key;
        Object value;
        double minimum=Double.POSITIVE_INFINITY,maximum=Double.NEGATIVE_INFINITY;
        long received,count;
        Row(Key key){this.key=key;}
        boolean numeric(){return OscDriverBinding.number(value)!=null;}
        String displayValue(){String s=String.valueOf(value);return s.length()>120?s.substring(0,120)+"…":s;}
        String type(){return value instanceof Integer?"int32":value instanceof Float?"float32":value instanceof Double?"float64":value instanceof Long?"int64":value instanceof Boolean?"bool":"text/blob";}
        String text(){return key.sender()+"  "+key.address()+"  ["+(key.argument()+1)+" · "+type()+"]  = "+displayValue();}
    }
    private final Map<Key,Row> rows=new LinkedHashMap<>();
    void accept(OscInput.Event event){
        for(int i=0;i<event.message().arguments().size();i++){
            var key=new Key(event.endpoint(),event.sender(),event.message().address(),i);
            var row=rows.get(key);
            if(row==null){if(rows.size()==512)rows.remove(rows.keySet().iterator().next());row=new Row(key);rows.put(key,row);}
            row.value=event.message().arguments().get(i);row.received=event.receivedNanos();row.count++;
            var n=OscDriverBinding.number(row.value);if(n!=null){row.minimum=Math.min(row.minimum,n);row.maximum=Math.max(row.maximum,n);}
        }
    }
    List<Row> rows(String filter){String query=filter.toLowerCase(Locale.ROOT);return rows.values().stream().filter(r->(r.key.sender()+" "+r.key.address()).toLowerCase(Locale.ROOT).contains(query)).toList();}
    void clear(){rows.clear();}
}
