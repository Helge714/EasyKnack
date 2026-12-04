#include "nodes/ImpulseNoiseNode.hpp"
#include <array>
#include <cassert>
#include <vector>
using namespace easyknack;

static std::vector<float> render(bool velvet,float density,std::size_t count,bool split=false){
    ImpulseNoiseNode n;n.velvet=velvet;n.densityValue=density;n.seedValue=123;
    std::vector<float> result(count),silence(count);
    for(std::size_t offset=0;offset<count;){
        auto size=split?std::min<std::size_t>(17,count-offset):count;
        ProcessContext c{nullptr,0,result.data()+offset,size,48000,silence.data(),silence.size()};n.process(c);offset+=size;
    }
    return result;
}
int main(){
    for(bool velvet:{false,true}){
        auto a=render(velvet,1000,480000),b=render(velvet,1000,480000,true);assert(a==b);
        int count=0,positive=0;
        for(float x:a){assert(x==0||x==1||x==-1);count+=x!=0;positive+=x>0;}
        assert(std::abs(count-10000)<500);assert(std::abs(positive-count/2)<500);
        for(float x:render(velvet,0,1000))assert(x==0);
        for(float x:render(velvet,48000,1000))assert(std::abs(x)==1);
        for(float x:render(velvet,std::numeric_limits<float>::infinity(),1000))assert(x==0);
    }
    auto grid=render(true,480,100000);
    for(int cell=0;cell<1000;cell++){int count=0;for(int i=0;i<100;i++)count+=grid[cell*100+i]!=0;assert(count==1);}
    auto fractional=render(true,19200,1000);int count=0;for(float x:fractional)count+=x!=0;assert(count==400);

    ImpulseNoiseNode n;n.seedValue=42;n.densityValue=48000;
    std::array<float,256> audio{},trigger{},silence{};float* outputs[]{audio.data(),trigger.data()};
    ValueEventBuffer events;events.clear(256);ValueEventBuffer* eventOutputs[]{nullptr,&events};
    ProcessContext c{nullptr,0,audio.data(),256,48000,silence.data(),256};c.outputs=outputs;c.outputCount=2;c.valueEventOutputs=eventOutputs;n.process(c);
    assert(events.count==256);for(int i=0;i<256;i++){assert(trigger[i]==1);assert(events.events[i].sampleOffset==unsigned(i));}
    ImpulseNoiseNode copy;copy.densityValue=n.densityValue;copy.seedValue=n.seedValue;copy.inheritState(n);
    std::array<float,256> other{};auto d=c;d.output=other.data();d.outputs=nullptr;d.valueEventOutputs=nullptr;
    n.process(c);copy.process(d);assert(audio==other);
}
