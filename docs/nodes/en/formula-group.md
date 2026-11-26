# Formula Group

On macOS, native optimization requires Apple's Command Line Tools or Xcode. The
interpreter remains available without a native compiler. Build errors provide a
log; after installing the tools, retry native optimization.

## Overview

Computes custom formulas through a configurable group interface.

## Inputs

| [Name](../../user/en/reference-tables.md#name) | [Data type](../../user/en/data-types.md) | [Editor range](../../user/en/reference-tables.md#editor-range) | [Signal range](../../user/en/reference-tables.md#signal-range) | [Default](../../user/en/reference-tables.md#default) | [Unit](../../user/en/units.md) | [Rate](../../user/en/rates.md) | [Visibility](../../user/en/reference-tables.md#visibility) |
| --- | --- | --- | --- | --- | --- | --- | --- |
| signal | [Value](../../user/en/data-types.md#value) | ±∞ | ±∞ | 0 | — | [Auto](../../user/en/rates.md#auto) | Always |
| Source | [Editor](../../user/en/reference-tables.md) | Formula editor | — | result = signal; | — | — | Inspector |
| Rate | [Editor](../../user/en/reference-tables.md) | Auto, Audio, Control | — | Auto | — | — | Inspector |
| Oversampling | [Editor](../../user/en/reference-tables.md) | Off, 2×, 4×, 8× | — | Off | — | — | Group-General |
| Live preview | [Editor](../../user/en/reference-tables.md) | Off / On | — | On | — | — | Inspector |
| Group IO | [Editor](../../user/en/reference-tables.md) | Numeric, Trigger, Buffer ports | — | signal → result | — | — | Inspector |

## Outputs

| [Name](../../user/en/reference-tables.md#name) | [Data type](../../user/en/data-types.md) | [Range](../../user/en/reference-tables.md#range) | [Rate](../../user/en/rates.md) | [Channel](../../user/en/data-types.md#channels) |
| --- | --- | --- | --- | --- |
| result | [Value](../../user/en/data-types.md#value) | ±∞ | [Auto](../../user/en/rates.md#auto) | [Auto](../../user/en/data-types.md#channels) |

## Behavior

Its title uses a geometric function symbol to distinguish it from ordinary groups.

Group-IO defines port labels, units and stable code identifiers. The initial interface is signal → result. For a Buffer input, choose **Buffer resource**; resources are supported as inputs only.

Audio executes per sample, Control per block; Auto selects the permitted rate from the used inputs. Used Audio/Trigger inputs must not be lost through an incompatible Control setting. In Spectral Groups, formulas execute per bin/frame.

The [Formula language reference](../../user/en/formula-language.md) explains syntax, state/final/const, types, context, Buffer access, functions and loops. See the [workflow](../../user/en/formula-group.md) for a first formula.

### Oversampling

Choose **Group-General → Oversampling** for nonlinear audio formulas. Input interpolation and output anti-alias filters surround execution at 2×, 4× or 8× the audio sample rate. Off preserves normal execution. Auto selects Audio; explicit Control cannot be combined with oversampling. Spectral-bin formulas do not support it.

`sampleRate`, `samplePosition`, `sampleIndex` and `blockSize` describe the oversampled signal. Time in seconds is unchanged. Buffer-resource indices, lengths, write positions and sample rates remain in the resource's original sample domain. Persistent state advances at the higher rate, independently per channel and voice. Trigger inputs occur once at their original sample; trigger outputs map back to that sample and are not filtered.

Numeric input-to-output filter latency is **64 audio samples**, independent of the factor. Formulas generating audio without a numeric signal path have **32 samples** of output-filter latency. At 48 kHz these are approximately 1.33 ms and 0.67 ms. Parallel paths are not aligned automatically: add the corresponding Delay to the dry path. The filters attenuate frequencies close to Nyquist. Oversampling does not normalize effect loudness. Preview, native optimization, Bake and export use the same filters. Sample feedback remains supported with this additional filter delay.

### Editor

Completion appears while typing identifiers or with Ctrl+Space. Hover, signature help and inline argument labels explain functions. Ctrl+left-click jumps to a user declaration or opens the corresponding built-in function in the language reference, in the independently selected documentation language. Enter and Format indent code; calls use `name(...)` and definitions `name(...) {`.

The status distinguishes Applied, Not applied yet and Invalid draft from native optimization progress. Live preview applies valid edits after a short pause; otherwise use Apply. Invalid drafts keep the last accepted program running and show a contrasting ! badge in the Formula node title; hover shows the error. A loading message appears if background editor preparation is still running.

## Mute

| [Mutable](../../user/en/muting.md) | [Input](../../user/en/reference-tables.md#input-output) | [Output](../../user/en/reference-tables.md#input-output) |
| --- | --- | --- |
| Yes | Configured group input | Configured group output |

## Insertion

| [Input](../../user/en/reference-tables.md#input-output) | [Output](../../user/en/reference-tables.md#input-output) |
| --- | --- |
| Configured group input | Configured group output |

## Delayable

| [Sample-wise feedback](../../user/en/reference-tables.md#feedback) |
| --- |
| Supported |

[Node index](index.md) · [Deutsch](../de/formula-group.md)
