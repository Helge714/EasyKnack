#pragma once
#include <array>
#include <cmath>
#include <stdexcept>
#include <memory>

namespace easyknack {
/** Causal polyphase interpolation and decimation. Configuration never runs in process(). */
struct FormulaOversampling {
    static constexpr unsigned span=64,maxFactor=8,maxTaps=span*maxFactor+1;
    unsigned factor=1,taps=1,inputHead=0,outputHead=0;
    struct State {
    std::array<double,maxTaps> kernel{};
    std::array<std::array<float,span+1>,16> inputs{};
    std::array<std::array<float,maxTaps>,8> outputs{};
    };
    std::unique_ptr<State> state;
    void inheritState(const FormulaOversampling& old)noexcept{if(factor==old.factor&&state&&old.state){*state=*old.state;inputHead=old.inputHead;outputHead=old.outputHead;}}
    void configure(unsigned selected){
        if(selected!=1&&selected!=2&&selected!=4&&selected!=8)throw std::invalid_argument("Formula oversampling must be 1, 2, 4 or 8");
        factor=selected;taps=span*factor+1;inputHead=outputHead=0;state.reset();
        if(factor==1)return;
        state=std::make_unique<State>();
        constexpr double pi=3.14159265358979323846;
        double sum=0,cutoff=.46/factor;
        for(unsigned i=0;i<taps;i++){
            double x=double(i)-double(taps-1)/2;
            double sinc=x==0?2*cutoff:std::sin(2*pi*cutoff*x)/(pi*x);
            double window=.42-.5*std::cos(2*pi*i/(taps-1))+.08*std::cos(4*pi*i/(taps-1));
            state->kernel[i]=sinc*window;sum+=state->kernel[i];
        }
        for(unsigned i=0;i<taps;i++)state->kernel[i]/=sum;
    }
    void input(unsigned port,float value)noexcept{state->inputs[port][inputHead]=value;}
    float interpolate(unsigned port,unsigned phase)const noexcept{
        double value=0;unsigned index=inputHead;
        for(unsigned k=phase;k<taps;k+=factor){value+=state->kernel[k]*state->inputs[port][index];index=index?index-1:span;}
        return float(value*factor);
    }
    void output(unsigned port,float value)noexcept{state->outputs[port][outputHead]=value;}
    float decimate(unsigned port)const noexcept{
        double value=0;unsigned index=outputHead;
        for(unsigned k=0;k<taps;k++){value+=state->kernel[k]*state->outputs[port][index];index=index?index-1:taps-1;}return float(value);
    }
    void nextPhase()noexcept{outputHead=(outputHead+1)%taps;}
    void nextFrame()noexcept{inputHead=(inputHead+1)%(span+1);}
};
}
