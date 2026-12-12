package com.vin.easyknack.ui;

import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.document.*;
import com.vingame.glswing.node.model.*;
import com.vingame.glswing.ui.GLDriverTarget;
import java.util.*;
import java.util.function.BiPredicate;

/** Transient execution metadata. It never adds graph nodes or changes connected signals. */
public final class ControlMetadata {
    private static final ThreadLocal<ControlInterpolationSettings> POLICY = new ThreadLocal<>();
    public static final String DISCRETE = "easyknack.runtime.discreteControl";
    private static final String DRIVER_ORIGIN = "driverOrigin";
    record Destination(String node, int port, java.util.function.DoubleUnaryOperator convert) {}
    static final ThreadLocal<Map<String,List<Destination>>> DRIVER_DESTINATIONS = new ThreadLocal<>();
    static String driverOrigin(String asset,GLNodeId node,String property){return MidiDriverBinding.key(asset+"|"+node+"|"+property);}
    static final String DRIVER_UNIT_SOURCE = "driverUnitSource";
    static final String DRIVER_UNIT_TARGET = "driverUnitTarget";
    private static final String ECHO = "externalEcho";

    private ControlMetadata() { }

    public static final class Scope implements AutoCloseable {
        private final ControlInterpolationSettings previous;
        private Scope(ControlInterpolationSettings policy) {
            previous = POLICY.get();
            POLICY.set(Objects.requireNonNull(policy));
        }
        @Override public void close() {
            if (previous == null) POLICY.remove();
            else POLICY.set(previous);
        }
    }

    public static Scope use(ControlInterpolationSettings policy) { return new Scope(policy); }

    /** Annotate assignment echoes in a temporary asset, leaving document properties untouched. */
    public static GLNodeGraphAsset prepare(GLNodeGraphAsset asset, BiPredicate<GLNodeId, String> external) {
        var nodes = asset.graph().nodes().stream().map(node -> {
            var values = new HashMap<>(node.properties());
            node.properties().forEach((key, value) -> {
                if (key.startsWith(GLDriverTarget.PROPERTY_PREFIX)
                        && value instanceof GLNodeValue.MapValue map && (map.values().containsKey("device")||OscDriverBinding.isOsc(value))) {
                    var binding = new HashMap<>(map.values());
                    binding.put(DRIVER_ORIGIN,GLNodeValue.of(driverOrigin(asset.id(),node.id(),MidiDriverBinding.property(key))));
                    binding.put(ECHO, GLNodeValue.of(external.test(node.id(), MidiDriverBinding.property(key))));
                    values.put(key, GLNodeValue.of(binding));
                }
            });
            return new GLGraphNode(node.id(), node.typeId(), node.typeVersion(), values);
        }).toList();
        var graph = new GLNodeGraphSnapshot(asset.graph().graphId(), asset.graph().revision(), nodes,
                asset.graph().connections());
        return new GLNodeGraphAsset(asset.id(), asset.version(), asset.kind(), graph, asset.viewState(),
                asset.metadata(), asset.compositeDescriptor());
    }

