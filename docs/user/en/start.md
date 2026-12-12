# Getting started

## Installation and removal

Use `EasyKnack-Setup-<version>-x64.exe` to install; `EasyKnack.exe` starts the application. Windows x64 and an external x64 JDK 25 including `javac` are required. To remove EasyKnack, close it and choose **Settings → Apps → Installed apps → EasyKnack → Uninstall**, or reopen the setup and choose removal. No separate uninstall EXE is needed. Your documents and separately installed JDK remain.

Setup checks Java before copying application files. If no compatible JDK is found, you can select its folder or explicitly start an external JDK installation. Cancelling stops setup; Java remains separately installed.

Choose **File → New**, select your device and a low volume on **Audio Output**, then start audio. Both startup and File → New use the same graph with Oscillator, Gain and Audio Output. Use Audio Input for a microphone or external signal.

Add nodes from the Add menu. Drag an output to a compatible input; warnings explain rejected connections. The Inspector shows the selection's settings. **N** toggles it; **Ctrl+Shift+L** arranges the current graph. Menus show other shortcuts. Hiding reduces clutter but does not stop processing.

Save as `.knack`. Examples open a new document; save your variations under a new name. Undo/Redo belongs to the open graph; saving covers the whole document. Camera movement alone does not mark it modified. After a crash, startup offers available recovery snapshots; they do not replace regular saving.

Click the graph outside the startup overlay to dismiss it. The startup overlay and **File → Recently opened** share the same project list. Pin projects to keep them at the top. Use **Manage projects** in the menu to pin, unpin, or remove an entry. Projects with identical file names show their folders.

## Audio and files

WASAPI uses Windows devices; ASIO requires a suitable installed driver. Device volume on a WASAPI output changes the Windows endpoint; Gain changes the graph signal. Copy capture of system/application audio preserves the original playback route. For processed-only sound, route the source through a separately installed virtual cable into EasyKnack, then to the physical output.

Audio files and plugins are not embedded in `.knack`. Check them after sharing or moving a document. For glitches, inspect device status and Render diagnostics. A useful bug report includes **Help → About**, the message and a small example document.

## Settings and help

Open **Settings → Preferences** (**Ctrl+,**). Select a category on the left. Under **Appearance**, theme, connection curvature, node rounding and GUI rounding (including menus, lists and dialogs) preview immediately. Corner radii use logical pixels (0–64 px). **Cancel** restores the previous appearance and shortcut bindings.

Double-click a shortcut to edit it. The previous chord stays grey until you press a new combination. Enter or leaving the field applies it; Escape cancels. Confirm conflicts to transfer a combination while preserving other bindings. System shortcuts such as Alt+F4 cannot be reassigned. Save retains changes across restarts. Remove and reset commands remain available. Alt+M mirrors nodes; Alt+D opens node documentation. Text entry and MIDI keyboard focus take priority.

Under **Audio/MIDI**, select the DSP sample rate and block size. Saving a change restarts the audio host and resumes previously running audio. Smaller blocks reduce latency but leave less time for processing. Devices and drivers must support the selected format.

Application preferences control language and appearance. Document settings include control interpolation, unused groups and experimental features. Legacy documents using experimental nodes enable the option automatically unless explicitly saved off. Disabling it while such nodes exist requires warning confirmation; existing nodes remain intact.

The documentation window remembers **Same as application / Deutsch / English** independently of application language. Node context menus and Help open the relevant node reference; Back/Forward follows local links. **Find / Ctrl+F** searches the current page with the same options as the text/code editor; **F3 / Shift+F3** selects the next/previous highlighted match.

[Manual](index.md) · [Node index](../../nodes/en/index.md) · [Deutsch](../de/start.md)

The default project folder is `Documents/EasyKnack/Projects`; recordings use `Documents/EasyKnack/Recordings`. Built-in examples are installed with EasyKnack. Save your own variations in Projects. Previously created example copies in Documents are left untouched.

Arrange (**Ctrl+Shift+L**) uses rough placement and branch order while compacting connected nodes and resolving overlaps. Place related nodes beside or above each other first; signal flow and group boundaries take priority. Undo restores the previous positions.

For feedback layouts, choose **Mirror horizontally** in a node's context menu or
enable **Mirrored** in the Inspector. Inputs then face right and outputs left;
signal direction and processing stay unchanged. The setting is saved with the
document and supports Undo. Arrange follows mirrored chains from right to left.

A reflection symbol beside the title marks mirrored nodes. Arrange uses the
actual port sides: same-side connections turn into the next row, and mirrored
feedback paths can return below the forward path. It preserves node orientation
and never changes the signal connections.

## Plugin removal and unavailable nodes

In **Settings → Plugins**, the trash action marks a plugin for removal and greys its row. Use **Undo deletion** in the same row to keep it. Uncommitted marks are discarded with **Cancel**. **Save** in Settings commits and finalizes them. Ordinary document Save and autosave do not remove plugins.

Plugins unused by every open document and its retained Undo/Redo history are removed immediately. For referenced plugins, confirm deletion to keep their nodes and connections as locked, muted error placeholders. Cancel returns to Plugins so you can undo those marks; unused plugins have already been removed.

The same placeholders appear when opening a document with missing plugins. Their outputs are ignored; downstream inputs use their unconnected behavior. Values, connections and the original mute state remain saved. Reinstall the matching plugin to restore its nodes. Older documents without dependency metadata can show only the missing node type, rather than a plugin name.

Enable and disable are staged in the dialog; **Cancel** discards them. **Save** applies them without restart in all open workspaces. Disabling keeps the plugin installed, hides its Add-menu entries and turns its nodes into the same locked, muted placeholders. Enable restores them; previously loaded code is reused. A plugin excluded at startup may need a build or cache load first, whose progress appears in the list. The collapsible **Advanced** section below the plugin list contains source rebuild and C++ compiler configuration; neither is needed for routine activation.
