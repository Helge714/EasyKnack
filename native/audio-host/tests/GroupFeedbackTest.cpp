#include "BakedGraph.hpp"
#include "nodes/DelayNode.hpp"
#include "nodes/OutputNode.hpp"
#include <cassert>
#include <iostream>
#include <iomanip>
using namespace easyknack;
std::unique_ptr<NodeProcessor> make(const std::string&);
struct AddOne:NodeProcessor {
    bool canShareChannels()const noexcept override{return true;}
    bool supportsSampleFeedback()const noexcept override{return true;}
    void configure(std::istream& in)override{int source;in>>source;sources={source};}
    void process(ProcessContext& c)noexcept override{auto value=c.numericInput(0);for(unsigned i=0;i<c.bufferSize;i++)c.output[i]=value[i]+1;}
};
struct Group:BakedGraphProcessor {
    void configure(std::istream& in)override{
        int source,samples,depth;in>>source>>samples>>depth;sources={source};
        std::ostringstream graph;
        graph<<"GRAPH 3 input baked_input 0 0 0 @ a - d ";
        if(depth)graph<<"group 0 "<<samples<<' '<<depth-1;
        else if(samples)graph<<"delay 0 0 -1 "<<std::setprecision(12)<<double(samples)/48000;
        else graph<<"add 0";
        graph<<" @ a "<<(depth?"a":samples?"ac":"a")<<" output baked_output 1 0 @ a a";
        configureGraph(graph.str(),make,{0},{2},{});
        setFallback(0,float(samples));
    }
    void renderGraph(int frames,AudioIO* io,MidiSource* midi)noexcept override{renderFeedbackGraph(frames,io,midi);}
};
std::unique_ptr<NodeProcessor> make(const std::string& type){
    if(type=="group")return std::make_unique<Group>();
    if(type=="baked_input")return std::make_unique<BakedInput>();
    if(type=="baked_output")return std::make_unique<BakedOutput>();
    if(type=="delay")return std::make_unique<DelayNode>();
    if(type=="out")return std::make_unique<OutputNode>();
    if(type=="add")return std::make_unique<AddOne>();
    throw std::runtime_error(type);
}
int main(){
    for(int depth:{0,1,2})for(int delay:{1,17,256}){
        auto message="GRAPH 3 g group 1 "+std::to_string(delay)+" "+std::to_string(depth)+" @ a a m add 0 @ a a o out 0 0 @ a a";
        auto graph=AudioGraph::compile(message,make);
        auto snapshot=AudioGraph::compile(message,make,true);assert(snapshot.parameterShape()==graph.parameterShape());
        graph.prepare(48000,256);float output[256]{};int elapsed=0;
        for(int frames:{256,13,256,7,256}){graph.process(output,frames);for(int i=0;i<frames;i++)assert(output[i]==(elapsed+i)/delay);elapsed+=frames;}
        if(delay==17){
            auto changed=AudioGraph::compile("GRAPH 3 g group 1 19 "+std::to_string(depth)+" @ a a m add 0 @ a a o out 0 0 @ a a",make,true);
            assert(changed.parameterShape()==graph.parameterShape());
            std::vector<std::shared_ptr<const void>> slots(graph.parameterResourceSlots());ParameterRetirement retirement{slots.data(),slots.size()};
            DelayNode* retained=nullptr;for(auto& node:graph.nodes)if(auto* p=dynamic_cast<DelayNode*>(node.processor.get()))retained=p;
            assert(retained);auto head=retained->writeIndex;graph.applyLiveParameters(changed,retirement);assert(retained->writeIndex==head&&std::abs(retained->timeValue*48000-19)<.0001);
            for(auto& node:graph.nodes)if(auto* p=dynamic_cast<BakedInput*>(node.processor.get()))assert(p->fallback==19);
        }
        std::ostringstream outside;outside<<"GRAPH 3 g group 1 0 "<<depth<<" @ a a d delay 0 0 -1 "<<std::setprecision(12)<<double(delay)/48000<<" @ a ac o out 0 0 @ a a";
        auto external=AudioGraph::compile(outside.str(),make);external.prepare(48000,256);external.process(output,256);
        for(int i=0;i<256;i++)assert(output[i]==1+i/delay);
    }
    bool rejected=false;try{AudioGraph::compile("GRAPH 2 g group 0 0 0 @ a a o out 0 0 @ a a",make);}catch(const std::runtime_error&){rejected=true;}assert(rejected);
    std::cout<<"Compiled/nested group feedback: sample/block timing and instantaneous-cycle rejection passed\n";
}
