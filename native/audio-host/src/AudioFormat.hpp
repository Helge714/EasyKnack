#pragma once
#include <algorithm>
#include <atomic>
#include <cmath>
#include <stdexcept>
#include <vector>

namespace easyknack {
// Set once by the control process before constructing any graph or starting devices.
inline constexpr int maxBlockSize=2048;
inline int blockSize=256;
inline unsigned sampleRate=48000;
enum class RenderMode { realtime, offlineDiscard, offlineRecord };
inline RenderMode renderMode=RenderMode::realtime;
inline std::atomic<float> monitorGain{0.2f};
inline std::atomic<bool> outputClipped{false};
inline std::atomic<bool> limitRecordingPeak{false};
inline bool offlineRendering() noexcept { return renderMode!=RenderMode::realtime; }
inline float monitorSample(float value) noexcept {
    if(std::abs(value)>1.f && !offlineRendering())outputClipped.store(true,std::memory_order_relaxed);
    return std::clamp(value,-1.f,1.f);
}
inline void configureAudioFormat(unsigned rate,int frames){
    if(rate<8000||rate>192000||frames<32||frames>maxBlockSize||(frames&(frames-1)))
        throw std::invalid_argument("Invalid audio format: sample rate 8000..192000 Hz, power-of-two block size 32..2048 required");
    sampleRate=rate;blockSize=frames;
}
// Graph-owned buffers are allocated at the selected size on the control thread.
// Callback scratch arrays use maxBlockSize and never allocate.
struct AudioBlock:std::vector<float>{
    AudioBlock():std::vector<float>(static_cast<std::size_t>(blockSize),0.f){}
    explicit AudioBlock(std::size_t count):std::vector<float>(count,0.f){}
    void fill(float value)noexcept{std::fill(begin(),end(),value);}
};
}
