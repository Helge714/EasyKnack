# Groups and group settings

Select nodes and create a group. Open it to edit; Input and Output connect its inner graph to the public interface. A definition can be reused: structural edits affect its instances, while their parameter values remain individual.

## Settings

| Area | Meaning |
| --- | --- |
| General | Name, node kind/title color and Add menu category control presentation and discovery. |
| Insertion | Choose the input and output used when inserting into an existing connection. |
| Mute bypass | Choose the input and output to connect while muted. |
| IO | Create, name, order, connect and remove inputs/outputs; choose type, rate and units for the internal target. |
| Visibility | A public input can show only an editor; its internal port and wiring remain. |
| Editors | None, Slider, Checkbox, Button, Combobox or Copy Editor. Checkboxes supply 0/1; buttons emit triggers. |
| Slider | Minimum/maximum, default, integer mode, bar/button style, allowed units and default unit. Empty bounds allow unbounded values. |
| Combobox | Document template with labels and numeric values, plus default selection. Manage templates in Editors. |
| Special groups | Instance: Maximum and mix; Spectral: skip empty bins and parallel processing; Formula: processing rate and code identifiers. See their chapters. |

Dragging a connection onto a boundary node creates a port quickly. Then check type, rate, editor and routing. Allowed units must include the default unit. A connected input takes priority over its manual value.

A group output passes the incoming number through unchanged. Its unit defaults to the connected source unit when known. Set the label in Group Settings, and place a **Unit Converter** before the output if you want to change the number.

## Copy Editor

Copy Editor inherits a suitable inner editor's type, bounds and units. Public editors of nested groups can also be sources. For supported editors without their own socket, explicitly select the controlled target. Coupled originals appear disabled; a target cannot be controlled by several public editors at once. Not every custom editor supports copying. Interface changes may remove unusable bindings; check your wiring afterwards.

## Management and sharing

**Document settings → Manage groups** lists definitions, direct uses and locations. Only unused definitions outside the open navigation path can be deleted; Undo restores them. An Instance Group's Count does not multiply its usage count. Keeping unused groups is a separate save option.

Import copies selected definitions, dependencies and editor templates without a live link to the source. **Ungroup** unpacks an ordinary instance; special groups retain their execution context and cannot be unpacked this way.

Ungroup preserves input values and connections. Redundant generated unit adapters are removed; real conversions and adapters needed for control behavior remain. Authored Unit Converter nodes are retained.

**Bake** compiles locally while keeping the graph editable. Internal processing changes can require recompilation; Bake does not guarantee a speedup. Its local binary cache is not embedded in the document. Group export writes a source plugin; installation compiles it. Coupled standalone scalar sliders, vector editors, checkboxes, choices and trigger buttons remain usable after export, including ordinary nested groups. Editing an outer scalar or vector control does not invalidate its Bake. Coupled numeric/vector settings can also address supported processors inside compiled Instance, Spectral and Partial Groups, including nested Instance Groups. Custom processors must declare an addressable parameter contract; unsupported bindings produce an error. Test the interface before sharing; external media remain external files.

### Manage plugins

**Plugins → Manage Plugins …** opens the Plugins page in Preferences. Use the checkbox on each plugin row to enable or disable it, or the trash icon to delete it after confirmation. Installation, rebuilding and C++ compiler configuration are available on this page. These actions are saved immediately and take effect at the next startup. Deleting removes the installed source files; already loaded cached code remains available to the running application.

To update an exported group interface, export the group again and install the new package. Rebuilding plugins compiles the installed source files; it does not regenerate their interfaces from a group.

[Manual](index.md) · [Node index](../../nodes/en/index.md) · [Deutsch](../de/groups.md)

<a id="arrange-the-current-graph"></a>
<a id="manage-document-groups"></a>

Click a plugin row to select it; Up/Down moves the selection. The checkbox and trash icon operate independently. Installation and rebuilding show a temporary row with the current stage and an animated background. Its Stop button cancels the build and leaves installed plugin sources unchanged. Once final publication has started, that short step completes before returning.

### Missing plugins and version warnings

Documents save the IDs and versions of used plugins, without embedding their code. Opening warns if a plugin is missing or has a different version. **Open anyway** retains missing nodes as placeholders with their settings and connections; they cannot process audio until the plugin is available again. Older files may only identify an unknown node type. Save a copy when inspecting an incompatible document. Different plugin versions are not assumed compatible.

EasyKnack also warns for a different major product version, or a different minor version during 0.x development. This does not bypass unreadable or unsupported file formats.

New ordinary groups appear under **Routing**. Group-General selects their Add-menu category independently of the title color; export retains that category. Plugin authors can also define their own categories in Java. Vector editors retain their XYZ controls and units after export. To update an older exported package, export and install it again; rebuilding its existing sources does not add missing editor definitions.

Compiled groups preserve automatic input rates. For continuous spatial motion, connect an Audio-rate Vector signal or use an interpolated unconnected Vector editor. An explicitly selected Control rate still supplies one value per block. Older exported plugins need re-export and reinstallation to acquire corrected rate metadata; rebuilding old generated sources does not regenerate it.
