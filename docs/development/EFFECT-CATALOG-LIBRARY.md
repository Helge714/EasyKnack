# Effect catalog group library

`scripts/BuildEffectCatalogLibrary.java` builds a separate importable document from an authored Test_Setup_2 document and additional catalog examples. It runs in package `com.vin.easyknack.ui` to use the same group-copy, Formula, normalization and layout services as the application. It is an offline authoring helper, not a startup task or an additional bundled learning example.

Compile it with the current application/dependency classpath, then run `com.vin.easyknack.ui.BuildEffectCatalogLibrary <source.knack> <output.knack> [audio-host.exe]`. Source and output must differ. The source hash is checked before/after generation. Generated documents belong in `target/effect-catalog-library/` or a user-selected destination, not Git.

The library contains 24 main examples and their embedded dependencies/editor templates. Copying allocates new group/node identities, preserves the authored source and excludes the source root graph, recorded measurements and audio-file sources. Unused groups are explicitly retained so opening/saving the library does not discard its contents. All groups receive normal application layout and a codec round-trip check. Each main example is connected to a seeded noise source and output for Java graph compilation; optionally the real test-mode host accepts each encoded graph. This is structural/protocol validation, not a listening test or proof of acoustic equivalence to every cited paper.

## Variants that must remain distinct

- 19a Standard Magnitude Blur uses the new Standard selector, linear bin neighborhoods and destination phases. 19b retains the authored logarithmic Gaussian/noise example. The node's octave width is a radius: b covers f * 2^(-b) through f * 2^b. Gaussian's radius spans three standard deviations. Maximum is a neighborhood maximum, not a convolution. Power normalization is optional and does not imply perceptual loudness matching.
- 22a preserves the authored phase/magnitude variation group. Its phase branch multiplies the incoming phase by a bin/frame random value and blends with the original phase. 22b generates independent uniform phases in [-pi, pi) per bin/frame while retaining magnitude; it uses a 256-sample Hann FFT. These are different transformations.
- 32a analyzes partials and the residual before processing/recombination. 32b applies Residual Model directly to the whole input spectrum; it is an envelope-shaped noise effect, not sinusoidal/residual separation.
- The original granulation group retains its controller and Count behavior. The native Granulator remains a separate available node with automatic voices.
- New spectral gate is an instantaneous hard threshold in raw FFT magnitude, without attack/release. Contrast uses an explicit fixed reference (512 for the example's 2048-sample Hann FFT), not an automatically measured per-frame maximum or power normalization.
- The mathematical triangular wavefolder is not a Lockhart circuit emulation. New waveshapers default to native-rate execution; Formula oversampling can be selected explicitly for an anti-aliasing comparison.
- Position modulation is exposed with an external modulator; it is not silently relabeled as a calibrated aperture-jitter model.

## Scope

Existing native effects/generators are not wrapped merely to duplicate their menus. Missing PCM bit operations, a live Buffer Capture, full phase-continuous Spectral Freeze, exact-K random selection/permutation and autonomous stochastic Spectrum generation are not represented by placeholder groups. The Blue/Violet noise distinction remains a separate pending correction. The library is a usable partial realization of the catalog, not a claim that all 35 entries are already implemented.
