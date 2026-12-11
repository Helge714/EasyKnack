#include "AudioGraph.hpp"
#include "nodes/ValueNode.hpp"
#include "nodes/VectorCombineNode.hpp"
#include "nodes/VectorNode.hpp"
#include <cassert>
#include <cstdlib>
#include <new>
using namespace easyknack;
thread_local bool rendering = false;
void *operator new(std::size_t size) {
  assert(!rendering);
  if (auto *p = std::malloc(size ? size : 1))
    return p;
  throw std::bad_alloc();
}
void operator delete(void *p) noexcept {
  assert(!rendering || !p);
  std::free(p);
}
void operator delete(void *p, std::size_t) noexcept { ::operator delete(p); }
std::string entry(int port, double value, bool enabled = true,
                  std::uint64_t device = 0, bool echo = false) {
  return "1 " + std::to_string(port) + " " + (enabled ? "1" : "0") + " 5 50 " +
         std::to_string(value) + " " + std::to_string(device) +
         " 0 7 0 1 0 0 0 " + (echo ? "1" : "0") + " -";
}
void close(double a, double b) { assert(std::abs(a - b) < 1e-5); }
struct Source : MidiSource {
  MidiBlock block;
  void beginBlock(std::size_t, double) noexcept override {}
  const MidiBlock *events(std::uint64_t id) const noexcept override {
    return id == 1 ? &block : nullptr;
  }
  void cc(unsigned offset, unsigned value) {
    block.append(offset, 0xb0 | 7 << 8 | value << 16);
  }
};
std::string bufferedEntry(bool buffer, bool smooth, double delay = 50) {
  auto text = entry(0, 0, true, 1);
  return text.substr(0, text.size() - 1) + "B " + (buffer ? "1" : "0") + " " +
         std::to_string(delay) + " " + (smooth ? "1" : "0") + " 5 -";
}
void bufferedTests() {
  Source midi;
  for (auto t : {10u, 25u, 40u, 70u})
    midi.cc(t, t);
  ControlInterpolation linear(bufferedEntry(true, false));
  linear.begin(150, 1000, &midi);
  rendering = true;
  auto *samples = linear.input(0, 0, 0);
  close(samples[54], 0);
  close(samples[60], 10. / 127);
  close(samples[80], 30. / 127);
  for (int t = 65; t < 110; t++)
    close(samples[t + 1] - samples[t], 1. / 127);
  close(samples[120], 70. / 127);
  close(samples[149], 70. / 127);
  rendering = false;
  // Mouse/model snapshots follow the same buffered timeline, without a MIDI
  // device.
  auto manualText = entry(0, 0);
  manualText = manualText.substr(0, manualText.size() - 1) + "B 1 50 0 5 -";
  ControlInterpolation manual(manualText);
  manual.begin(10, 1000);
  manual.input(0, 0, 0);
  ControlInterpolation snapshot(manualText);
  snapshot.entries[0].value = 1;
  manual.apply(snapshot);
  manual.begin(80, 1000);
  auto *mouse = manual.input(0, 0, 0);
  close(mouse[44], 0);
  close(mouse[50], 1);
  // User path: an audio-rate Vector Combine carries one buffered coordinate per
  // sample.
  VectorCombineNode combine;
  combine.prepare(1000, 150);
  float vectorOutput[150]{};
  ControlInterpolation coordinates(bufferedEntry(true, false));
  coordinates.begin(150, 1000, &midi);
  ProcessContext vectorContext{nullptr, 0,    vectorOutput,
                               150,     1000, vectorOutput};
  vectorContext.controls = &coordinates;
  rendering = true;
  combine.process(vectorContext);
  rendering = false;
  assert(combine.result.count == 150);
  close(combine.result.samples[80][0], 30. / 127);
  close(combine.result.samples[80][1], 0);
  // A point arriving exactly at the buffer horizon still continues the segment.
  Source horizon;
  for (auto t : {10u, 60u, 110u})
    horizon.cc(t, t);
  ControlInterpolation exact(bufferedEntry(true, false));
  exact.begin(200, 1000, &horizon);
  auto *boundary = exact.input(0, 0, 0);
  close(boundary[70], 20. / 127);
  close(boundary[120], 70. / 127);
  // Same delay with rounding: only gesture boundaries change, not the interior.
  ControlInterpolation rounded(bufferedEntry(true, true));
  rounded.begin(150, 1000, &midi);
  rendering = true;
  auto *smooth = rounded.input(0, 0, 0);
  close(smooth[54], 0);
  close(smooth[55], 0);
  close(smooth[80], 30. / 127);
  assert(smooth[56] > 0 && smooth[56] < samples[56]);
  assert(smooth[120] - smooth[119] > 0 && smooth[120] - smooth[119] < 1. / 127);
  for (int i = 0; i < 150; i++)
    assert(smooth[i] >= 0 && smooth[i] <= 70. / 127 + 1e-6);
  close(smooth[120], 70. / 127);
  close(smooth[149], 70. / 127);
  rendering = false;
  // No additional restart-ramp latency: the endpoint arrives after exactly D.
  Source first;
  first.cc(0, 127);
  ControlInterpolation immediate(bufferedEntry(true, false));
  immediate.begin(80, 1000, &first);
  samples = immediate.input(0, 0, 0);
  close(samples[44], 0);
  close(samples[50], 1);
  close(samples[79], 1);
  ControlInterpolation noBuffer(bufferedEntry(false, false));
  noBuffer.begin(80, 1000, &first);
  samples = noBuffer.input(0, 0, 0);
  close(samples[0], 0);
  close(samples[5], 1);
  ControlInterpolation zeroBuffer(bufferedEntry(true, false, 0));
  zeroBuffer.begin(80, 1000, &first);
  samples = zeroBuffer.input(0, 0, 0);
  close(samples[5], 1);
  ControlInterpolation roundedOnly(bufferedEntry(false, true));
  roundedOnly.begin(80, 1000, &first);
  samples = roundedOnly.input(0, 0, 0);
  assert(samples[1] > 0 && samples[1] < .2);
  close(samples[5], 1);
  // Overflow coarsens future points, without allocations or changing the
  // playback head.
  ControlInterpolation saturated(bufferedEntry(true, true));
  saturated.begin(1, 1000);
  saturated.input(0, 0, 0);
  rendering = true;
  for (unsigned t = 1; t < 1500; t++)
    saturated.retarget(saturated.entries[0], t / 1500., t);
  assert(saturated.entries[0].count <= 512);
  saturated.begin(256, 1000);
  samples = saturated.input(0, 0, 0);
  for (int i = 0; i < 256; i++)
    assert(std::isfinite(samples[i]));
  rendering = false;
}
int main() {
  bufferedTests();
  ControlInterpolation liveControl(entry(0,0,false));
  for(double value : {.2,.8,.4}) {
    liveControl.setDriverValue(0,value);
    liveControl.begin(8,48000);
    auto* samples=liveControl.input(0,0,0);
    close(samples[0],value);
    close(samples[7],value);
  }
  ControlInterpolation smoothed(entry(0,0));
  smoothed.begin(8,1000);
  close(smoothed.input(0,0,0)[0],0);
  smoothed.setDriverValue(0,1);
  smoothed.begin(8,1000);
  auto* liveRamp=smoothed.input(0,0,0);
  close(liveRamp[0],0);
  close(liveRamp[5],1);
  // Exact threshold and zero-interval behavior, independent of block rounding.
  ControlInterpolation timing(entry(0, 0));
  timing.begin(1, 1000);
  auto &e = timing.entries[0];
  timing.retarget(e, 1, 100);
  assert(e.remaining == 5); // first => Min
  e.current = .4;
  timing.retarget(e, 0, 102);
  assert(e.remaining == 2);
  close(e.current, .4);
  timing.retarget(e, 1, 152);
  assert(e.remaining == 50); // equal to Max => interval
  timing.retarget(e, 0, 203);
  assert(e.remaining == 5); // greater than Max => Min
  timing.retarget(e, 1, 203);
  assert(e.remaining == 0);
  close(e.current, 1); // same sample => instant

  ControlInterpolation control(entry(0, 0));
  control.begin(10, 1000);
  close(control.input(0, 0, 0)[9], 0);
  ControlInterpolation one(entry(0, 1));
  control.apply(one);
  control.begin(2, 1000);
  rendering = true;
  auto *data = control.input(0, 0, 0);
  close(data[0], 0);
  close(data[1], .2);
  rendering = false;
  // Interrupt at .4 after 2ms: use exactly 2ms, even below the 5ms fallback.
  ControlInterpolation zero(entry(0, 0));
  control.apply(zero);
  control.begin(2, 1000);
  data = control.input(0, 0, 0);
  close(data[0], .4);
  close(data[1], .2);
  for (int i = 0; i < 20; i++) {
    control.begin(10, 1000);
    control.input(0, 0, 0);
  }
  control.apply(one);
  control.begin(10, 1000);
  data = control.input(0, 0, 0);
  close(data[4], .8);
  close(data[5], 1);
  close(data[9], 1); // paused: restart in Min = 5ms
  // A physical source bypasses the entire path, at its own sampling rate.
  float wire[10] = {.7f};
  const float *inputs[] = {wire};
  float out[10]{};
  ProcessContext c{inputs, 1, out, 10, 1000, out};
  c.controls = &control;
  close(c.numericInput(0)[0], .7);
  assert(!control.entries[0].initialized);
  // A disconnect starts from the current editor target, not a stale
  // interpolator buffer.
  c.inputs = nullptr;
  control.begin(10, 1000);
  close(c.numericInput(0)[9], 1);
  ControlInterpolation off(entry(0, -2, false));
  control.apply(off);
  control.begin(10, 1000);
  for (int i = 0; i < 10; i++)
    close(control.input(0, 0, 0)[i], -2);
  // Native MIDI uses sample offsets; GUI echoes must never restart that ramp.
  Source midi;
  ControlInterpolation remote(entry(0, 0, true, 1));
  midi.cc(3, 127);
  remote.begin(5, 1000, &midi);
  data = remote.input(0, 0, 0);
  close(data[3], 0);
  close(data[4], .2);
  ControlInterpolation echo(entry(0, 1, true, 1, true));
  remote.apply(echo);
  midi.block.clear();
  remote.begin(5, 1000, &midi);
  data = remote.input(0, 0, 0);
  close(data[0], .4);
  close(data[2], .8);
  close(data[3], 1);
  remote.begin(10, 1000, &midi);
  data = remote.input(0, 0, 0);
  close(data[0], 1);
  close(data[9], 1);
  // Control-rate evaluations advance the ramp clock by the complete block.
  ControlInterpolation held(entry(0, 0));
  held.begin(10, 1000);
  held.input(0, 0, 0);
  held.apply(one);
  held.begin(10, 1000);
  close(held.input(0, 0, 0)[0], 0);
  held.begin(10, 1000);
  close(held.input(0, 0, 0)[0], 1);
  // No heap work while generating ramps or applying snapshots.
  rendering = true;
  held.apply(zero);
  held.begin(256, 48000);
  held.input(0, 0, 0);
  rendering = false;
  bool invalid = false;
  try {
    ControlInterpolation bad("1 0 1 50 5 0 0 0 7 0 1 0 0 0 0");
  } catch (...) {
    invalid = true;
  }
  assert(invalid);
  // Converted unit mappings use the exact MIDI table, after the original
  // mapping.
  auto table = entry(0, .1, true, 1);
  table = table.substr(0, table.size() - 1) + "LUT";
  for (int i = 0; i < 128; i++)
    table += " " + std::to_string(.1 + .9 * i / 127.);
  ControlInterpolation mapped(table);
  close(ControlInterpolation::map(mapped.entries[0], 64. / 127),
        .1 + .9 * 64 / 127);
  // Unit changes jump to the same physical value in the new numeric domain.
  mapped.begin(10, 1000);
  mapped.input(0, 0, 0);
  mapped.apply(one);
  mapped.resetTargets();
  mapped.begin(10, 1000);
  close(mapped.input(0, 0, 0)[0], 1);
  // Ordinary graph live updates preserve the interpolator; explicit Control
  // stays block-held.
  auto graph = [](int value, const char *rate) {
    return AudioGraph::parse("GRAPH 2 v value " + std::to_string(value) +
                             " @ " + rate + " - ~ " + entry(0, value) +
                             " ~ out out 0 0 @ a a");
  };
  auto live = graph(0, "a");
  auto changed = graph(1, "a");
  assert(live.parameterShape() == changed.parameterShape());
  std::array<float, 256> audio{};
  live.process(audio.data(), 256);
  std::vector<std::shared_ptr<const void>> resources(
      live.parameterResourceSlots());
  ParameterRetirement retired{resources.data(), resources.size()};
  rendering = true;
  live.applyLiveParameters(changed, retired);
  live.process(audio.data(), 256);
  rendering = false;
  assert(audio[0] == 0 && audio[239] < 1);
  close(audio[240], 1);
  close(audio[255], 1);
  auto block = graph(0, "c");
  block.process(audio.data(), 256);
  auto next = graph(1, "c");
  resources.clear();
  resources.resize(block.parameterResourceSlots());
  retired = {resources.data(), resources.size()};
  block.applyLiveParameters(next, retired);
  block.process(audio.data(), 256);
  for (int i = 1; i < 256; i++)
    close(audio[i], audio[0]);
  // Feed a burst larger than the native queue with a MIDI timestamp every
  // two render blocks. Retry full-queue submissions as the protocol writer does.
  auto engine=std::make_unique<AudioEngine>();
  engine->publish(AudioGraph::parse("GRAPH 2 v value 0 @ a - ~ "+
      entry(0,0,false)+" ~ out out 0 0 @ a a"));
  engine->playing.store(true);
  monitorGain.store(1.f);
  std::array<float,64> stereo{};
  ManualTriggerReceiver driverTrigger;
  driverTrigger.bind("timed:trigger");
  constexpr int burst=400;
  const auto step=static_cast<std::int64_t>(64e9/sampleRate);
  int submitted=0;
  for(int blockIndex=0;blockIndex<burst*2;++blockIndex){
    while(submitted<burst){
      const double value=(submitted%2==0)?.25:.75;
      std::istringstream frame("1 "+std::to_string(1000000000LL+submitted*step)+
          " 2 v 0 "+std::to_string(value)+" timed:trigger 256 0");
      if(!engine->queueDriverFrame(frame,true))break;
      ++submitted;
    }
    engine->render(stereo.data(),32);
    assert(driverTrigger.take()==(blockIndex%2==0?1:0));
    const double expected=(blockIndex/2%2==0)?.25:.75;
    // The engine applies its startup monitor envelope after graph rendering.
    if(blockIndex>150 && std::abs(stereo[62]-expected)>1e-5) { std::fprintf(stderr,"block %d: %f expected %f\n",blockIndex,stereo[62],expected); std::abort(); }
  }
  assert(submitted==burst);

}
