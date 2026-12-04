# Complementary noise after Ablinger

Import `Ablinger_Rauschen.knack` using Groups → Import groups. Both main groups and their dependencies are included. The library root is intentionally empty and retains unused groups.

- **29 Ablinger - Complementary White Noise** generates one seeded white signal and divides it between twelve outputs.
- **29 Ablinger - Complementary Band Splitter** applies the same partition to your own Audio input.

`referenceHz` defaults to 440 Hz, corresponding to output A. Outputs are A, ASharp, B, C, CSharp, D, DSharp, E, F, FSharp, G and GSharp. Each contains the semitone-wide bands of that pitch class across octaves. Sharp denotes the raised semitone; output B is German H. `reference-out` is the full-band IFFT with matching timing: summing all twelve outputs at unity gain reconstructs it to floating-point precision. Do not normalize the bands independently if you want to retain this property. Band powers can differ, especially at the upper frequency limit.

The splitter uses one shared synchronous FFT: 16384 samples, Hann window and 75% overlap. Frequency bands follow the FFT-bin grid; low bands can therefore contain very few bins. Increase the inner FFT size for finer boundaries, at the cost of latency and CPU. DC is assigned to A and Nyquist is assigned by the same pitch-class rule. Existing recording/test documents are not modified by importing the library.

This realizes the complementary spectral partition from [Ablinger’s WEISS / WEISSLICH 27d](https://ablinger.mur.at/docs/ww27.pdf), not the room acoustics of the original twelve-speaker installation.

[Manual index](index.md) · [Deutsch](../de/ablinger-noise.md)
