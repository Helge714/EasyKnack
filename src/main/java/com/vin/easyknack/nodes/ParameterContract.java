package com.vin.easyknack.nodes;

import java.util.*;
import java.util.function.*;
import com.vingame.glswing.node.model.GLNodeValue;

/** One declaration owns wire fields, input ordering and generated native parameter access. */
public final class ParameterContract {
    public enum Kind { SOURCE, SOURCE_LIST, VALUE, INTEGER, TOKEN, CURVE, MAPPED }
    public record Field(Kind kind, PropertyId id, String literal, Predicate<NodeState> enabled,
            Function<NodeState,String> mapping, Function<NodeState,List<PropertyId>> sourceIds) {
        public Field(Kind kind,PropertyId id,String literal,Predicate<NodeState> enabled,Function<NodeState,String> mapping){this(kind,id,literal,enabled,mapping,null);}
    }
    private final List<Field> fields;
    private final Map<PropertyId,List<PropertyId>> vectors;
    private ParameterContract(List<Field> fields,Map<PropertyId,List<PropertyId>> vectors) {
        this.vectors=Map.copyOf(vectors);
        this.fields=List.copyOf(fields);
        if(inputs().stream().distinct().count()!=inputs().size())throw new IllegalArgumentException(com.vin.easyknack.i18n.AppText.literal("Duplicate native input"));
        var names=fields.stream().filter(f->f.kind()!=Kind.TOKEN).map(NativeContractGenerator::fieldName).toList();
        if(names.stream().distinct().count()!=names.size())throw new IllegalArgumentException(com.vin.easyknack.i18n.AppText.literal("Native parameter names collide"));
    }
    public static Builder builder(){return new Builder();}
    public List<Field> fields(){return fields;}
    public List<PropertyId> vectorFields(PropertyId id){return vectors.getOrDefault(id,List.of());}
    public List<PropertyId> inputs(){return inputs(new NodeState(Map.of()));}
    public List<PropertyId> inputs(NodeState state){return fields.stream().flatMap(f->f.kind()==Kind.SOURCE?java.util.stream.Stream.of(f.id()):f.kind()==Kind.SOURCE_LIST?f.sourceIds().apply(state).stream():java.util.stream.Stream.empty()).toList();}
    public static int inputCount(NodeState state,String property,int fallback){double n=state.number(property,fallback);if(!Double.isFinite(n)||n<0||n!=Math.rint(n)||n>Integer.MAX_VALUE)throw new IllegalArgumentException("Invalid input count");return (int)n;}
    public String encode(BasicNode owner, NodeState state, ToIntFunction<PropertyId> input){
        var defaults=owner.defaults();
        var merged=new HashMap<>(defaults);merged.putAll(state.values());
        var resolved=new NodeState(merged,state.connectedInputs());
        // Validation is shared with document/editor validation, including bounds and choices.
        owner.layout(resolved);
        var out=new StringJoiner(" ");
        for(var f:fields){
            if(f.kind()==Kind.SOURCE){out.add(Integer.toString(f.enabled().test(resolved)?input.applyAsInt(f.id()):-1));continue;}
            if(f.kind()==Kind.SOURCE_LIST){var ids=f.sourceIds().apply(resolved);out.add(Integer.toString(ids.size()));for(var id:ids)out.add(Integer.toString(input.applyAsInt(id)));continue;}
            if(f.kind()==Kind.TOKEN){out.add(f.literal());continue;}
            if(f.kind()==Kind.MAPPED){out.add(token(f.mapping().apply(resolved)));continue;}
            var value=merged.get(f.id().value());
            if(value==null)throw new IllegalArgumentException(com.vin.easyknack.i18n.AppText.literal("Missing native parameter: ")+f.id());
            var raw=value.toJavaValue();
            if(f.kind()==Kind.CURVE){out.add(CurveData.nativePayload((String)raw));continue;}
            if(raw instanceof Boolean flag){out.add(flag?"1":"0");continue;}
            if(raw instanceof Number n){
                double number=n.doubleValue();
                if(!Double.isFinite(number))throw new IllegalArgumentException(com.vin.easyknack.i18n.AppText.literal("Non-finite parameter: ")+f.id());
                if(f.kind()==Kind.INTEGER){
                    if(number!=Math.rint(number)||number<Integer.MIN_VALUE||number>Integer.MAX_VALUE)throw new IllegalArgumentException(com.vin.easyknack.i18n.AppText.literal("Integer required: ")+f.id());
                    out.add(Integer.toString((int)number));
                }else out.add(Double.toString(number));
            }else out.add(token((String)raw));
        }
        return out.toString();
    }
    /** Locations of scalar values in this schema's encoded payload (not guessed from token contents). */
    public Map<PropertyId,Integer> scalarTokenOffsets(BasicNode owner,NodeState state){
        var merged=new HashMap<>(owner.defaults());merged.putAll(state.values());
        var resolved=new NodeState(merged,state.connectedInputs());var result=new LinkedHashMap<PropertyId,Integer>();int offset=0;
        for(var field:fields){
            if(field.kind()==Kind.VALUE||field.kind()==Kind.INTEGER||field.kind()==Kind.MAPPED)result.put(field.id(),offset);
            offset+=switch(field.kind()){
                case SOURCE_LIST->1+field.sourceIds().apply(resolved).size();
                case CURVE->CurveData.nativePayload((String)merged.get(field.id().value()).toJavaValue()).split(" ").length;
                default->1;
            };
        }
        return Map.copyOf(result);
    }
    private static String token(String value){
        if(value==null||!value.matches("[A-Za-z0-9_.:+/-]+"))throw new IllegalArgumentException(com.vin.easyknack.i18n.AppText.literal("Invalid native token"));
        return value;
    }
    public static final class Builder {
        private final List<Field> fields=new ArrayList<>();
        private final Map<PropertyId,List<PropertyId>> vectors=new HashMap<>();
        public Builder vector(PropertyId id){return vector(id,List.of(new PropertyId(id.value()+"-x"),new PropertyId(id.value()+"-y"),new PropertyId(id.value()+"-z")),0,0,0);}
        public Builder vector(PropertyId id,List<PropertyId> components,double x,double y,double z){
            if(components.size()!=3||components.stream().distinct().count()!=3||vectors.containsKey(id))throw new IllegalArgumentException("Invalid vector parameter fields");
            vectors.put(id,List.copyOf(components));double[] defaults={x,y,z};
            for(int i=0;i<3;i++){int axis=i;mapped(components.get(i),s->Double.toString(VectorEditor.component(s,id,axis,defaults[axis])));}
            return this;
        }
        public Builder source(PropertyId id){return source(id,s->true);}
        public Builder source(PropertyId id,Predicate<NodeState> enabled){fields.add(new Field(Kind.SOURCE,id,null,enabled,null));return this;}
        public Builder sources(PropertyId id,Function<NodeState,List<PropertyId>> ids){fields.add(new Field(Kind.SOURCE_LIST,id,null,null,null,ids));return this;}
        public Builder value(PropertyId id){fields.add(new Field(Kind.VALUE,id,null,null,null));return this;}
        public Builder integer(PropertyId id){fields.add(new Field(Kind.INTEGER,id,null,null,null));return this;}
        public Builder curve(PropertyId id){fields.add(new Field(Kind.CURVE,id,null,null,null));return this;}
        public Builder token(String value){fields.add(new Field(Kind.TOKEN,null,ParameterContract.token(value),null,null));return this;}
        public Builder mapped(PropertyId id,Function<NodeState,String> mapping){fields.add(new Field(Kind.MAPPED,id,null,null,mapping));return this;}
        public ParameterContract build(){return new ParameterContract(fields,vectors);}
    }
}
