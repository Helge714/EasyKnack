#include "nodes/GranulatorNode.hpp"
#include <cassert>
#include <cstdio>
#include <cstdlib>
#include <new>
static bool counting=false;static std::size_t allocations=0;
void* operator new(std::size_t n){if(counting)++allocations;if(auto* p=std::malloc(n?n:1))return p;throw std::bad_alloc();}
void* operator new[](std::size_t n){return ::operator new(n);}
void operator delete(void* p)noexcept{std::free(p);}void operator delete[](void* p)noexcept{std::free(p);}
void operator delete(void* p,std::size_t)noexcept{std::free(p);}void operator delete[](void* p,std::size_t)noexcept{std::free(p);}
using namespace easyknack;
struct Block {
    HistoryResource h;std::array<float,256> out{},silence{},mod{};
    const float* inputs[9]{};const DspResource* resources[9]{};char rates[9]{};
    Block(){h.samples.assign(48000,1);h.immutable=true;h.sampleRate=48000;h.end=h.samples.size();resources[0]=&h;std::fill_n(rates,9,'c');}
    void run(GranulatorNode& node,std::size_t n=256,double fs=48000){
        ProcessContext c{inputs,9,out.data(),n,fs,silence.data(),n};c.resourceInputs=resources;c.sourceRates=rates;
        counting=true;node.process(c);counting=false;assert(allocations==0);
        for(std::size_t i=0;i<n;i++)assert(std::isfinite(out[i]));
    }
};
int main(){
    // A single Hann grain: exact endpoints, no normalization cancellation of the envelope.
    {Block b;GranulatorNode n;n.duration=5;n.density=1;n.grains.resize(1);b.run(n,240);
        assert(n.started==1&&n.active==0);assert(b.out.front()==0);assert(std::abs(b.out[239])<1e-7);assert(b.out[120]>.999);
        n.density=0;b.run(n);for(float v:b.out)assert(v==0);
    }
    // Density is global, not multiplied by voices, and independent of block partition.
    {Block a,b;GranulatorNode n,m;n.seed=m.seed=42;n.duration=m.duration=10;n.density=m.density=100;
        for(int i=0;i<187;i++){a.run(n);b.run(m,128);auto first=b.out;b.run(m,128);
            for(int j=0;j<128;j++){assert(a.out[j]==first[j]);assert(a.out[j+128]==b.out[j]);}}
        assert(n.started==100&&n.dropped==0);assert(n.started==m.started);
    }
    // Saturation skips starts, leaving the full requested duration intact.
    {Block b;GranulatorNode n;n.grains.resize(1);n.duration=100;n.density=1000;
        for(int i=0;i<10;i++)b.run(n);assert(n.started==1&&n.dropped>40&&n.active==1);assert(n.grains[0].length==4800);
        n.density=0;for(int i=0;i<10;i++)b.run(n);assert(n.active==0&&n.started==1);
    }
    // Stereo keeps the same grain decisions with channel-local samples; seed and state handover.
    {Block l,r;for(std::size_t i=0;i<l.h.samples.size();i++){l.h.samples[i]=float(std::sin(i*.1));r.h.samples[i]=-l.h.samples[i];}
        GranulatorNode left,right;left.bindIdentity("stereo");right.shareChannelState(left);
        left.jitter=right.jitter=.8;left.variation=right.variation=.7;
        for(int i=0;i<100;i++){l.run(left);r.run(right);for(int j=0;j<256;j++)assert(l.out[j]==-r.out[j]);}
        GranulatorNode replacement;replacement.bindIdentity("stereo");replacement.applyParameters(left);replacement.inheritState(left);
        l.run(left);auto expected=l.out;l.run(replacement);assert(expected==l.out);
        replacement.seed=7;l.run(replacement);assert(replacement.grains[0].age<=256);
    }
    // Reverse playback reads a descending ramp; frozen grains hold one sample.
    {Block b;for(std::size_t i=0;i<b.h.samples.size();i++)b.h.samples[i]=float(i);
        GranulatorNode n;n.duration=10;n.density=1;n.speed=-1;n.position=.5;n.spread=0;b.run(n,128);
        GranulatorNode::Grain g;g.length=480;
        for(int i=1;i<128;i++){g.age=i;assert(std::abs(b.out[i]/GranulatorNode::envelope(g)-(23999.5-i))<.01);}
    }
    // File playback rate conversion, held per grain, and runtime numeric input rate handling.
    {Block b;b.h.sampleRate=24000;GranulatorNode n;n.spread=0;n.position=0;n.duration=100;n.density=1;
        b.mod.fill(2);b.inputs[6]=b.mod.data();b.rates[6]='c';b.run(n);assert(n.grains[0].step==1);
        b.mod.fill(0);b.run(n);assert(n.grains[0].step==1);
    }
    // Overlap normalization attenuates only when envelope power exceeds one.
    {Block a,b;GranulatorNode raw,normalized;raw.seed=normalized.seed=3;raw.density=normalized.density=400;
        raw.duration=normalized.duration=50;raw.normalize=false;bool attenuated=false;
        for(int block=0;block<15;block++){a.run(raw);b.run(normalized);for(int i=0;i<256;i++){
            assert(b.out[i]<=a.out[i]+1e-6);if(a.out[i]>2&&b.out[i]<a.out[i]-.1)attenuated=true;
        }}assert(attenuated);
    }
    // Moving recording rings: speed 0 and reverse must not cross either live boundary.
    for(double speed:{-2.,0.,1.,2.}){
        Block b;b.h.immutable=false;b.h.samples.assign(1024,1);b.h.overwritten.resize(256);b.h.end=4096;
        GranulatorNode n;n.speed=speed;n.duration=5;n.density=100;n.position=.5;n.spread=1;
        for(int block=0;block<12;block++){
            b.h.beginBlock(256);for(int i=0;i<256;i++)b.h.append(1);
            b.run(n);for(std::size_t k=0;k<n.active;k++){
                auto& g=n.grains[k];assert(g.position>=double(b.h.end)-1024-1e-6);assert(g.position<=double(b.h.end)+1e-6);
            }
        }
        assert(n.started>0);
    }
    // Impossible recording grain is skipped, rather than clamped into a repeated edge sample.
    {Block b;b.h.immutable=false;b.h.samples.resize(16);b.h.end=32;GranulatorNode n;n.speed=0;n.duration=100;b.run(n);assert(n.started==0&&n.dropped>0);}
    // Empty and missing resources stay silent; invalid controls cannot create nonfinite samples.
    {Block b;GranulatorNode n;b.inputs[5]=b.mod.data();b.mod.fill(std::numeric_limits<float>::quiet_NaN());b.run(n);assert(n.started==0);
        b.resources[0]=nullptr;b.run(n);for(float v:b.out)assert(v==0);}
    std::puts("Granulator timing, pool, stereo, state, rates, recording safety and zero-allocation checks passed.");
}
