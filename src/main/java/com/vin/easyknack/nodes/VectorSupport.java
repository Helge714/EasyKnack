package com.vin.easyknack.nodes;

final class VectorSupport {
    static final PropertyId RATE=new PropertyId("rate");
    static void input(NodeBuilder n,PropertyId id,String label,double x,double y,double z){n.addInput(id,label,new VectorEditor(x,y,z)).dataType(PortDataType.VECTOR).signal(SignalCategory.VECTOR).rates(PortRates.AUDIO_CONTROL);}
    static void output(NodeBuilder n,PropertyId id){n.addOutput(id,"Vector").dataType(PortDataType.VECTOR).signal(SignalCategory.VECTOR).rates(PortRates.AUDIO_CONTROL);}
    static ParameterContract.Builder vector(ParameterContract.Builder b,PropertyId id,double x,double y,double z){
        return vector(b,id,x,y,z,s->true);
    }
    static ParameterContract.Builder vector(ParameterContract.Builder b,PropertyId id,double x,double y,double z,java.util.function.Predicate<NodeState> enabled){
        b.source(id,enabled).vector(id,java.util.List.of(new PropertyId(id.value()+"-x"),new PropertyId(id.value()+"-y"),new PropertyId(id.value()+"-z")),x,y,z);
        return b;
    }
}
