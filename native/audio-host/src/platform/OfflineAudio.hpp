#pragma once
#include "HostServices.hpp"
#include "KeyboardMidi.hpp"
#include "../GraphRuntime.hpp"
#include <atomic>
#include <thread>

namespace easyknack::platform {
/** Unpaced DSP clock with no hardware callbacks. Audio Recorder nodes own file output. */
class OfflineAudio final : public HostAudioBackend {
    AudioEngine& engine;
    std::atomic<bool> running{false};
    std::thread worker;
public:
    explicit OfflineAudio(AudioEngine& engine):engine(engine){}
    ~OfflineAudio() override { setRunning(false); }
    void setRunning(bool enabled) override {
        if(enabled==running.load())return;
        if(!enabled){
            running.store(false);
            if(worker.joinable())worker.join();
            return;
        }
        running.store(true);
        try {
            worker=std::thread([this]{
                std::array<float,maxBlockSize*2> discarded{};
                while(running.load(std::memory_order_relaxed))engine.render(discarded.data(),blockSize);
            });
        } catch(...) {
            running.store(false);
            throw;
        }
    }
    std::uint64_t generation()const override{return 0;}
    float takePeak(const std::string&)noexcept override{return 0;}
    std::string clockDescription()const override{return "Offline (unpaced)";}
    std::string bufferDescription()const override{return std::to_string(blockSize)+" frames";}
    AudioBackendCapabilities capabilities()const override{return {};}
    std::vector<AudioEndpoint> enumerateInputs()override{return {};}
    std::vector<AudioEndpoint> enumerateOutputs()override{return {};}
    void prepare(const std::vector<AudioRoute>&)override{}
    void refresh()override{}
    std::string status()const override{return {};}
    AudioIOStatistics statistics()const override{return {};}
    void beginBlock(std::size_t)noexcept override{}
    float input(const std::string&,std::size_t,std::size_t)const noexcept override{return 0;}
    void output(const std::string&,std::size_t,const float*,std::size_t)noexcept override{}
    void endBlock(const float*,std::size_t)noexcept override{}
};
inline HostServices createOfflineHostServices(AudioEngine& engine){
    return {std::make_unique<KeyboardMidi>(),std::make_unique<UnavailableVolume>(),
            std::make_unique<OfflineAudio>(engine)};
}
}
