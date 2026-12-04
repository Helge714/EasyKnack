package com.vin.easyknack.analysis;

import com.vin.easyknack.audio.AudioAnalysis;
import com.vingame.glswing.node.model.GLNodeValue;
import java.util.*;
import java.io.*;

/** Immutable document data. Packet counters and clock words survive the float transport exactly. */
public class MeasurementTable {
    public static final int MAX_ROWS=4096,HEADER=12,MAGIC=-9137;
    protected MeasurementTable(){}
    public static GLNodeValue empty(){return data("0","",0,List.of());}
    public static String generation(GLNodeValue value){return text(value,"generation","0");}
    public static GLNodeValue clear(){return data(Long.toUnsignedString(Long.parseUnsignedLong(UUID.randomUUID().toString().replace("-","").substring(0,16),16),16),"",0,List.of());}
    private static GLNodeValue data(String generation,String session,long received,List<GLNodeValue> rows){
        return GLNodeValue.of(Map.of("generation",generation,"session",session,"received",received,"rows",new GLNodeValue.ListValue(rows)));
    }
    private static GLNodeValue field(GLNodeValue value,String key){return value instanceof GLNodeValue.MapValue m?m.values().get(key):null;}
    private static String text(GLNodeValue value,String key,String fallback){return field(value,key) instanceof GLNodeValue.TextValue t?t.value():fallback;}
    public static List<GLNodeValue> rows(GLNodeValue value){return field(value,"rows") instanceof GLNodeValue.ListValue list?list.values():List.of();}
    private static Map<String,GLNodeValue> labels(GLNodeValue table){return field(table,"labels") instanceof GLNodeValue.MapValue map?map.values():Map.of();}
    public static String label(GLNodeValue table,int row){var value=labels(table).get(Integer.toString(row));return value instanceof GLNodeValue.TextValue text?text.value():"";}
    /** Rows are append-only; labels use their stable zero-based row index without shifting numeric slots. */
    public static GLNodeValue withLabel(GLNodeValue table,int row,String label){
        Objects.requireNonNull(label);Objects.checkIndex(row,rows(table).size());
        if(label.equals(label(table,row)))return table;
        var values=new HashMap<>(((GLNodeValue.MapValue)table).values());var names=new HashMap<>(labels(table));
        if(label.isEmpty())names.remove(Integer.toString(row));else names.put(Integer.toString(row),GLNodeValue.of(label));
        if(names.isEmpty())values.remove("labels");else values.put("labels",GLNodeValue.of(names));
        return GLNodeValue.of(values);
    }
    /** Undo may restore an older row count. Keep automatic captures while restoring manual labels. */
    public static GLNodeValue retainCaptured(GLNodeValue captured,GLNodeValue current){
        if(!generation(captured).equals(generation(current))||rows(captured).size()<=rows(current).size())return current;
        var values=new HashMap<>(((GLNodeValue.MapValue)captured).values());var names=new HashMap<>(labels(captured));
        for(int i=0;i<rows(current).size();i++){String label=label(current,i);if(label.isEmpty())names.remove(Integer.toString(i));else names.put(Integer.toString(i),GLNodeValue.of(label));}
        if(names.isEmpty())values.remove("labels");else values.put("labels",GLNodeValue.of(names));
        return GLNodeValue.of(values);
    }
    static String words(float[] values,int offset){
        long bits=0;for(int i=0;i<4;i++){float v=values[offset+i];if(v<0||v>65535||v!=Math.rint(v))throw new IllegalArgumentException("Invalid recorder clock word");bits|=(long)v<<(16*i);}return Long.toUnsignedString(bits,16);
    }
    public static GLNodeValue merge(GLNodeValue previous,AudioAnalysis.Frame frame){
        if(previous==null)previous=empty();if(frame==null)return previous;
        var v=frame.values();if(v.length<HEADER||v[0]!=MAGIC||(v[1]!=1&&v[1]!=2))return previous;
        int count=(int)v[2],stored=(int)v[3];
        boolean cells=v[1]==2;int rowHeader=cells?4:5;long rowSize=rowHeader+(cells?2L:1L)*count;
        if(count<1||count!=v[2]||stored<0||stored>MAX_ROWS||stored!=v[3]||v.length!=HEADER+stored*rowSize||!Double.isFinite(frame.confidence())||frame.confidence()<=0)return previous;
        if(!words(v,4).equals(generation(previous)))return previous;
        String session=words(v,8);
        long received=text(previous,"session","").equals(session)&&field(previous,"received") instanceof GLNodeValue.IntegerValue n?n.value():0;
        if(stored<=received||rows(previous).size()>=MAX_ROWS)return previous;
        var result=new ArrayList<>(rows(previous));
        for(int i=(int)received;i<stored&&result.size()<MAX_ROWS;i++){
            int p=(int)(HEADER+i*rowSize);long samples=Long.parseUnsignedLong(words(v,p),16);
            // The host's session clock is bounded far below signed overflow.
            var row=new ArrayList<GLNodeValue>();row.add(GLNodeValue.of(session));row.add(GLNodeValue.of(samples/frame.confidence()));
            int valid=cells?0:(int)v[p+4];
            for(int j=0;j<count;j++){
                int at=p+rowHeader+(cells?2*j:j);boolean present=cells?v[at++]==1:j<8&&(valid&(1<<j))!=0;
                row.add(present&&Float.isFinite(v[at])?GLNodeValue.of(v[at]):GLNodeValue.NullValue.INSTANCE);
            }
            result.add(new GLNodeValue.ListValue(row));
        }
        var values=new HashMap<>(((GLNodeValue.MapValue)data(generation(previous),session,stored,result)).values());
        if(!labels(previous).isEmpty())values.put("labels",field(previous,"labels"));
        return GLNodeValue.of(values);
    }
    public static int columns(GLNodeValue table,int configured){return Math.max(configured,rows(table).stream().mapToInt(r->((GLNodeValue.ListValue)r).values().size()-2).max().orElse(0));}
    public static void csv(GLNodeValue table,String[] names,Writer out,boolean excel)throws IOException{
        csv(table,names,java.util.stream.IntStream.range(0,names.length).toArray(),out,excel);
    }
    public static void csv(GLNodeValue table,String[] names,int[] order,Writer out,boolean excel)throws IOException{
        if(names.length!=order.length)throw new IllegalArgumentException("Column order length mismatch");
        String separator=excel?";":",";if(excel)out.write('\uFEFF');
        out.write("measurement"+separator+"test"+separator+"session"+separator+"time_s");
        for(String name:names)out.write(separator+quote(name));out.write("\r\n");int number=0;
        for(var value:rows(table)){
            var row=((GLNodeValue.ListValue)value).values();out.write(++number+separator+quote(label(table,number-1))+separator+quote((String)row.get(0).toJavaValue()));
            out.write(separator+number(row.get(1),excel));
            for(int slot:order){int i=slot+2;out.write(separator+(i<row.size()?number(row.get(i),excel):""));}out.write("\r\n");
        }
    }
    private static String number(GLNodeValue value,boolean excel){if(value==GLNodeValue.NullValue.INSTANCE)return "";String s=value.toJavaValue().toString();return excel?s.replace('.',','):s;}
    private static String quote(String text){return '"'+text.replace("\"","\"\"")+'"';}
}
