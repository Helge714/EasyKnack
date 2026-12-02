#include "AudioGraph.hpp"
#include "FrameAverageGraphs.hpp"
#include <cassert>
#include <thread>
using namespace easyknack;

static void gatedValues(){
    float data[8]={2,4,6,8,10,12,14,16},start[8]={1},gate[8]{};
    float result[6][8]{};float* outputs[6];for(int p=0;p<6;p++)outputs[p]=result[p];
    const float* inputs[]={data,start,gate};char rates[]={'a','e','e'};
    ProcessContext c{inputs,3,result[0],8,8,result[0],8};c.outputs=outputs;c.outputCount=6;c.sourceRates=rates;
    ValueAverageNode average;average.measurement.measurements=true;average.measurement.requestedCount=3;
    average.process(c);assert(result[1][7]==0&&average.measurement.active); // connected, but silent
    gate[0]=gate[3]=gate[6]=1;average.process(c);
    assert(result[1][6]==3&&result[0][6]==8&&result[2][6]==1);
    assert(result[4][7]==2&&result[5][7]==14&&std::abs(result[3][7]-std::sqrt(24.))<1e-5);
    start[0]=0;average.process(c);assert(result[0][7]==8&&result[2][6]==0); // held
    // Time completion is independent of trigger density; nonfinite values do not count.
    start[0]=1;average.measurement.measurements=false;average.measurement.duration=.5;
    std::fill_n(gate,8,0.f);average.process(c);assert(result[1][7]==0&&result[2][3]==1);
    average.measurement.measurements=true;average.measurement.requestedCount=1;
    gate[0]=gate[2]=1;data[0]=std::numeric_limits<float>::quiet_NaN();average.process(c);
    assert(result[1][2]==1&&result[0][2]==6&&result[2][2]==1);
    // A Control source is sampled once per Measure trigger, not once per block.
    rates[0]='c';data[0]=5;average.measurement.requestedCount=2;average.process(c);
    assert(result[1][2]==2&&result[0][2]==5);
}

static void framePipeline(bool synchronous){
    constexpr std::size_t block=128;
    auto fft=std::make_unique<SpectrumNode>();fft->size=64;fft->hop=16;fft->synchronous=synchronous;
    fft->window=SpectrumWindow::rectangular;fft->sources={0};fft->prepare(48000,block);
    assert(fft->outputCount()==2&&fft->outputResourceKind(1)==ResourceKind::none&&fft->resourceOutput(1)==nullptr);
    SpectralFeaturesNode features;features.prepare(48000,block);
    ValueAverageNode average;average.measurement.measurements=true;average.measurement.requestedCount=1000;
    float audio[block],zero[block]{},pulses[block]{},start[block]{1},feature[8][block]{},result[6][block]{};
    const float* fftInputs[]={audio};float* fftOutputs[]={zero,pulses};
    ProcessContext f{fftInputs,1,zero,block,48000,zero,block};f.outputs=fftOutputs;f.outputCount=2;
    ValueEventBuffer events;ValueEventBuffer* fftEvents[]={nullptr,&events};f.valueEventOutputs=fftEvents;
    const DspResource* resources[]={&fft->resource};float* featureOutputs[8];for(int p=0;p<8;p++)featureOutputs[p]=feature[p];
    ProcessContext d{nullptr,1,feature[0],block,48000,zero,block};d.outputs=featureOutputs;d.outputCount=8;d.resourceInputs=resources;
    const float* averageInputs[]={feature[0],start,pulses};char rates[]={'a','e','e'};
    float* averageOutputs[6];for(int p=0;p<6;p++)averageOutputs[p]=result[p];
    const ValueEventBuffer* inputsEvents[]={nullptr,nullptr,&events};
    ProcessContext a{averageInputs,3,result[0],block,48000,zero,block};a.outputs=averageOutputs;a.outputCount=6;
    a.sourceRates=rates;a.valueEventInputs=inputsEvents;
    double sum=0;unsigned accepted=0;bool varied=false;float previous=0;
    for(unsigned b=0;b<(synchronous?3u:40u);b++){
        for(unsigned i=0;i<block;i++)audio[i]=static_cast<float>(std::sin((b*block+i)*(.03+.1*b)));
        events.clear(block);fft->process(f);features.process(d);
        if(synchronous){assert(events.count==(b?8u:5u));if(!b)assert(events.events[0].sampleOffset==63);}
        else if(events.count)assert(events.count==1&&events.events[0].sampleOffset==0);
        for(const auto& e:events){float value=feature[0][e.sampleOffset];sum+=value;accepted++;
            if(previous&&std::abs(value-previous)>1)varied=true;
            previous=value;
        }
        average.process(a);start[0]=0;
        assert(result[1][block-1]==accepted);
        if(accepted)assert(std::abs(result[0][block-1]-sum/accepted)<.01);
        if(!synchronous)std::this_thread::sleep_for(std::chrono::milliseconds(2));
    }
    assert(accepted>1&&varied);
}
static void graphPipeline(){
    for(unsigned configuration=0;configuration<2;configuration++){
        auto graph=AudioGraph::parse(frameGraphs[configuration]);ValueAverageNode* average=nullptr;
        for(auto& node:graph.nodes)if(node.processorId=="valueaverage"){
            average=static_cast<ValueAverageNode*>(node.processor.get());submitManualTrigger(node.id+":start");
        }
        assert(average);float output[256]{};
        for(unsigned block=0;block<200;block++){
            ++manualTriggerEpoch;graph.process(output,256);
            if(average->measurement.count==12)break;
            if(configuration)std::this_thread::sleep_for(std::chrono::milliseconds(2));
        }
        assert(average->measurement.count==12&&!average->measurement.active&&average->mean>0);
    }
}
int main(){gatedValues();framePipeline(true);framePipeline(false);graphPipeline();}
