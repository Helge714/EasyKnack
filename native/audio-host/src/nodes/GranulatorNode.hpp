#pragma once
#include "ParameterContracts.hpp"
#include "../NodeProcessor.hpp"
#include "../BufferRead.hpp"
#include "../NoiseSharing.hpp"
#include <array>

namespace easyknack {
struct GranulatorNode final:NodeProcessor {
    struct Grain {double position=0,step=1;std::uint64_t age=0,length=2;bool triangle=false;};
    // Control-thread allocation; active voices grow and finish automatically.
    static constexpr std::size_t safetyCapacity=32768;
    std::vector<Grain> grains=std::vector<Grain>(safetyCapacity);std::size_t active=0;
    double position=.5,spread=1,duration=50,variation=0,density=40,speed=1,jitter=0;
    int seed=-1;bool triangle=false,normalize=true;
    std::uint32_t automaticSeed=1,randomState=1,stateSeed=0;
    std::uint64_t historyIdentity=0,started=0,dropped=0;
    double phase=0,interval=1;bool running=false;
    bool supportsScalarInputs()const noexcept override{return true;}
    bool canShareChannels()const noexcept override{return true;}
    bool supportsLiveParameters()const noexcept override{return true;}
    ResourceKind inputResourceKind(std::size_t p)const noexcept override{return p==0?ResourceKind::history:ResourceKind::none;}
    void bindIdentity(const std::string& id)override{automaticSeed=noiseIdentitySeed(id);}
    void shareChannelState(NodeProcessor& other)override{automaticSeed=static_cast<GranulatorNode&>(other).automaticSeed;}
    static double bound(double value,double low,double high,double fallback=0)noexcept{return std::isfinite(value)?std::clamp(value,low,high):fallback;}
    double random()noexcept{randomState^=randomState<<13;randomState^=randomState>>17;randomState^=randomState<<5;return randomState*(1./4294967296.);}
    void configure(std::istream& in)override{
        auto p=parameters::GranulatorNodeParameters::read(in);sources=p.sources();
        position=p.position_value;spread=p.spread_value;duration=p.duration_value;variation=p.variation_value;
        density=p.density_value;speed=p.speed_value;jitter=p.jitter_value;seed=p.seed_value;
        triangle=p.window_value=="triangle";normalize=p.normalize_value!=0;
    }
    void applyParameters(const NodeProcessor& other)noexcept override{
        auto& p=static_cast<const GranulatorNode&>(other);position=p.position;spread=p.spread;duration=p.duration;
        variation=p.variation;density=p.density;speed=p.speed;jitter=p.jitter;seed=p.seed;
        triangle=p.triangle;normalize=p.normalize;
    }
    void inheritState(const NodeProcessor& other)noexcept override{
        auto& p=static_cast<const GranulatorNode&>(other);active=std::min(p.active,grains.size());std::copy_n(p.grains.begin(),active,grains.begin());randomState=p.randomState;
        stateSeed=p.stateSeed;historyIdentity=p.historyIdentity;phase=p.phase;interval=p.interval;running=p.running;
        started=p.started;dropped=p.dropped;
    }
    void adoptState(NodeProcessor& other)noexcept override{inheritState(other);}
    static double envelope(const Grain& g)noexcept{
        double t=double(g.age)/double(g.length-1);
        return g.triangle?1-std::abs(2*t-1):.5-.5*std::cos(6.2831853071795864769*t);
    }
    void process(ProcessContext& c)noexcept override{
        auto* h=static_cast<const HistoryResource*>(c.resource(0));
        if(!h||h->samples.empty()){std::fill_n(c.output,c.bufferSize,0.f);active=0;running=false;historyIdentity=0;return;}
        auto pos=c.numericInput(1,position),range=c.numericInput(2,spread),dur=c.numericInput(3,duration),
            vary=c.numericInput(4,variation),dens=c.numericInput(5,density),rate=c.numericInput(6,speed),
            timing=c.numericInput(7,jitter),seedInput=c.numericInput(8,seed);
        auto selected=static_cast<int>(bound(seedInput[0],-1,16777215,-1));
        auto newSeed=selected<0?automaticSeed:static_cast<std::uint32_t>(selected)+1;
        if(historyIdentity!=h->identity||stateSeed!=newSeed){
            historyIdentity=h->identity;stateSeed=newSeed;randomState=newSeed?newSeed:1;active=0;phase=0;interval=1;running=false;
        }
        const double size=double(h->samples.size()),fileRatio=h->immutable&&h->sampleRate>0?h->sampleRate/c.sampleRate:1.;
        for(std::size_t i=0;i<c.bufferSize;i++){
            double frequency=bound(dens[i],0,c.sampleRate*.5);
            if(frequency>0){
                if(!running){phase=interval;running=true;}
                if(phase>=interval){
                    phase-=interval;
                    double length=std::round(bound(dur[i],.001,10000,50)*.001*c.sampleRate*
                        (1+bound(vary[i],0,1)*(2*random()-1)));
                    Grain g;g.length=static_cast<std::uint64_t>(std::clamp(length,3.,c.sampleRate*20));
                    g.step=bound(rate[i],-8,8,1)*fileRatio;g.triangle=triangle;
                    double low=0,high=size-1;
                    if(!h->immutable){
                        double head=bufferHeadAt(*h,i),life=double(g.length-1),travel=g.step*life;
                        // Keep the entire grain between the moving oldest sample and write head.
                        low=std::max({0.,head-size,head+life-size-travel,-travel});
                        high=std::min(head-1,head+life-1-travel);
                    }
                    double center=bound(pos[i],0,1,.5),width=bound(range[i],0,1,1);
                    double from=std::max(0.,center-width*.5),to=std::min(1.,center+width*.5);
                    g.position=low+(high-low)*(from+(to-from)*random());
                    if(low<=high&&active<grains.size()){grains[active++]=g;++started;}else ++dropped;
                    interval=std::max(.05,1+bound(timing[i],0,1)*(2*random()-1));
                }
                phase+=frequency/c.sampleRate;
            }else{running=false;phase=0;}
            double sum=0,power=0;
            for(std::size_t k=0;k<active;){
                auto& g=grains[k];double weight=envelope(g);
                double sample=h->immutable?readBufferPosition(*h,g.position,i).audio:readBufferClamped(*h,g.position,i).audio;
                if(std::isfinite(sample))sum+=sample*weight;
                power+=weight*weight;g.position+=g.step;
                if(h->immutable)g.position=wrapBufferPosition(g.position,size);
                if(++g.age>=g.length)grains[k]=grains[--active];else ++k;
            }
            if(normalize&&power>1)sum/=std::sqrt(power);
            c.output[i]=std::isfinite(sum)?static_cast<float>(std::clamp(sum,-double(std::numeric_limits<float>::max()),double(std::numeric_limits<float>::max()))):0;
        }
    }
    void processExport(ProcessContext& c)noexcept{process(c);}
};
EASYKNACK_NODE(GranulatorNode,"granulator")
}