    public static String encode(GLGraphNode node, BasicNode definition, NodeBuilder layout, Set<String> connected) {
        var policy = POLICY.get();
        if (policy == null) return ""; // Diagnostic encoders and frozen source-export internals have no controls.
        var state = new NodeState(node.properties());
        var bindings = definition.manualControlPorts();
        var entries = new ArrayList<Entry>();
        for (var row : layout.rows()) {
            if (connected.contains(row.id())) continue;
            if (row.editor() instanceof VectorEditor vector) {
                int port = definition.processor().inputs(state).indexOf(row.key());
                if (port < 0 && !(definition instanceof VectorNode)) continue;
                port = Math.max(0, port);
                double[] defaults = {vector.x(), vector.y(), vector.z()};
                for (int axis = 0; axis < 3; axis++) {
                    entries.add(new Entry(32 + port * 3 + axis, policy.enabled(), policy,
                            VectorEditor.component(state, row.key(), axis, defaults[axis]), null, false, "-"));
                }
                continue;
            }
            var slider = row.editor() instanceof UnitSlider unit ? unit.spec()
                    : row.editor() instanceof Editor.Slider spec ? spec : null;
            Integer port = bindings.get(row.key());
            // A waveform selector maps stable choices to the host oscillator's table indexes.
            if(definition instanceof OscillatorNode&&row.key().equals(OscillatorNode.WAVEFORM)){
                var destinations=DRIVER_DESTINATIONS.get();
                var assignment=node.properties().get(MidiDriverBinding.key(row.id()));
                if(destinations!=null&&assignment instanceof GLNodeValue.MapValue map&&DriverBinding.read(assignment).enabled()){
                    String origin=new NodeState(map.values()).text(DRIVER_ORIGIN,"");
                    var choices=DriverChoices.of(row.editor());
                    String selected=state.text(row.id(),"sine");
                    for(int i=0;i<choices.size();i++)if(choices.get(i).id().equals(selected)&&!origin.isEmpty()){
                        entries.add(new Entry(1,false,policy,i,null,false,"-"));
                        destinations.computeIfAbsent(origin,key->new ArrayList<>()).add(new Destination(node.id().toString(),1,value->value));
                        break;
                    }
                }
                continue;
            }
            boolean checkbox=row.editor() instanceof Editor.CheckBox;
            boolean numericSwitch=checkbox||row.editor() instanceof Editor.Toggle;
            if ((slider == null && !numericSwitch) || port == null) continue;
            var field = definition.processor().contract().fields().stream()
                    .filter(f -> row.key().equals(f.id()) && (f.kind() == ParameterContract.Kind.VALUE
                            || f.kind() == ParameterContract.Kind.INTEGER || f.kind() == ParameterContract.Kind.MAPPED))
                    .findFirst().orElse(null);
            if (field == null) continue;
            double target;
            try {
                target = field.kind() == ParameterContract.Kind.MAPPED ? Double.parseDouble(field.mapping().apply(state))
                        : checkbox?(state.flag(row.id(),false)?1:0):state.number(row.key(),slider==null?0:slider.value());
            } catch (NumberFormatException unsupportedMapping) {
                continue; // Tokens/resources are not scalar manual controls.
            }
            DriverBinding driver = null;
            var assignment = node.properties().get(MidiDriverBinding.key(row.id()));
            if (assignment instanceof GLNodeValue.MapValue map && (map.values().containsKey("device")||OscDriverBinding.isOsc(assignment)))
                driver = DriverBinding.read(assignment);
            if(driver!=null&&!driver.enabled())driver=null;
            var selected = driver != null && driver.interpolation() != null ? driver.interpolation() : policy;
            boolean enabled = slider!=null && slider.continuousChanges() && selected.enabled() && !state.flag(DISCRETE, false);
            boolean routed=false;
            var destinations=DRIVER_DESTINATIONS.get();
            if(driver!=null&&destinations!=null&&assignment instanceof GLNodeValue.MapValue map){
                String origin=new NodeState(map.values()).text(DRIVER_ORIGIN,"");
                if(!origin.isEmpty()){
                    var metadata=new NodeState(map.values());
                    String sourceUnit=metadata.text(DRIVER_UNIT_SOURCE,"");
                    var from=sourceUnit.isEmpty()?null:UnitFormat.fromId(sourceUnit);
                    var to=from==null?null:UnitFormat.fromId(metadata.text(DRIVER_UNIT_TARGET,""));
                    destinations.computeIfAbsent(origin,key->new ArrayList<>()).add(new Destination(node.id().toString(),port,value->{
                        if(from!=null&&to!=null)value=from.convert(value,to);
                        if(field.kind()!=ParameterContract.Kind.MAPPED)return value;
                        var values=new HashMap<>(state.values());
                        values.put(row.id(),checkbox?GLNodeValue.of(value!=0):GLNodeValue.of(value));
                        return Double.parseDouble(field.mapping().apply(new NodeState(values)));
                    }));
                    routed=true;
                }
            }
            boolean direct = !routed && enabled && driver instanceof MidiDriverBinding midi && midi.cc();
            boolean echo = assignment instanceof GLNodeValue.MapValue map && new NodeState(map.values()).flag(ECHO, false);
            String table = direct ? lookup(assignment, (MidiDriverBinding) driver, field, row, state) : "-";
            entries.add(new Entry(port, enabled, selected, target, direct ? (MidiDriverBinding) driver : null, echo, table));
        }
        return entries.isEmpty() ? "" : " ~ " + entries.size() + " "
                + String.join(" ", entries.stream().map(Entry::encode).toList()) + " ~";
    }

