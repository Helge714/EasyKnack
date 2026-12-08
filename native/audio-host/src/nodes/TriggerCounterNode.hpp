#pragma once
#include "ParameterContracts.hpp"
#include "../TriggerInput.hpp"
namespace easyknack {
struct TriggerCounterNode : NodeProcessor {
    bool supportsSampleFeedback()const noexcept override{return true;}
    bool supportsTriggerFeedback()const noexcept override{return true;}
    ManualTriggerReceiver trigger,reset;
    std::uint32_t index=0;
    float count=16;
    bool wrapping=false;
    void bindIdentity(const std::string& id)override{trigger.bind(id+":trigger");reset.bind(id+":reset");}
    void shareChannelState(NodeProcessor& other)override{auto& p=static_cast<TriggerCounterNode&>(other);trigger=p.trigger;reset=p.reset;}
    void shareVoiceState(NodeProcessor& other)override{shareChannelState(other);}
    bool canShareChannels()const noexcept override{return true;}
    bool supportsScalarInputs()const noexcept override{return true;}
    std::size_t outputCount()const noexcept override{return 2;}
    bool writesEventBuffer(std::size_t port)const noexcept override{return port==1;}
    bool supportsLiveParameters()const noexcept override{return true;}
    void applyParameters(const NodeProcessor& other)noexcept override{auto& p=static_cast<const TriggerCounterNode&>(other);count=p.count;wrapping=p.wrapping;}
    void configure(std::istream& in)override{auto p=parameters::TriggerCounterNodeParameters::read(in);sources=p.sources();count=p.count_value;wrapping=p.wrap_value!=0;}
    void inheritState(const NodeProcessor& other)noexcept override{
        auto* p=dynamic_cast<const TriggerCounterNode*>(&other);if(!p)return;
        index=p->index;trigger.seen=p->trigger.seen;reset.seen=p->reset.seen;
    }
    void process(ProcessContext& c)noexcept override{
        TriggerInput input(c,0,trigger),restart(c,1,reset);auto counts=c.numericInput(2,count);
        auto* events=c.eventOutput(1);auto* pulses=c.outputAt(1);
        if(events)events->initial=0;
        for(std::size_t i=0;i<c.bufferSize;++i){
            if(restart.at(i))index=0;
            bool fired=input.at(i);
            if(fired){
                constexpr std::uint32_t maximum=16777216;
                if(wrapping){
                    const auto limit=static_cast<std::uint32_t>(std::round(std::clamp(std::isfinite(counts[i])?counts[i]:count,1.f,static_cast<float>(maximum))));
                    index=index>=limit?1:index+1;
                }else if(index<maximum){
                    ++index;
                }
                if(events)events->push(static_cast<std::uint32_t>(c.sampleOffset+i),1,ValueEventKind::trigger);
            }
            c.output[i]=static_cast<float>(index);
            if(pulses)pulses[i]=fired?1:0;
        }
    }
};
EASYKNACK_NODE(TriggerCounterNode,"triggercounter")
}
