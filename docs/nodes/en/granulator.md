# Granulator

## Overview

Produces overlapping, windowed grains from a buffer resource.

## Inputs

| [Name](../../user/en/reference-tables.md#name) | [Data type](../../user/en/data-types.md) | [Editor range](../../user/en/reference-tables.md#editor-range) | [Signal range](../../user/en/reference-tables.md#signal-range) | [Default](../../user/en/reference-tables.md#default) | [Unit](../../user/en/units.md) | [Rate](../../user/en/rates.md) | [Visibility](../../user/en/reference-tables.md#visibility) |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Buffer | [Buffer resource](../../user/en/data-types.md#buffer) | — | Buffer | — | — | [Control](../../user/en/rates.md#control) | Always |
| Position | [Value](../../user/en/data-types.md#value) | 0–1 | 0–1 | 0.5 | — | [Auto](../../user/en/rates.md#auto) | Always |
| Position spread | [Value](../../user/en/data-types.md#value) | 0–1 | 0–1 | 1 | — | [Auto](../../user/en/rates.md#auto) | Always |
| Grain duration | [Value](../../user/en/data-types.md#value) | 0.1–10000 ms | 0.001–10000 ms | 50 ms | [ms](../../user/en/units.md), [s](../../user/en/units.md), [smp](../../user/en/units.md) | [Auto](../../user/en/rates.md#auto) | Always |
| Duration variation | [Value](../../user/en/data-types.md#value) | 0–1 | 0–1 | 0 | — | [Auto](../../user/en/rates.md#auto) | Always |
| Density | [Value](../../user/en/data-types.md#value) | 0–1000 Hz | 0–sampleRate/2 Hz | 40 Hz | [Hz](../../user/en/units.md), [kHz](../../user/en/units.md) | [Auto](../../user/en/rates.md#auto) | Always |
| Speed | [Value](../../user/en/data-types.md#value) | ±8 | ±8 | 1 | — | [Auto](../../user/en/rates.md#auto) | Always |
| Timing randomness | [Value](../../user/en/data-types.md#value) | 0–1 | 0–1 | 0 | — | [Auto](../../user/en/rates.md#auto) | Always |
| Seed | [Value](../../user/en/data-types.md#value) | -1–16777215 | -1–16777215 | -1 | — | [Control](../../user/en/rates.md#control) | Always |
| Envelope | [Editor](../../user/en/reference-tables.md) | Hann / Triangle | — | Hann | — | — | Inspector |
| Normalize overlap | [Editor](../../user/en/reference-tables.md) | Off / On | — | On | — | — | Inspector |

## Outputs

| [Name](../../user/en/reference-tables.md#name) | [Data type](../../user/en/data-types.md) | [Range](../../user/en/reference-tables.md#range) | [Rate](../../user/en/rates.md) | [Channel](../../user/en/data-types.md#channels) |
| --- | --- | --- | --- | --- |
| Audio Out | [Audio](../../user/en/data-types.md#audio) | ±∞ | [Audio](../../user/en/rates.md#audio) | [Auto](../../user/en/data-types.md#channels) |

## Behavior

File buffers are read circularly. Position 0–1 addresses the beginning to end; Position spread is the width of a uniformly sampled interval around it, clipped at 0 and 1. Recording buffers use the available interval between the oldest sample and write head. This interval is narrowed for the chosen duration and speed so the whole grain avoids unwritten or overwritten samples. A start is skipped if no safe interval exists.

Duration, speed, position and envelope are held for each grain. Duration is sampled uniformly from `Duration × (1 ± Variation)`, limited to at least 3 samples and at most 20 s. Speed 1 plays normally, negative values reverse playback and 0 holds a sample. File buffers account for differing sample rates.

Density requests the total starts per second. Timing randomness 0 gives regular intervals; 1 varies them approximately between zero and twice the regular interval (minimum: 5%). At Density 0, existing grains finish without new starts. The active voice count follows grain duration and density automatically, without a user-set voice limit. A technical safety ceiling of 32768 simultaneous grains skips excess starts without truncating running grains.

Hann and Triangle envelopes start and end at 0. Without normalization, grains are added. Optional overlap normalization divides the sum by `sqrt(max(1, Σ w²))`, where `w` denotes the current envelope weights. It guarantees neither a peak ceiling nor matched perceived loudness.

Seed -1 uses the node identity; matching explicit seeds and controls yield the same random sequence. Stereo channels share start times and random decisions while retaining their own audio. Changing Seed or Buffer discards active grains and restarts the sequence. Instance Index can drive Seed for independent instances. The existing granulation group remains unchanged.

## Mute

| [Mutable](../../user/en/muting.md) | [Input](../../user/en/reference-tables.md#input-output) | [Output](../../user/en/reference-tables.md#input-output) |
| --- | --- | --- |
| Yes | — | — |

## Insertion

| [Input](../../user/en/reference-tables.md#input-output) | [Output](../../user/en/reference-tables.md#input-output) |
| --- | --- |
| — | — |

## Delayable

| [Sample-wise feedback](../../user/en/reference-tables.md#feedback) |
| --- |
| Not supported |

[Node index](index.md) · [Deutsch](../de/granulator.md)
