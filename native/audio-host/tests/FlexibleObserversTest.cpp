#include "nodes/MeasurementRecorderNode.hpp"
#include "nodes/ValueViewerNode.hpp"
#include <cassert>
#include <cstdlib>
#include <new>

static bool counting=false;static std::size_t allocations=0;
void* operator new(std::size_t n){if(counting)++allocations;if(auto* p=std::malloc(n?n:1))return p;throw std::bad_alloc();}
void* operator new[](std::size_t n){return ::operator new(n);}
void operator delete(void* p)noexcept{std::free(p);}void operator delete[](void* p)noexcept{std::free(p);}
void operator delete(void* p,std::size_t)noexcept{std::free(p);}void operator delete[](void* p,std::size_t)noexcept{std::free(p);}

using namespace easyknack;
int main(){
    auto old=std::make_unique<MeasurementRecorderNode>();old->count=1;old->bindIdentity("flex");old->prepare(48000,8);
    float trigger[8]{},value[8]{42},out[8]{};const float* inputs[]={trigger,value};char rates[]={'e','c'};
    ValueEventBuffer events;events.clear(8);events.push(2,1,ValueEventKind::trigger);const ValueEventBuffer* eventInputs[]={&events,nullptr};
    ProcessContext c{inputs,2,out,8,48000,out,8};c.sourceRates=rates;c.valueEventInputs=eventInputs;old->process(c);
    auto node=std::make_unique<MeasurementRecorderNode>();node->count=64;node->bindIdentity("flex");node->prepare(48000,8);
    counting=true;node->adoptState(*old);counting=false;assert(allocations==0);
    assert(node->stored==1&&node->rows[5]==42&&node->rows[6]==0);
    std::vector<const float*> sources(65,value);sources[0]=trigger;std::vector<char> sourceRates(65,'c');sourceRates[0]='e';
    std::vector<const ValueEventBuffer*> allEvents(65,nullptr);allEvents[0]=&events;
    c.inputs=sources.data();c.inputCount=65;c.sourceRates=sourceRates.data();c.valueEventInputs=allEvents.data();
    auto frame=std::make_unique<AnalysisFrame>();
    for(unsigned i=0;i<700;++i){
        counting=true;node->process(c);counting=false;assert(allocations==0);
        assert(node->mailbox->latest(*frame));assert(frame->data()[1]==2);assert(frame->data()[3]==i+2);
    }
    assert(frame->valueCount>AnalysisFrame::maxValues);assert(frame->data()[12+132+5+2*63]==42);
    // Transport formatting runs off the audio callback and preserves the whole payload.
    node->process(c);auto wire=analysisResponse();assert(wire.find(" flex ")!=std::string::npos);
    auto viewer=std::make_unique<ValueViewerNode>();viewer->count=64;viewer->bindIdentity("many-values");viewer->prepare(48000,8);
    c.inputs=sources.data()+1;c.inputCount=64;c.sourceRates=sourceRates.data()+1;c.valueEventInputs=nullptr;
    for(unsigned i=0;i<180;++i){counting=true;viewer->process(c);counting=false;assert(allocations==0);viewer->mailbox->latest(*frame);}
    assert(frame->frequency==64&&frame->values[8+63*3+2]==42);
    auto raw=std::make_unique<ValueViewerNode>();raw->count=64;raw->raw=true;raw->bindIdentity("raw-values");raw->prepare(48000,8);
    assert(raw->capacity==4096);
    for(unsigned i=0;i<180;++i){counting=true;raw->process(c);counting=false;assert(allocations==0);raw->mailbox->latest(*frame);}
    assert(frame->valueCount>AnalysisFrame::maxValues&&frame->data()[8+63*3+2]==42);
}
