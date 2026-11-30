# Plugin node categories and editors

A plugin uses the same `BasicNode` definition API as built-in nodes. `NodeKind`
sets the title color; the menu category is independent.

For a built-in category:

```java
@RegisterNode(id="example.receiver", title="Receiver",
    category=NodeCategory.ROUTING, kind=NodeKind.AUDIO)
```

For a plugin-defined category:

```java
@RegisterNode(id="example.processor", title="Processor",
    categoryPath="My DSP", kind=NodeKind.AUDIO)
```

A nonblank `categoryPath` overrides `category`. Category names must have nonblank
segments; built-in names and stable IDs resolve to the current interface language.
Custom categories retain their supplied names. Multiple nodes can use the same
category. Built-in category order remains unchanged; custom categories follow the
catalog's ordering for additional categories.

A Vector input needs a `VectorEditor` in its `addInput` definition to display XYZ
controls. Group export preserves its units and defaults. Unconfigured legacy Vector
ports inherit a compatible internal editor; an explicit None selection is retained.
Previously exported packages contain their old Java definitions. Export and install
them again to acquire corrected editor metadata; Rebuild only compiles existing
plugin sources and intentionally preserves manual source edits.
