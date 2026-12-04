# Impulse Noise

## Overview

Generates sparse, one-sample bipolar impulses using independent random timing or Velvet cells.

## Inputs

| [Name](../../user/en/reference-tables.md#name) | [Data type](../../user/en/data-types.md) | [Editor range](../../user/en/reference-tables.md#editor-range) | [Signal range](../../user/en/reference-tables.md#signal-range) | [Default](../../user/en/reference-tables.md#default) | [Unit](../../user/en/units.md) | [Rate](../../user/en/rates.md) | [Visibility](../../user/en/reference-tables.md#visibility) |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Density | [Value](../../user/en/data-types.md#value) | 0–sample rate | 0–sample rate, clamped; nonfinite → 0 | 1000 | impulses/s (Hz) | [Audio / Control](../../user/en/rates.md) | Always |
| Seed | [Value](../../user/en/data-types.md#value) | −1–16 777 215 | −1–16 777 215, floored and clamped | −1 | — | [Control](../../user/en/rates.md#control) | Always |
| Distribution | [Editor](../../user/en/reference-tables.md) | Independent / Velvet | — | Independent | — | — | Always |

## Outputs

| [Name](../../user/en/reference-tables.md#name) | [Data type](../../user/en/data-types.md) | [Range](../../user/en/reference-tables.md#range) | [Rate](../../user/en/rates.md) | [Channel](../../user/en/data-types.md#channels) |
| --- | --- | --- | --- | --- |
| Audio Out | [Audio](../../user/en/data-types.md#audio) | −1, 0, +1 | [Audio](../../user/en/rates.md#audio) | [Auto](../../user/en/data-types.md#channels) |
| Trigger | [Trigger](../../user/en/data-types.md#trigger) | One event per impulse, including consecutive samples | [Event](../../user/en/rates.md#trigger) | Auto |

## Behavior

Independent tests each sample with probability Density / sample rate; each impulse has an independently chosen sign. Counts fluctuate and impulses can cluster. Velvet chooses exactly one sample and one sign independently per cell. Cell duration is sample rate / Density; fractional carry alternates integer cell lengths without systematic rounding bias. Density changes apply at the next cell; zero stops immediately and discards the pending cell. Extremely long cells are limited to one trillion samples.

Impulse width is always one sample. At Density = sample rate every sample is ±1. The Trigger event stream marks every nonzero sample, even consecutive impulses. Gain and pulse shaping can be applied downstream; Density is not a spectral color or a loudness normalization control.

Seed −1 uses the logical node identity, shared by channel and instance copies. Explicit seeds reproduce the sequence; contextual seeds provide independent copies. A new seed or distribution restarts the random sequence and pending cell. Muting silences both outputs. Supports Instance Groups and source export; a new native host is required.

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
| Supported |

[Node index](index.md) · [Deutsch](../de/impulse-noise.md)
