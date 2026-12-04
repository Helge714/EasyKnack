#pragma once
#include "ParameterContracts.hpp"
#include "../NodeProcessor.hpp"
#include "../NoiseSharing.hpp"
#include <atomic>
#include <cmath>

namespace easyknack {
struct ImpulseNoiseNode : NodeProcessor {
    float densityValue=1000;int seedValue=-1;bool velvet=false;
    inline static std::atomic<std::uint32_t> counter{0x73a916e5u};
    std::uint32_t automaticSeed=counter.fetch_add(0x9e3779b9u,std::memory_order_relaxed),activeSeed=0,rng=1;
    std::uint64_t remaining=0,delay=0;double carry=0;float sign=1;bool activeVelvet=false;
    bool supportsScalarInputs()const noexcept override{return true;}
    bool supportsSampleFeedback()const noexcept override{return true;}
    bool canShareChannels()const noexcept override{return true;}
    bool writesEventBuffers()const noexcept override{return true;}
    std::size_t outputCount()const noexcept override{return 2;}
    void bindIdentity(const std::string& id)override{automaticSeed=noiseIdentitySeed(id);}
    void shareChannelState(NodeProcessor& p)override{automaticSeed=static_cast<ImpulseNoiseNode&>(p).automaticSeed;}
    bool supportsLiveParameters()const noexcept override{return true;}
    void applyParameters(const NodeProcessor& p)noexcept override{const auto& n=static_cast<const ImpulseNoiseNode&>(p);densityValue=n.densityValue;seedValue=n.seedValue;velvet=n.velvet;}
    void configure(std::istream& in)override{
        auto p=parameters::ImpulseNoiseNodeParameters::read(in);sources=p.sources();densityValue=p.density_value;seedValue=p.seed_value;
        if(p.mode_value!="independent"&&p.mode_value!="velvet")throw std::runtime_error("Invalid impulse noise distribution");
        velvet=p.mode_value=="velvet";
    }
    void inheritState(const NodeProcessor& p)noexcept override{
        const auto& n=static_cast<const ImpulseNoiseNode&>(p);automaticSeed=n.automaticSeed;activeSeed=n.activeSeed;rng=n.rng;
        remaining=n.remaining;delay=n.delay;carry=n.carry;sign=n.sign;activeVelvet=n.activeVelvet;
    }
    double random()noexcept{rng^=rng<<13;rng^=rng>>17;rng^=rng<<5;return double(rng)/4294967296.;}
    void process(ProcessContext& c)noexcept override{
        auto seed=noiseSeedValue(c.numericInput(1,float(seedValue))[0]);auto selected=seed<0?automaticSeed:noiseExplicitSeed(seed);
        if(selected==0)selected=1;
        if(activeSeed!=selected||activeVelvet!=velvet){activeSeed=selected;rng=selected;remaining=0;carry=0;activeVelvet=velvet;}
        auto density=c.numericInput(0,densityValue);auto* triggers=c.outputAt(1);
        for(std::size_t i=0;i<c.bufferSize;++i){
            double rate=std::isfinite(density[i])?std::clamp(double(density[i]),0.,c.sampleRate):0.;
            float value=0;bool fire=false;
            if(rate<=0){remaining=0;carry=0;}
            else if(!velvet){fire=random()<rate/c.sampleRate;if(fire)value=random()<.5?-1.f:1.f;}
            else {
                if(remaining==0){
                    // Fractional carry keeps the long-term density for noninteger cell lengths.
                    double length=std::min(c.sampleRate/rate,1.e12)+carry;
                    remaining=std::max<std::uint64_t>(1,static_cast<std::uint64_t>(std::floor(length)));carry=length-remaining;
                    delay=static_cast<std::uint64_t>(random()*remaining);sign=random()<.5?-1.f:1.f;
                }
                if(delay==0){fire=true;value=sign;delay=remaining;}else --delay;
                --remaining;
            }
            c.output[i]=value;if(triggers)triggers[i]=fire?1.f:0.f;
            if(fire)if(auto* events=c.eventOutput(1))events->push(static_cast<std::uint32_t>(c.sampleOffset+i),1,ValueEventKind::trigger);
        }
    }
    void processExport(ProcessContext& c)noexcept{process(c);}
};
EASYKNACK_NODE(ImpulseNoiseNode,"impulsenoise")
}
