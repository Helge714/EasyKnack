#include "nodes/NoiseNode.hpp"
#include <array>
#include <cassert>
#include <cstdio>
#include <sstream>

using namespace easyknack;

static std::array<double,2> spectrum(NoiseMode mode) {
    constexpr int size=4096;
    constexpr double pi=3.14159265358979323846;
    std::array<float,size> samples{},silence{};
    NoiseNode node;node.mode=mode;node.seedValue=123;
    ProcessContext context{nullptr,0,samples.data(),size,48000,silence.data(),size};
    std::array<double,2> power{};
    for(int frame=-8;frame<64;++frame){
        node.process(context);
        for(float value:samples)assert(std::isfinite(value)&&std::abs(value)<=1);
        if(frame<0)continue;
        for(int band=0;band<2;++band)for(int bin=(band?256:32);bin<(band?264:40);++bin){
            double coefficient=2*std::cos(2*pi*bin/size),a=0,b=0;
            for(int i=0;i<size;++i){
                double window=.5-.5*std::cos(2*pi*i/size);
                double next=samples[i]*window+coefficient*a-b;b=a;a=next;
            }
            power[band]+=a*a+b*b-coefficient*a*b;
        }
    }
    return power;
}

int main(){
    auto white=spectrum(NoiseMode::white),blue=spectrum(NoiseMode::blue),violet=spectrum(NoiseMode::violet);
    const double octaves=std::log2(259.5/35.5);
    auto slope=[&](auto power){return 10*std::log10((power[1]/power[0])/(white[1]/white[0]))/octaves;};
    std::printf("Blue: %.3f dB/octave; Violet: %.3f dB/octave\n",slope(blue),slope(violet));
    assert(std::abs(slope(blue)-3)<.5);
    assert(std::abs(slope(violet)-6)<.25);

    NoiseNode source,oldBlue;source.seedValue=oldBlue.seedValue=42;
    std::istringstream parameters("violet");oldBlue.configure(parameters);
    std::array<float,256> a{},b{},silence{};
    ProcessContext x{nullptr,0,a.data(),a.size(),48000,silence.data(),silence.size()};auto y=x;y.output=b.data();
    float previous=0;
    for(int block=0;block<8;++block){
        source.process(x);oldBlue.process(y);
        for(std::size_t i=0;i<a.size();++i){assert(b[i]==.5f*(a[i]-previous));previous=a[i];}
    }
}
