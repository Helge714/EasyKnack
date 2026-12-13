# Proposed Formula spectral access

Expose complex bins initially as a read-only, two-dimensional float view
of the current FFT frame. Use `spectrum.bins()[bin][component]` with
component 0 for real and 1 for imaginary. The component axis has length
two. Channel selection belongs to the port or evaluation context.

The view borrows the frame for the current evaluation. Binding a local
name to a view should require an explicit view type or inference so its
read-only ownership remains clear. An owned `float[][]` buffer is a
separate allocation with an explicit copy if one is needed. A future
complex value type can build on the same bin access without changing the
component layout.

Use the frame arrival signal `spectrum.newFrame()` for mixed audio-rate
and spectral processing. Define the valid index range, out-of-bounds
behavior and writable output ownership before implementing the API.
