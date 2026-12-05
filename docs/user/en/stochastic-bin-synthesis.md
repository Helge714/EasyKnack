# Stochastic bin synthesis

The group library includes **34 Stochastic Bin Synthesis**. No input signal is needed: an FFT of silence provides only frame timing; a Spectral Group creates new complex coefficients and the IFFT overlaps windowed frames.

| Input | Meaning | Default |
| --- | --- | --- |
| count | Active positive bins K, floored and capped to available bins; zero is silent | 32 |
| minimum / maximum | Frequency bounds in Hz; reversed bounds are sorted | 20 / 20000 |
| seed | Reproducible selection, phases and amplitudes | 0 |
| amplitudeVariation | Amplitude variation v: uniform multiplier in [1−v, 1] | 0 |

Each frame selects exactly K distinct positive bins within the bounds, excluding DC and Nyquist. Selection uses a randomly shifted affine permutation with a coprime stride; every bin has the same inclusion probability. Subsets are correlated and not all K-element subsets are equally likely. A randomly chosen non-coprime stride falls back to one. This is a defined stochastic variant, rather than independent Bernoulli selection or a fully random permutation.

Each active bin receives a new uniform phase between −π and π. Magnitude is 512 / sqrt(K), optionally multiplied by the random amplitude factor. This approximately maintains energy across K; amplitude variation reduces it. There is no peak or perceptual loudness normalization. Empty frequency intervals produce silence. Unconnected controls use group defaults.

The synchronous FFT uses 2048 samples, Hann and 75% overlap: at 48 kHz, bin spacing is 23.4375 Hz and hop time is 10.67 ms. Size and overlap can be changed inside the group; selection follows the actual bin grid. Magnitude scaling remains fixed at 512 and can be adjusted in the internal Formula for calibrated comparisons. There is no inter-frame persistence; changing phases and occupancy can cause audible modulation and spectral broadening. Consequently the overlapped audio spectrum is not limited to K ideal spectral lines.

[Manual](index.md) · [Deutsch](../de/stochastic-bin-synthesis.md)
