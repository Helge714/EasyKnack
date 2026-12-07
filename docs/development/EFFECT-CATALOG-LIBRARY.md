# Effect catalog group library

`scripts/BuildEffectCatalogLibrary.java` builds a separate importable document from an authored Test_Setup_2 document and additional catalog examples. It runs in package `com.vin.easyknack.ui` to use the same group-copy, Formula, normalization and layout services as the application. It is an offline authoring helper, not a startup task or an additional bundled learning example.

Compile it with the current application/dependency classpath, then run `com.vin.easyknack.ui.BuildEffectCatalogLibrary <source.knack> <output.knack> [audio-host.exe]`. Source and output must differ; an existing output is never overwritten. The source hash is checked before/after generation. Generated documents belong in `target/effect-catalog-library/` or a user-selected destination, not Git.

The full library contains 30 main examples and their embedded dependencies/editor templates. Copying allocates new group/node identities, preserves the authored source and excludes the source root graph, recorded measurements and audio-file sources. Unused groups are explicitly retained so opening/saving the library does not discard its contents. All groups receive normal application layout and a codec round-trip check. Each main example is connected to a seeded noise source and output for Java graph compilation; optionally the real test-mode host accepts each encoded graph. This is structural/protocol validation, not a listening test or proof of acoustic equivalence to every cited paper.

## Variants that must remain distinct

- 19a Standard Magnitude Blur uses the new Standard selector, linear bin neighborhoods and destination phases. 19b retains the authored logarithmic Gaussian/noise example. The node's octave width is a radius: b covers f * 2^(-b) through f * 2^b. Gaussian's radius spans three standard deviations. Maximum is a neighborhood maximum, not a convolution. Power normalization is optional and does not imply perceptual loudness matching.
- 22a preserves the authored phase/magnitude variation group. Its phase branch multiplies the incoming phase by a bin/frame random value and blends with the original phase. 22b generates independent uniform phases in [-pi, pi) per bin/frame while retaining magnitude; it uses a 256-sample Hann FFT. These are different transformations.
- 32a analyzes partials and the residual before processing/recombination. 32b applies Residual Model directly to the whole input spectrum; it is an envelope-shaped noise effect, not sinusoidal/residual separation.
- The original granulation group retains its controller and Count behavior. The native Granulator remains a separate available node with automatic voices.
- New spectral gate is an instantaneous hard threshold in raw FFT magnitude, without attack/release. Contrast uses an explicit fixed reference (512 for the example's 2048-sample Hann FFT), not an automatically measured per-frame maximum or power normalization.
- The mathematical triangular wavefolder is not a Lockhart circuit emulation. New waveshapers default to native-rate execution; Formula oversampling can be selected explicitly for an anti-aliasing comparison.
- Position modulation is exposed with an external modulator; it is not silently relabeled as a calibrated aperture-jitter model.

## Scope

Existing native effects/generators are not wrapped merely to duplicate their menus. A live Buffer Capture, full phase-continuous Spectral Freeze, fully random exact-K selection/permutation of existing bins are not represented by placeholder groups. Blue/Violet are available as native Noise colors. Impulse Noise provides Independent and Velvet modes as one native generator. The library is a usable partial realization of the catalog, not a claim that all 35 entries are already implemented.

## Ablinger complementary noise (29)

`BuildEffectCatalogLibrary --ablinger <new-output.knack> [audio-host.exe]` builds only the two reusable Ablinger groups and their dependencies, without reading an authored test setup. The splitter accepts audio and produces twelve pitch-class outputs plus a full-band IFFT reference. The generator feeds the splitter from one seeded white source. Each bin is assigned to exactly one nearest equal-tempered semitone class relative to referenceHz (default A=440 Hz); DC belongs to A. All masks preserve phase. The default 16384-sample synchronous Hann FFT uses 75% overlap. Band boundaries are quantized to FFT bins; increase the inner FFT size for narrower low-frequency bands. No per-band level normalization is applied.

`scripts/TestAblingerCatalog.java` compiles the saved library into native regression graphs: each band must be audible and finite, and the sum of all twelve bands must match the aligned reference within 1e-5 peak error. Compile it alongside the authoring helper using the application/test dependency classpath. Run `TestAblingerCatalog <library.knack> <generated-test.cpp>`, then compile that C++ file with the same includes/Loris source as other native graph regressions. This is a reconstruction test, not a reconstruction of the physical twelve-speaker installation.

## Stochastic bin synthesis (34)

`BuildEffectCatalogLibrary --stochastic <new-output.knack> [audio-host.exe]` builds the autonomous group from a silent FFT clock, Spectral Group with exact-K affine bin selection and IFFT. `--append-stochastic <existing-library.knack> <new-output.knack> [audio-host.exe]` copies its dependencies to fresh IDs and preserves the existing library root, assets, templates and layouts. Existing output files are never overwritten. The full catalog build also includes this group.

Selection is a randomly shifted coprime affine permutation (non-coprime candidate stride falls back to 1); per-bin marginals are uniform, but subsets are correlated rather than uniformly sampled from all K-subsets. DC/Nyquist are excluded. Frame phases are independent uniform; amplitudes optionally vary. Default FFT 2048/Hann/75%; no inter-frame persistence. See the bilingual user reference for level and time/frequency limitations.

Compile `scripts/TestStochasticCatalog.java` alongside the authoring helper. Run it with the saved library and an output C++ path, then compile that source like `TestAblingerCatalog`: the real native graph checks K=0/1/7/32/saturated, frequency limits, phases changing per frame, deterministic seeded audio and nonzero output without audio input.


## Digital artifacts (07A and 08)

Use `--append-digital-artifacts <existing-library.knack> <new-output.knack> [audio-host.exe]` to add both groups to a copy of the library.

- **07A Sampling Jitter** reads a short live buffer with linear interpolation and a fixed three-sample baseline delay. Depth is the peak offset in samples (0–2). Periodic Hz = 0 draws one seeded uniform offset per sample. Positive values select a sinusoidal offset. Use depth zero as the aligned measurement reference. Formula buffer positions currently have float metadata precision, so use short runs for fractional-sample measurements.
- **08 PCM Bit Flipping** rounds and saturates to signed 16-bit PCM, applies a two's-complement XOR mask per sample with the selected probability, and divides by 32768. Mask zero selects the single bit numbered 0–15. Nonzero masks select all set bits. Probability zero leaves the PCM quantization active and serves as its reference.

## Spectral scrambling (20)

Use `--append-scramble <existing-library.knack> <new-output.knack> [audio-host.exe]` to add or replace group 20 in a copy of the library. Existing uses of the old group in the library prevent replacement. The group uses a synchronous 2048-point Hann FFT at 75% overlap.

The local source selection follows [SuperCollider PV_BinScramble](https://doc.sccode.org/Classes/PV_BinScramble.html): width is a fraction of the number of interior positive bins, and wipe specifies the proportion of destination bins that draw a local source. Source bins can be reused or omitted. Complex coefficients retain the source phase. A width of 0.01 limits the displacement to 10 bins with the default FFT. DC, Nyquist and bins outside the minimumHz/maximumHz band remain unchanged.

EasyKnack ranks affected destinations with a seeded affine ordering. Seed changes the mapping, and varyByFrame selects a fixed mapping or fresh local draws per frame. SuperCollider uses a trigger and a different destination ordering.
