package com.vin.easyknack.nodes;

@RegisterNode(id="example.cpp.block", title="C++ Block", category=NodeCategory.ROUTING, kind=NodeKind.AUDIO)
public final class CppBlockExample extends BasicNode {
    private static final PropertyId INPUT = new PropertyId("audio-in");
    private static final PropertyId OUTPUT = new PropertyId("audio-out");

    @Override public void define(NodeBuilder node, NodeState state) {
        node.addOutput(OUTPUT, "Audio Out");
        node.addInput(INPUT, "Audio In");
    }

    @Override public NativeProcessor processor() {
        return new NativeProcessor("cpp_block_example", "nodes/CppBlockExample.hpp",
                ParameterContract.builder().source(INPUT).build());
    }
}