    /** Mapping precedes parameter/unit conversion. A small CC table preserves nonlinear conversions exactly. */
    private static String lookup(GLNodeValue assignment, MidiDriverBinding driver, ParameterContract.Field field,
            NodeBuilder.Row row, NodeState state) {
        var values = ((GLNodeValue.MapValue) assignment).values().get("nativeValues");
        if (values instanceof GLNodeValue.ListValue list) {
            if (list.values().size() != 128) throw new IllegalArgumentException("Invalid MIDI conversion table");
            return "LUT " + String.join(" ", list.values().stream()
                    .map(v -> Double.toString(((Number) v.toJavaValue()).doubleValue())).toList());
        }
        if (field.kind() != ParameterContract.Kind.MAPPED && driver.controls().fromMin()==0 && driver.controls().fromMax()==127 && !driver.controls().direct()) return "-";
        var samples = new ArrayList<String>();
        for (int i = 0; i < 128; i++) {
            var mapped = new HashMap<>(state.values());
            double value=driver.mapRaw(i);
            var slider=row.editor() instanceof UnitSlider unit?unit.spec():(Editor.Slider)row.editor();
            if(slider.min()!=null)value=Math.max(slider.min(),value);if(slider.max()!=null)value=Math.min(slider.max(),value);
            if(slider.integral())value=Math.rint(value);
            mapped.put(row.id(), GLNodeValue.of(value));
            samples.add(field.kind()==ParameterContract.Kind.MAPPED?Double.toString(Double.parseDouble(field.mapping().apply(new NodeState(mapped)))):Double.toString(value));
        }
        return "LUT " + String.join(" ", samples);
    }

    private record Entry(int port, boolean enabled, ControlInterpolationSettings policy, double target,
            MidiDriverBinding driver, boolean echo, String lookup) {
        String encode() {
            var out = new StringJoiner(" ");
            out.add(Integer.toString(port)).add(enabled ? "1" : "0")
                    .add(Double.toString(policy.minimumMs())).add(Double.toString(policy.maximumMs()))
                    .add(Double.toString(target)).add(driver == null ? "0" : driver.device())
                    .add(Integer.toString(driver == null ? 0 : driver.channel()))
                    .add(Integer.toString(driver == null ? 0 : driver.number()))
                    .add(Double.toString(driver == null ? 0 : driver.mapping().minimum()))
                    .add(Double.toString(driver == null ? 1 : driver.mapping().maximum()))
                    .add(driver != null && driver.mapping().reversed() ? "1" : "0")
                    .add(driver != null && driver.mapping().logarithmic() ? "1" : "0")
                    .add(driver != null && driver.mapping().pickup() ? "1" : "0")
                    .add(echo ? "1" : "0").add("B").add(policy.buffered()?"1":"0")
                    .add(Double.toString(policy.bufferMs())).add(policy.smoothing()?"1":"0")
                    .add(Double.toString(policy.smoothingMs())).add(lookup);
            return out.toString();
        }
    }
}
