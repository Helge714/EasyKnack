# MIDI and control

Connect **MIDI Input** to suitable MIDI nodes. **MIDI Note** supplies musical controls; **MIDI CC** reads controllers. MIDI messages are not directly audio or frequency values. Use graph nodes when events need sample-accurate processing.

## Add and manage drivers

Open a control's **Driver → Add Driver…** menu. Once assigned, **Driver** offers **Manage Driver…**, **Activate Driver** or **Deactivate Driver**, and **Delete Driver**. Each target has one driver. The dialog's **Active** checkbox and context menu change the same saved state.

Use **Copy Driver** and **Paste Driver** to transfer the complete assignment to a compatible control. Paste replaces an existing assignment and supports Undo.

MIDI and OSC share a form: connection, mapping and smoothing. **Save** applies the draft; **Cancel** discards it. Saving does not replay a previous input value. Assignments and activation persist in the document. A connected graph input takes priority; after disconnecting, a new message is required. Coupled group editors do not accept a competing driver.

## MIDI Learn

Select **MIDI**, then choose the device, message type, channel and CC/note number. Alternatively, **Learn MIDI** fills these fields when you move a controller or press a note. Save the detected source afterwards. Learning alone does not change the assignment. Note On with velocity 0 means Note Off; numeric note assignments use velocity.

## OSC input monitor and mapping

Select **OSC** and set the UDP receive port (9000 by default). The default receives from this computer only (`127.0.0.1`). For a controller on another device, enable **Receive from network** and send to the IP address of the computer running EasyKnack.

The address field accepts manual input. Its arrow lists received commands with sender and age. The dialog listens on the selected port. Select the argument, numbered from 1. Two assignments can map an XY pad's arguments to separate targets. The optional sender filter uses the IP address, not the transient UDP source port. An empty filter accepts any sender.

Discovery retains at most **256 commands**, identified by receive endpoint, sender and OSC address. A command disappears from the list after **five minutes without a new message**. At capacity, the least recently received command is evicted. Saved assignments and text currently entered remain intact and resume when new messages arrive. The discovery list is not saved in documents.

Open **View → OSC input monitor…** to observe independently of a target. Choose port and network reception, then start the monitor. Each argument shows its latest value, age, observed minimum/maximum and message count. Filter by address or sender. There is no list of assigned sliders. Stopping or closing the monitor only releases its receiver; active drivers continue receiving.

Supported: exact addresses, numeric and boolean control values over UDP, and immediate OSC bundles. Text and blobs are displayed for diagnosis, not mapped. Scheduled bundles, address patterns, arrays and unknown argument types are not supported. Status reports binding errors and rejected packets/dropped events. Network processing and queues are bounded; parameter updates are not sample-accurate. There is no OSC feedback/output channel.

## Mapping

For numeric controls, **From min / From max** describe the input range and **To min / To max** the output range in the stored parameter unit. For example, map OSC −1…1 to 20…20000 Hz. MIDI starts with 0…127, which can also be adjusted. Use **Clamp min** and **Clamp max** to limit the mapped result at either numeric output boundary. An unchecked boundary allows extrapolation. Both limits are enabled by default. Descending output endpoints reverse direction. Positive output ranges support logarithmic mapping. **Direct value** bypasses range conversion and pickup; target limits still apply.

**Pickup** prevents jumps: the input takes over only when its mapped value reaches or crosses the current software value. After a manual edit, pickup waits for takeover again.

Discrete controls use dedicated behavior:

- **Combo box:** distribute the input range equally across choices, assign an exact input value to each choice, or advance on a rising edge. Exact assignments retain stable choice IDs when entries are reordered. Unmatched values leave the selection unchanged.
- **Checkbox/toggle:** follow the input as a gate, or toggle on a rising edge.
- **Button/trigger:** fire once on a rising edge.

Edges use an on threshold and a lower off threshold, both in input units. Another trigger requires the input to fall to or below the off threshold first. This avoids repeated triggering from values fluctuating near the on threshold.

## Interpolation

Continuous controls initially **Use document defaults**. Clear that checkbox to reveal custom settings: buffered interpolation with a buffer duration, adaptive transitions with an initial/restart duration and inactivity threshold, or Off. Edge smoothing has its own duration in milliseconds; 0 disables it. Buffering adds control latency; adaptive transitions need no lookahead. Discrete choices, counts and seeds switch immediately without smoothing. Per-sample changes require Audio rate in the signal path.

Assignment, activation and mapping edits support Undo; incoming MIDI/OSC values do not create Undo entries but are saved as parameter values.

[Manual](index.md) · [Node index](../../nodes/en/index.md) · [Deutsch](../de/midi.md)

**Driver value display rate** under **General** sets how often live control values refresh in the editor. The audio host consumes directly routable numeric MIDI and OSC values in arrival order. Smoothing still controls the transitions inside the host.
