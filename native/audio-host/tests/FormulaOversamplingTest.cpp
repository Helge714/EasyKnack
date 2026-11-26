#include "nodes/FormulaNode.hpp"
#include <cassert>
#include <iostream>
using namespace easyknack;
struct TestFormula : FormulaNode {
    bool nonlinear=false,clock=false;
    void evaluate(const float* input,float* output,const FormulaContext& c)noexcept override {
        output[0]=clock?float(std::sin(6.283185307179586*1000*c.samplePosition/c.sampleRate)):
            nonlinear?input[0]*input[0]*input[0]:input[0];
    }
};
struct ResourceProbe:FormulaNode {
    unsigned calls=0;
    void evaluate(const float*,float* output,const FormulaContext& c)noexcept override{
        assert(c.sampleRate==48000*oversampling.factor&&c.blockSize==256*oversampling.factor);
        assert(c.size(0)==512&&c.info(0,3)==44100);
        assert(c.info(0,2)==257+c.sampleIndex/oversampling.factor);
        output[0]=0;++calls;
    }
};
struct TriggerProbe:FormulaNode {
    unsigned hits=0;
    void evaluate(const float* input,float* output,const FormulaContext&)noexcept override{output[0]=input[0];hits+=input[0]!=0;}
};
void eventsResourcesAndState(){
    ResourceProbe resource;resource.oversampling.configure(8);resource.bufferInputs=1;
    HistoryResource history;history.samples.resize(512);history.sampleRate=44100;history.savedFrames=256;history.end=512;
    const DspResource* resources[]{&history};float output[256]{},silence[256]{};
    ProcessContext c{nullptr,1,output,256,48000,silence,256};c.resourceInputs=resources;
    resource.process(c);assert(resource.calls==2048&&resource.position==256);
    TriggerProbe trigger;trigger.oversampling.configure(8);trigger.triggerInputs=trigger.triggerOutputs=1;
    ValueEventBuffer inputEvents,outputEvents;inputEvents.clear(256);outputEvents.clear(256);
    inputEvents.push(13,1,ValueEventKind::trigger);inputEvents.push(145,1,ValueEventKind::trigger);
    const ValueEventBuffer* inputs[]{&inputEvents};ValueEventBuffer* outputs[]{&outputEvents};c.valueEventInputs=inputs;c.valueEventOutputs=outputs;
    trigger.process(c);assert(trigger.hits==2&&outputEvents.count==2&&outputEvents.events[0].sampleOffset==13&&outputEvents.events[1].sampleOffset==145);
    TestFormula full,chunk,replacement;full.oversampling.configure(4);chunk.oversampling.configure(4);replacement.oversampling.configure(4);
    float input[256]{},expected[256]{},actual[256]{};for(unsigned i=0;i<256;i++)input[i]=float(i)/256;
    const float* numeric[]{input};c={numeric,1,expected,256,48000,silence,256};c.sourceRates="a";full.process(c);
    c.samplewise=true;c.bufferSize=1;
    for(unsigned i=0;i<256;i++){numeric[0]=input+i;c.output=actual+i;c.sampleOffset=i;chunk.process(c);}
    for(unsigned i=0;i<256;i++)assert(actual[i]==expected[i]);
    replacement.inheritState(full);numeric[0]=input;c.samplewise=false;c.sampleOffset=0;c.bufferSize=256;c.output=expected;full.process(c);
    c.output=actual;replacement.process(c);for(unsigned i=0;i<256;i++)assert(actual[i]==expected[i]);
}
double render(unsigned factor,bool cubic,bool clock=false){
    TestFormula node;node.oversampling.configure(factor);node.nonlinear=cubic;node.clock=clock;
    float input[256]{},output[256]{},silence[256]{};const float* inputs[]{input};
    ProcessContext c{inputs,1,output,256,48000,silence,256};c.sourceRates="a";
    double real=0,imag=0;
    for(unsigned block=0;block<100;block++){
        for(unsigned i=0;i<256;i++)input[i]=float(std::sin(6.283185307179586*10000*(block*256+i)/48000.));
        node.process(c);
        if(block>10)for(unsigned i=0;i<256;i++){
            unsigned t=block*256+i;
            if(!cubic){unsigned delay=factor==1?0:clock?32:64;double frequency=clock?1000:10000;
                assert(std::abs(output[i]-std::sin(6.283185307179586*frequency*(t-delay)/48000.))<.001);}
            real+=output[i]*std::cos(6.283185307179586*18000*t/48000.);
            imag+=output[i]*std::sin(6.283185307179586*18000*t/48000.);
        }
    }
    return std::hypot(real,imag)/(89*256);
}
int main(){
    double baseline=render(1,true);assert(baseline>.1);
    for(unsigned factor:{2,4,8}){render(factor,false);render(factor,false,true);double alias=render(factor,true);assert(alias<baseline*.01);}
    eventsResourcesAndState();
    std::cout<<"Formula oversampling: unity gain, 32/64-sample latency, context and >40 dB alias suppression passed\n";
}
