# Instance Group processor support

Instance Groups execute independent DSP state per instance. Ordinary nested groups
are flattened; nested Instance and Spectral Groups keep their execution domains.
Formula Groups are materialized before instance validation.

The supported set includes oscillators and noise (including Independent/Velvet Impulse Noise), scalar math and mapping, filters,
panning and channel routing, vectors and spatial receivers, envelopes, trigger
processing, live Buffers and both Buffer Readers. FFT, Spectral Groups, Spectrum
Blur/Shift/Prune and IFFT can form a complete spectral processing chain per instance.
Autocorrelation, spectral/correlation descriptors, level and pitch detection,
Spectrum Statistics and finite averaging can supply internal control signals.
Step Switch supports independent trigger/index selection per instance, including
nested groups and Bake/export. Its visible highlight and saved selection represent
the first instance (the all-zero instance path when nested); manual selection
addresses all replicas. Only that representative publishes selection telemetry.
Its Value, Vector, Wavetable, Buffer, Spectrum and Analysis modes also work inside
instances. Resource selection is block-aligned and forwards the source handle;
the group's existing public-boundary type restrictions still apply.

The public boundary currently accepts numeric, Buffer, Vector, Spectrum and Wavetable
inputs and dynamically sized numeric or Spectrum outputs. Spectrum outputs use typed
`MultipleSpectrumOutputNode` boundaries and reduce aligned complex frames with
Sum/Mean independently per stereo channel. Other resources and triggers may be
routed internally. Instance Merge remains the numeric boundary between
per-instance processing and shared processing.

Input and output counts are derived from each group interface. The unchanged source-reference format uses
`node + 256 * output`; readers validate the referenced node and its actual output
count. Prepared runtime, event-adapter, spectral and instance buffers follow the
declared output counts. Graph-node/voice budgets and integer addressability remain
separate constraints. Regressions: `DynamicOutputsTest`, `WideGroupOutputsTest`.

`ParameterContract.sources(...)` declares a counted source list. Use
`NativeProcessor.inputs(state)` for instance-specific ordering; the parameterless
overload describes the default layout. Compiled group `inputs` metadata determines
its list size. Generated readers validate list counts and entries; native
`LegacyGroupParameters.hpp` also reads the previous fixed 8/16-source contracts.
Spectral history/trigger masks and instance rate buffers are prepared to actual
sizes. `WideGroupInputsTest` covers 20 numeric, 12 Spectrum and 24 frame inputs,
including a high-slot trigger, export, persistence and old-contract loading.

Partial Analysis, Partial Group, Partials to Spectrum, Spectrum Math/Mix and Residual Model may form an internal pipeline. Configured partial capacities propagate through nested instance/export preparations before audio processing. Partials resources are internal to that pipeline; the public Instance Group boundary restrictions above still apply. Partial programs evaluate once per frame and retain state by tracked ID.

## Deliberate exclusions

- Hardware input/output and MIDI device/voice processors need explicit ownership
  and voice-domain rules. Feed the supported public inputs from outside instead.
- Viewers, scopes, pitch monitors and measurement recorders have one visible or
  stored result. They need an instance-selection or aggregation policy first.
- Audio File and File Buffer require reviewed sharing of file assets, playback
  state and memory before replication is enabled.
- Spectrum to Waveform combines capture and document/UI telemetry; each instance
  needs an unambiguous capture-result owner before it can be enabled.
- Bin processors belong inside a Spectral Group, including when that Spectral
  Group is nested inside an Instance Group.

Storage and processor state are prepared up to Maximum instances. Internal FFTs
and Buffers therefore multiply their memory and preparation costs by that maximum,
even when fewer instances are active. Place identical processing after Instance
Merge when it should be shared.

## Registration checks

The canonical table is `native/audio-host/src/InstanceProcessors.inc`. Each
`EASYKNACK_INSTANCE_PROCESSOR("id", NativeType)` entry permits that processor in
independent instances and supplies its C++ factory type. `MultipleGraphNode`
expands the table directly; Java `InstanceProcessorCatalog` projects the same
entries into immutable metadata. `NativeProcessor.supportsInstances()` drives
validation and menu filtering. Export uses the same native type mapping; ordinary
exports retain their existing support and specialization rules.

The table is bundled as `easyknack/InstanceProcessors.inc`, included in the source
SDK, and required by the package integrity gate. Verified development class
locations read the owning checkout's table, so Eclipse does not need generated
capability source code. Unknown processors are excluded by default; custom source
plugins are not implicitly granted Instance execution.

`NativeContractGenerator` audits entries against all built-in Java definitions
and their native headers. New eligible processors need one capability entry,
not separate Java/native allowlists. Include the native header where its type is
required and validate resource ownership, independent state, stereo, Audio/Control
combinations, and Bake/export before enabling it. Existing per-processor rate,
channel-sharing and sample-feedback contracts remain authoritative; eligibility
alone does not claim every processor supports every rate or feedback domain.

`InstanceProcessorCatalogTest` checks packaged metadata, malformed/duplicate
entries and exclusions. `InstanceDspCatalogTest` configures and prepares every
allowed built-in through the real native factory and compares stereo live/exported
FFT -> Blur -> Prune -> Shift -> IFFT execution and independent instance resources.
