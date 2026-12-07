# Analysis and measurement

| Question | Signal path |
| --- | --- |
| What is the time waveform? | Audio → Oscilloscope |
| What are Peak and RMS? | Audio → Level Detector |
| Which frequencies are present? | Audio → FFT → Analysis Viewer |
| Which spectral properties change? | FFT → Spectral Features → Value Viewer |
| What is the periodicity? | FFT → Autocorrelation → Analysis Viewer |
| Which partials are tracked? | Partial Analysis → Partial Group |

Level Detector does not measure LUFS. Autocorrelation is not a reconstructible spectrum. Peak, RMS, amplitude, power and dB are different quantities. Mix channel mode averages Left/Right; opposite-phase content can cancel. FFT resolution follows the window, not plot size.

## Inspection and export

Double-click to enlarge a viewer. **Freeze** holds the display, not audio. Click for measurement cursors A/B; Shift+click places B. Wheel zooms horizontally, Shift+wheel vertically, middle-drag pans. The context menu resets the view or cursors.

Export offers CSV and images from a captured snapshot. CSV contains measurement values rather than screen-reduced lines; choose decimal point/comma for your destination. Units follow display mode without implicit dB/power conversion. Reception timestamps are not sample-accurate acquisition times. Record sample rate, FFT window and mode when comparing results.

## Finite measurements

**Value Average** averages numbers; **Analysis Average** spectra or autocorrelation. Start triggers a finite measurement window, Finished marks completion, and the result stays held. Spectral averaging uses power rather than averaging arbitrary phases. **Measurement Recorder** collects series for export. Node references explain the individual measurement modes and limits.

[Manual](index.md) · [Node index](../../nodes/en/index.md) · [Deutsch](../de/analysis.md)


## Offline measurement

Choose an offline option under **Settings → Audio/MIDI → Render mode**.
**Discard audio** runs the graph without hardware output or Audio Recorder files.
**Use Audio Recorders** lets the existing recorders write files using their usual
start and stop triggers. Hardware inputs are silent and hardware MIDI is
unavailable offline. Changing the mode restarts the audio host. Start and stop
processing as usual.

The offline audio sample clock runs as fast as the graph and any file output
allow. Measurement duration is still counted in audio samples. Timed and
frame-counted measurements therefore keep the same duration in audio time.
FFT frames run synchronously offline. For irregularity of the mean power
spectrum, connect **FFT → Analysis Average → Spectral Features** and read the output
after averaging completes.
