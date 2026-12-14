# Proposed Formula value types

Use the same member syntax for built-in and user-defined value types.
Fields expose stored values, such as `bin.real`. Methods use parentheses,
such as `bin.magnitude()`. Built-in contexts and spectral views can use
this syntax with host-provided behavior.

- `class` declares a type with value semantics, fields, and methods. Put
  access modifiers on each declaration, as in `private float level = 0;`.
  Default to private access. Methods can access private members of their
  class. Apply access checks to nested type names as well.
- `public readonly` allows reads from outside the class and writes inside
  it. `final` fields are set at initialization and then remain fixed for
  that instance. `const` keeps its existing meaning of a compile-time
  constant. Defer const-qualified object bindings and methods until the
  language has a concrete need for them.
- Declare `static` fields outside methods. Plain `static` stores one
  field per owning instance and makes it accessible to that instance's
  methods. Initialize it once per instance. At Formula scope the owner
  is the processing instance for one voice and audio channel.
  `static final` makes the field read-only after initialization.
  Sharing across global definitions requires a separate design.
- Use explicit scopes for wider sharing: `static<formula>` per Formula
  node, `static<channel>` per audio channel within that node, and
  `static<voice>` per voice within that node. Use the same angle-bracket
  syntax in `synch<formula> { ... }` to protect accesses at that scope.
  Scope names are language keywords in these positions. Generics are
  outside the planned Formula model. A full C++ mode would be separate.
- Declare optional hooks as `void beginBlock<formula>()` and
  `void endBlock<formula>()`, or `void beginSample<formula>()` and
  `void endSample<formula>()`. The angle brackets select the execution
  scope. The empty parentheses are the hook's parameter list. With
  hooks, declare the regular entry as `void main()`.
- Block hooks run once per DSP block and selected scope. In Audio-rate
  execution, sample hooks run once per sample and selected scope. Begin
  runs before any participating invocation of main and End runs after
  all of them. A shared sample hook requires a sample boundary across
  those invocations, including when the host would otherwise process
  voices or channels in whole blocks. In Control-rate execution use
  block hooks. Preserve the existing schedule for formulas without
  sample hooks.
- Run Begin hooks from widest to narrowest: global, formula, channel,
  voice, instance. Run End hooks in reverse. Order peers by channel index
  or stable voice ID. Where synchronized writes are order-sensitive,
  schedule the participating invocations in a stable logical order.
- `static<global>` fields belong to named classes declared at document
  scope. Class names are unique in the document. Field names are scoped
  to the class. `import Meter;` makes the class available to a Formula
  and `Meter.peak` accesses its field. Imports share the class's state
  within the running document. Global classes may also declare scoped
  fields, such as a channel field shared by all importing nodes on that
  channel.
- An unindexed scoped field uses the current channel or voice when it
  is unambiguous. Use an explicit index such as `Meter.peak[1]` to select
  a different channel or to access a channel field from a broader hook.
  Apply checked array access rules. In main, expose the current audio
  channel and voice as read-only context values.
- A narrower invocation may write a broader field when visibility and
  mutability allow it. Protect concurrent accesses to the same slot
  with synchronization covering every participant. Exclusive hooks may
  write directly when scheduling already guarantees exclusive access.
- On a global class edit, validate direct and transitive dependents.
  Report errors on affected nodes and at their source locations. Keep
  the last valid implementation running and activate the replacement
  class and its dependents together at a block boundary.
- Treat the Formula body as an implicit entry function. Compile-time
  constants may appear in lexical scopes, including inside the entry
  function and methods. They must use compile-time inputs.
- Access modifiers apply to members. A `final` field is fixed per object
  after initialization. A `final` local is fixed for that invocation.
  Declare `state` only inside a method or the explicit or implicit entry
  function. A `state` declaration is one persistent slot per declaration
  and owning object, visible only in its lexical scope. All calls on that
  object share the slot. The initializer
  sets its initial value once. A persistent Formula object retains its
  method state across evaluations, while a newly initialized object
  starts with fresh state. Entry-function state belongs to the Formula
  processing instance. Each voice and audio channel has its own state.
- Resolve types, access, definite assignment, finite layouts and memory
  budgets before activating a program. Define safe behavior for runtime
  data such as dynamic array indices. Keep the last working program
  active until validation and preparation of the replacement succeed.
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
