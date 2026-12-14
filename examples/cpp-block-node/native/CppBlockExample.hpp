#pragma once
#include "../NodeProcessor.hpp"

namespace easyknack {
struct CppBlockExample : NodeProcessor {
    bool canShareChannels() const noexcept override { return true; }

    void configure(std::istream& in) override {
        sources = {readInput(in)};
    }

    void process(ProcessContext& context) noexcept override {
        const float* input = context.inputOrSilence(0);
        float* output = context.output;
        for (std::size_t sample = 0; sample < context.bufferSize; ++sample) {
            output[sample] = input[sample] * 0.5f;
        }
    }
};
EASYKNACK_NODE(CppBlockExample, "cpp_block_example")
}
