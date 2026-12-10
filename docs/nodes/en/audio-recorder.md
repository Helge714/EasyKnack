# Audio Recorder

Choose **File format** on the recorder. Float WAV stores 32-bit samples, PCM WAV offers 16 or 24 bit, and MP3 encodes a compressed file. **From filename** preserves the WAV/MP3 behavior of existing projects. Explicit formats determine the filename extension. Set **Recording level** in the recorder inspector for the next take. **Original level** preserves signal values in float WAV. **Attenuate peaks** applies one gain factor to a take above the configured ceiling when it is finalized. For MP3 the ceiling applies before encoding. The Audio Out level affects playback only.

## Overview

Records triggered audio takes as WAV or MP3 files.

On macOS, MP3 uses the bundled replaceable LAME library, as on Linux: 128 kbit/s
mono or 192 kbit/s stereo, with finalized gapless delay/padding metadata. The
bundled library is also available to locally compiled Bake/plugin hosts.

## Inputs

| [Name](../../user/en/reference-tables.md#name) | [Data type](../../user/en/data-types.md) | [Editor range](../../user/en/reference-tables.md#editor-range) | [Signal range](../../user/en/reference-tables.md#signal-range) | [Default](../../user/en/reference-tables.md#default) | [Unit](../../user/en/units.md) | [Rate](../../user/en/rates.md) | [Visibility](../../user/en/reference-tables.md#visibility) |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Recording file | [Editor](../../user/en/reference-tables.md) | WAV / MP3 name + folder | — | `Recordings/Recording.wav` | — | — | Always |
| File format | [Editor](../../user/en/reference-tables.md) | From filename / Float WAV / PCM WAV 16 bit / PCM WAV 24 bit / MP3 | — | From filename | — | — | Always |
| Recording level | [Editor](../../user/en/reference-tables.md) | Original level / Attenuate peaks | — | Original level | — | — | Inspector |
| Peak ceiling | [Editor](../../user/en/reference-tables.md) | −24 to 0 | — | −1 | dBFS | — | Inspector with peak attenuation |
| Recording status | [Editor](../../user/en/reference-tables.md) | Ready / Recording / Saved / Error | — | Ready | s | — | Always |
| Channels | [Editor](../../user/en/reference-tables.md) | Mono / Stereo | — | Stereo | — | — | Always |
| Overwrite | [Editor](../../user/en/reference-tables.md) | Off / On | — | Off | — | — | Always |
| Index digits | [Editor](../../user/en/reference-tables.md) | 1–12 | — | 4 | — | — | Inspector; disabled with Overwrite |
| Save recording as | [Editor](../../user/en/reference-tables.md) | Save dialog | — | Disabled | — | — | Inspector; completed take required |
| Audio In | [Audio](../../user/en/data-types.md#audio) | — | ±∞ | 0 | — | [Audio](../../user/en/rates.md#audio) | Always |
| Start | [Trigger](../../user/en/data-types.md#trigger) | Button | Trigger | — | — | [Trigger](../../user/en/rates.md#trigger) | Always |
| Stop | [Trigger](../../user/en/data-types.md#trigger) | Button | Trigger | — | — | [Trigger](../../user/en/rates.md#trigger) | Always |

## Outputs

| [Name](../../user/en/reference-tables.md#name) | [Data type](../../user/en/data-types.md) | [Range](../../user/en/reference-tables.md#range) | [Rate](../../user/en/rates.md) | [Channel](../../user/en/data-types.md#channels) |
| --- | --- | --- | --- | --- |
| — | — | — | — | — |

## Behavior

Start includes the triggering sample; Stop ends the take before that sample. Repeated Start triggers during recording are ignored. Stop takes precedence when both arrive together. The audio host must run. Stopping the host or removing the node finalizes the take.

WAV stores 32-bit floating-point audio at the host sample rate. Stereo preserves both channels; Mono averages left and right. Polyphonic voices are summed. Without Overwrite, the first take uses `Take.wav` directly. On the next collision, the existing file becomes `Take_0001.wav` and the new take uses `Take_0002.wav`. Once a numbered series exists, new takes continue above its highest index, even after restarting the recorder. Existing numbered files are never replaced. An active unnumbered take is moved only after its writer closes. Index digits specifies a minimum width: larger indices remain valid. Overwrite replaces the selected file on each new take.

A background thread writes a bounded queue. If the disk cannot keep up, recording stops with an error; accepted audio is finalized as a partial take. Status shows duration and the output path in its tooltip. File/open, queue-overflow, write and WAV size-limit errors are distinguished. A WAV take is limited to the standard WAV/RIFF size (approximately 4 GiB); MP3 uses the Windows media encoder on Windows and the bundled LAME encoder on Linux (128 kbit/s mono, 192 kbit/s stereo). Linux recordings include gapless delay/padding metadata; playback depends on the player. MP3 clips input to ±1 before encoding and includes codec delay/padding; use WAV for sample-accurate timing. Browse selects the output folder and file name in a save dialog. The adjacent text field also lets you edit the file name directly. Selecting a target does not create a file; recording starts via Start. Enter accepts the name and leaves the field. The extension selects the format; `.wav` is added when neither `.wav` nor `.mp3` is present. Older documents retain their stored target paths. WAV remains the default.

Save recording as exports a completed take in its recorded format without ending another take or altering the automatic recording target. It is disabled until recorded audio has been finalized. Changing recording target or format/channel settings closes the current take.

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

[Node index](index.md) · [Deutsch](../de/audio-recorder.md)

New recorders default to `Documents/EasyKnack/Recordings/Recording.wav` (the system Documents folder). Existing target paths are retained.
