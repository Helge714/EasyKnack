# Proposed Formula spectral access

Expose `spectrum.bins()` as a read-only view of the current FFT frame.
Indexing the view yields an owned `complex` value with two float fields,
`real` and `imag`. Initially use scalar arithmetic on those fields.
Channel selection belongs to the port or evaluation context.

The view borrows the frame for the current evaluation. Binding a local
name to a view should require an explicit view type or inference so its
read-only ownership remains clear. An owned `float[][]` buffer is a
separate allocation with an explicit copy if one is needed. See
[value types](FORMULA-VALUE-TYPES.md) for owned class and array layout.

Use the frame arrival signal `spectrum.newFrame()` for mixed audio-rate
and spectral processing. Define the valid index range, out-of-bounds
behavior and writable output ownership before implementing the API.
