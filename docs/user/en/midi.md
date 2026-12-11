# MIDI and control

Connect **MIDI Input** to suitable MIDI nodes. **MIDI Note** supplies musical controls; **MIDI CC** reads controllers. MIDI messages are not directly audio or frequency values. Use graph nodes when events need sample-accurate processing.

## MIDI Learn

Open an editor's **MIDI Driver → Learn MIDI** and move the controller. Sliders learn CC; other supported editors can learn Note On. The learning gesture only assigns. Device, MIDI channel and controller/note number are saved in the document.

Sliders map CC 0–127 to their target range. Choices select by CC or advance per Note On. Checkboxes toggle or hold by note and use a threshold for CC. Triggers fire on Note On or an upward CC threshold crossing. Note On with velocity 0 is Note Off.

**Configure MIDI driver** offers target range, reversal, logarithmic mapping for positive ranges and **Pickup**. Pickup waits until hardware reaches/crosses the current software value. Mapping endpoints use the indicated stored parameter unit. A graph connection overrides the editor; after disconnecting, MIDI resumes with a new message. Coupled group editors do not accept a competing driver.

## OSC input monitor and mapping

Open **View → OSC input monitor…**, choose the UDP receive port (9000 by default),
then **Start monitor**. The default receives from this computer only (`127.0.0.1`).
For a controller on another device, enable **Receive from network** and send to the
IP address of the computer running EasyKnack.

The left list keeps one row per sender, OSC address and argument, updating its value
in place with a brief activity marker. Filter by address or sender IP. Select a row
to see its current value, observed minimum/maximum and message count. The inventory
holds up to 512 argument rows, evicting its oldest row when a new one exceeds the limit.

Select a numeric argument on the left and a target parameter on the right, then
**Map selected input…**. An editor's **OSC** context menu can open the monitor with
that target selected. **Manual mapping / edit…** also works without a sender and
edits an existing assignment. Arguments are numbered from 1. Map an XY pad's two
arguments to separate targets. Sender filters use IP addresses, not transient UDP
source ports; leave the filter empty to accept any sender.

Input and target ranges are separate: for example, map `/pad/xy`, argument 2, from
−1…1 to 20…20000 Hz. Input values are clamped to the input range. Positive target
ranges support logarithmic mapping, with reversal and pickup also available.
**Use observed minimum / maximum** explicitly calibrates the input range; observation
never changes it automatically. **Use incoming value directly** bypasses range
mapping and pickup, useful for frequencies already sent in Hz. Target limits still
apply. Choices use normalized values or a zero-based index in direct mode.
Toggles and triggers use a threshold in the normalized input range; triggers fire
on rising edges, and toggles can optionally switch on those edges.

**Apply mapping** saves the settings without replaying an old monitor value. There
is one driver per target: assigning OSC replaces MIDI there and vice versa. A graph
connection takes priority. Assignments are saved with the document and resume when
it opens. **Mapping enabled** disables/enables an assignment; stopping or closing
the monitor only stops observation. Enabled mappings keep receiving until their
document closes or they are disabled/removed.

Supported: exact addresses, numeric and boolean control values over UDP, and
immediate OSC bundles. Text and blobs are displayed for diagnosis, not mapped.
Scheduled bundles, address patterns, arrays and unknown argument types are not
supported. Status reports binding errors and rejected packets/dropped events.
Network processing and queues are bounded; parameter updates are not sample-accurate.
There is no OSC feedback/output channel.

## Interpolation

Document settings offer buffered interpolation, edge rounding or adaptive transitions. Buffering smooths with extra control latency; adaptive transitions need no lookahead. An individual driver can use Document default, custom settings or Off. Discrete choices, counts and seeds switch directly. Per-sample changes require Audio rate in the signal path.

Assignment and mapping edits support Undo; incoming MIDI/OSC values do not create Undo entries but are saved as parameter values.

[Manual](index.md) · [Node index](../../nodes/en/index.md) · [Deutsch](../de/midi.md)
