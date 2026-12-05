#pragma once
#include "SineCloud.hpp"
#include <array>

namespace easyknack {
/** Direct additive research mode. Storage is prepared off the audio thread.
 * Frequency rotations change every 16 samples; phase is never reset by drift. */
struct LiveSineCloud {
    static constexpr unsigned maximumCount=16384;
    static constexpr double tau=6.2831853071795864769;
    struct Settings {
        unsigned count=10000,seed=0;double minimum=20,maximum=20000;
        bool randomPhases=true;int distribution=1;
        double amplitudeVariation=0,drift=0,driftTime=1,lifetime=0;
        bool operator==(const Settings& p)const noexcept {
            return count==p.count&&seed==p.seed&&minimum==p.minimum&&maximum==p.maximum&&randomPhases==p.randomPhases&&distribution==p.distribution&&amplitudeVariation==p.amplitudeVariation&&drift==p.drift&&driftTime==p.driftTime&&lifetime==p.lifetime;
        }
    };
    struct Voice {
        std::uint64_t rng=0,age=0,length=0,driftAge=0,driftLength=1;
        double frequency=0,amplitude=1,x=1,y=0,rx=1,ry=0;
        double from=0,to=0,ex=1,ey=0,erx=1,ery=0;
    };
    std::vector<Voice> voices;
    Settings current;bool initialized=false;double rate=48000,scale=1;
    std::uint64_t clock=0;
    void prepare(double sampleRate){rate=sampleRate;voices.resize(maximumCount);initialized=false;}
    static double random(Voice& v)noexcept{return (SineCloudTable::random(v.rng)>>11)*0x1.0p-53;}
    void rotation(Voice& v)noexcept{
        const double t=double(v.driftAge)/v.driftLength;
        const double cents=v.from+(v.to-v.from)*(.5-.5*std::cos(t*3.141592653589793));
        const double f=std::clamp(v.frequency*std::exp2(cents/1200.),std::min(current.minimum,current.maximum),std::max(current.minimum,current.maximum));
        const double angle=tau*f/rate;v.rx=std::cos(angle);v.ry=std::sin(angle);
    }
    void birth(Voice& v,unsigned index,bool initial)noexcept{
        double lo=std::min(current.minimum,current.maximum),hi=std::max(current.minimum,current.maximum);
        double u=current.distribution==0?(double(index)+1)/(current.count+1):random(v);
        v.frequency=current.distribution==2?std::exp(std::log(lo)+u*std::log(hi/lo)):lo+u*(hi-lo);
        v.amplitude=1-current.amplitudeVariation*random(v);
        double phase=current.randomPhases?tau*random(v):0;v.x=std::cos(phase);v.y=std::sin(phase);
        v.from=0;v.to=(2*random(v)-1)*current.drift;v.driftAge=0;
        v.driftLength=std::max<std::uint64_t>(1,std::llround(current.driftTime*rate));
        v.length=current.lifetime>0?std::max<std::uint64_t>(2,std::llround(current.lifetime*rate*(.5+.5*random(v)))):0;
        v.age=initial&&v.length?std::uint64_t(random(v)*v.length):0;
        double envelopePhase=v.length?tau*v.age/v.length:0;
        v.ex=std::cos(envelopePhase);v.ey=std::sin(envelopePhase);
        double step=v.length?tau/v.length:0;v.erx=std::cos(step);v.ery=std::sin(step);rotation(v);
    }
    void update(Settings p)noexcept{
        p.count=std::clamp(p.count,1u,maximumCount);
        p.minimum=std::clamp(p.minimum,.00001,rate*.5);p.maximum=std::clamp(p.maximum,.00001,rate*.5);
        if(initialized&&p==current)return;
        current=p;clock=0;initialized=true;
        // Fixed expected-energy scaling, independent of phase and short-term peaks.
        const double a=p.amplitudeVariation;
        scale=1/std::sqrt(p.count*(1-a+a*a/3));
        for(unsigned j=0;j<p.count;j++){auto& v=voices[j];v.rng=std::uint64_t(p.seed)^(0x9e3779b97f4a7c15ULL*(j+1));birth(v,j,true);}
    }
    float sample()noexcept{
        double sum=0;
        for(unsigned j=0;j<current.count;j++){
            auto& v=voices[j];
            if(v.length&&v.age>=v.length)birth(v,j,false);
            if(current.drift>0&&v.driftAge>=v.driftLength){v.from=v.to;v.to=(2*random(v)-1)*current.drift;v.driftAge=0;rotation(v);}
            if(current.drift>0&&(clock&15)==0)rotation(v);
            sum+=v.amplitude*v.y*(v.length?.5-.5*v.ex:1);
            const double x=v.x*v.rx-v.y*v.ry;v.y=v.x*v.ry+v.y*v.rx;v.x=x;
            if(v.length){const double ex=v.ex*v.erx-v.ey*v.ery;v.ey=v.ex*v.ery+v.ey*v.erx;v.ex=ex;++v.age;}
            ++v.driftAge;
            if((clock&4095)==4095){double norm=1/std::hypot(v.x,v.y);v.x*=norm;v.y*=norm;double en=1/std::hypot(v.ex,v.ey);v.ex*=en;v.ey*=en;}
        }
        ++clock;return float(sum*scale);
    }
};
}
