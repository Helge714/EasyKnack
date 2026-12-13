# Proposed Formula value types

Use the same member syntax for built-in and user-defined value types.
Fields expose stored values, such as `bin.real`. Methods use parentheses,
such as `bin.magnitude()`. Built-in contexts and spectral views can use
this syntax with host-provided behavior.

- `class` declares a type with value semantics, fields, and methods. Use
  C++-style `public:` and `private:` sections, with private access by
  default. A method can read its instance's private fields. Apply access
  checks to nested type names as well as fields and methods.
- Allow nested value types with finite layout. Reject layouts that
  contain themselves directly or indirectly. Keep heap allocation,
  inheritance, and dynamic dispatch outside the initial design.
- Arrays may contain any type with an owned, fixed layout, including
  classes. Allow any rank within compiler and storage limits. Require
  compile-time extents and check rank, extent multiplication, and total
  storage before execution. Define runtime bounds behavior consistently
  across execution paths. Array construction in Formula reserves storage
  during configuration; initialization must follow local or `state`
  lifetime semantics without allocating on the audio thread.
- Separate owned values from borrowed host views. A spectral port view
  has evaluation-scoped lifetime and retains its port's shape and access
  rules. A complex bin read yields an owned two-float value.

Implement finite layouts and equivalent interpreter and native
execution first. Build on that for class members and arrays of values,
then migrate built-in APIs to the shared member model. Preserve existing
Formula source behavior through aliases or a language-version migration.
Apply the Formula editor rules in AGENTS.md as each syntax feature lands.

See [spectral access](FORMULA-SPECTRAL-ACCESS.md) for the frame contract.
