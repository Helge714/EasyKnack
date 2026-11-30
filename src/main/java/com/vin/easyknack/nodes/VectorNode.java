package com.vin.easyknack.nodes;
@RegisterNode(id="easyknack.vector.value",title="Vector Input",category=NodeCategory.INPUT,kind=NodeKind.VECTOR)
public final class VectorNode extends GenericVectorNode {
    public static final PropertyId VALUE=new PropertyId("position"),OUT=new PropertyId("vector");
    public void define(NodeBuilder n,NodeState s){VectorSupport.output(n,OUT);n.addEditor(VALUE,"Position",new VectorEditor(0,0,0,VectorQuantity.formats(s)));VectorQuantity.addEditor(n);ProcessingRate.addEditor(n,VectorSupport.RATE);}
    public NativeProcessor processor(){return new NativeProcessor("vector","nodes/VectorNode.hpp",ParameterContract.builder()
        .vector(VALUE,java.util.List.of(new PropertyId("x"),new PropertyId("y"),new PropertyId("z")),0,0,0).build());}
}
