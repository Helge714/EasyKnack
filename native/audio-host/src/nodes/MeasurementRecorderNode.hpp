#pragma once
#include "ParameterContracts.hpp"
#include "../TriggerInput.hpp"
#include "../Analysis.hpp"
#include <chrono>
namespace easyknack {
/** Retain every captured row until Clear; UI polling never consumes or overwrites rows. */
struct MeasurementRecorderNode : NodeProcessor {
    static constexpr std::size_t maxRows=4096,header=12;
    ManualTriggerReceiver record;
    std::size_t count=1,stored=0,submitted=0;
    unsigned channel=0;
    std::uint64_t generation=0,session=0,samples=0;
    std::vector<float> fallback;
    std::vector<float> rows;
    std::shared_ptr<AnalysisMailbox> mailbox;
    std::unique_ptr<AnalysisFrame> packet=std::make_unique<AnalysisFrame>();
    bool isObserver()const noexcept override{return true;}
    bool observesWithoutInputs()const noexcept override{return true;}
    bool canShareChannels()const noexcept override{return true;}
    bool separatesChannels()const noexcept override{return true;}
    bool supportsScalarInputs()const noexcept override{return true;}
    bool inputUsesBlockData(std::size_t)const noexcept override{return true;}
    char executionRate()const noexcept override{return 'a';}
    void bindIdentity(const std::string& id)override{record.bind(id+":record");mailbox=std::make_shared<AnalysisMailbox>();analysisMailboxes[id]=mailbox;}
    void configure(std::istream& in)override{
        auto p=parameters::MeasurementRecorderNodeParameters::read(in);sources=p.sources();
        if(p.inputs_value<1||static_cast<std::size_t>(p.inputs_value)!=p.values_sources.size())throw std::runtime_error("Invalid recorder input count");
        count=static_cast<std::size_t>(p.inputs_value);generation=std::stoull(p.generation_value,nullptr,16);
        if(p.channel_value!="left"&&p.channel_value!="right"&&p.channel_value!="mix")throw std::runtime_error("Invalid recorder channel");
        channel=p.channel_value=="right"?1:p.channel_value=="mix"?2:0;
        fallback.clear();std::istringstream values(p.fallbacks_value);std::string value;
        while(std::getline(values,value,':'))fallback.push_back(std::stof(value));
        if(fallback.size()!=count)throw std::runtime_error("Invalid recorder defaults");
    }
    void prepare(double,std::size_t)override{
        static std::atomic<std::uint64_t> identity{static_cast<std::uint64_t>(std::chrono::steady_clock::now().time_since_epoch().count())};
        session=++identity;rows.resize(maxRows*(4+2*count));fallback.resize(count);
        const auto capacity=header+rows.size();
        if(capacity>AnalysisFrame::maxValues){packet->extended.resize(capacity);if(mailbox)for(auto& frame:mailbox->frames)frame.extended.resize(capacity);}
    }
    void adoptState(NodeProcessor& old)noexcept override{
        auto& p=static_cast<MeasurementRecorderNode&>(old);if(generation!=p.generation)return;
        if(count==p.count)rows.swap(p.rows);
        else for(std::size_t i=0;i<p.stored;++i){
            auto* target=rows.data()+i*(4+2*count);const auto* source=p.rows.data()+i*(4+2*p.count);
            std::copy_n(source,4,target);
            for(std::size_t j=0;j<count;++j){target[4+2*j]=j<p.count?source[4+2*j]:0;target[5+2*j]=j<p.count?source[5+2*j]:0;}
        }
        stored=p.stored;samples=p.samples;session=p.session;record=p.record;
    }
    static void words(float* target,std::uint64_t value)noexcept{for(unsigned i=0;i<4;i++)target[i]=static_cast<float>((value>>(16*i))&65535);}
    void process(ProcessContext& c)noexcept override{
        std::fill_n(c.output,c.bufferSize,0.f);if(c.channelIndex!=0)return;
        TriggerInput trigger(c,0,record);
        for(std::size_t i=0;i<c.bufferSize;i++)if(trigger.at(i)&&stored<maxRows){
            auto* row=rows.data()+stored*(4+2*count);words(row,samples+i);
            for(std::size_t p=0;p<count;p++){
                const auto port=p+1;auto value=c.numericInput(port,fallback[p])[i];
                if(channel&&c.rightInputs&&port<c.inputCount&&c.rightInputs[port]){
                    float right=c.rightInputs[port][c.sourceRates&&c.sourceRates[port]=='c'?0:i];
                    value=channel==2?(value+right)*.5f:right;
                }
                row[4+2*p]=std::isfinite(value)?1.f:0.f;row[5+2*p]=std::isfinite(value)?value:0.f;
            }
            ++stored;
        }
        samples+=c.bufferSize;
        if(stored>submitted&&mailbox){
            // Retry a full mailbox on a later block, including when no more triggers arrive.
            auto write=mailbox->write.load(std::memory_order_relaxed);
            if((write+1)%mailbox->frames.size()==mailbox->read.load(std::memory_order_acquire))return;
            auto& f=*packet;f.confidence=static_cast<float>(c.sampleRate);auto* data=f.data();data[0]=-9137;data[1]=2;data[2]=static_cast<float>(count);data[3]=static_cast<float>(stored);
            words(data+4,generation);words(data+8,session);
            std::copy_n(rows.data(),stored*(4+2*count),data+header);f.valueCount=header+stored*(4+2*count);mailbox->publish(f);submitted=stored;
        }
    }
};
EASYKNACK_NODE(MeasurementRecorderNode,"measurementrecorder")
}
