# Formula Group

Create a Formula Group and define its ports in Group-IO. Use their code identifiers in the editor. The initial numeric ports are `signal` and `result`:

```c
result = clamp(signal * 2, -1, 1);
```

Assign every numeric output on every execution path. Trigger inputs are booleans; a true Trigger output emits an event and starts false again on every evaluation.

Local variables last for one evaluation. Persistent values use `state` before other statements. With an added `frequency` input in Hz and Audio rate:

```c
state double phase = 0;
result = sin(tau * phase);
phase += frequency / sampleRate;
phase -= floor(phase);
```

Auto, Audio or Control selects evaluation rate. The separate [language reference](formula-language.md) explains syntax, state/final/const, types, functions, loops and Buffer access. Completion and hover help show available functions and context values. Digital Noise is an alternative for changing random control signals.

Buffer inputs provide indexed reads and metadata; an audio input does not provide arbitrary past history. **Live** applies valid code after a short pause; otherwise use **Apply**. Invalid code shows diagnostics. Saving retains code and initial states, not running DSP state.

[Manual](index.md) · [Node index](../../nodes/en/index.md) · [Deutsch](../de/formula-group.md)

### Oversampling

Choose **Group-General → Oversampling** for nonlinear audio formulas. Input interpolation and output anti-alias filters surround execution at 2×, 4× or 8× the audio sample rate. Off preserves normal execution. Auto selects Audio; explicit Control cannot be combined with oversampling. Spectral-bin formulas do not support it.

`sampleRate`, `samplePosition`, `sampleIndex` and `blockSize` describe the oversampled signal. Time in seconds is unchanged. Buffer-resource indices, lengths, write positions and sample rates remain in the resource's original sample domain. Persistent state advances at the higher rate, independently per channel and voice. Trigger inputs occur once at their original sample; trigger outputs map back to that sample and are not filtered.

Numeric input-to-output filter latency is **64 audio samples**, independent of the factor. Formulas generating audio without a numeric signal path have **32 samples** of output-filter latency. At 48 kHz these are approximately 1.33 ms and 0.67 ms. Parallel paths are not aligned automatically: add the corresponding Delay to the dry path. The filters attenuate frequencies close to Nyquist. Oversampling does not normalize effect loudness. Preview, native optimization, Bake and export use the same filters. Sample feedback remains supported with this additional filter delay.
