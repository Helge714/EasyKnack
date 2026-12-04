# Impulsrauschen (Impulse Noise)

## Übersicht

Erzeugt dünn verteilte bipolare Ein-Sample-Impulse mit unabhängigen Zufallspositionen oder Velvet-Intervallen.

## Eingänge

| [Bezeichnung](../../user/de/reference-tables.md#name) | [Datentyp](../../user/de/data-types.md) | [Reglerbereich](../../user/de/reference-tables.md#editor-range) | [Signalbereich](../../user/de/reference-tables.md#signal-range) | [Standardwert](../../user/de/reference-tables.md#default) | [Einheit](../../user/de/units.md) | [Rate](../../user/de/rates.md) | [Sichtbarkeit](../../user/de/reference-tables.md#visibility) |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Dichte (Density) | [Wert](../../user/de/data-types.md#value) | 0–Samplerate | 0–Samplerate, begrenzt; nicht endlich → 0 | 1000 | Impulse/s (Hz) | [Audio / Control](../../user/de/rates.md) | Immer |
| Startwert (Seed) | [Wert](../../user/de/data-types.md#value) | −1–16 777 215 | −1–16 777 215, abgerundet und begrenzt | −1 | — | [Control](../../user/de/rates.md#control) | Immer |
| Verteilung | [Editor](../../user/de/reference-tables.md) | Unabhängig / Velvet | — | Unabhängig | — | — | Immer |

## Ausgänge

| [Bezeichnung](../../user/de/reference-tables.md#name) | [Datentyp](../../user/de/data-types.md) | [Wertebereich](../../user/de/reference-tables.md#range) | [Rate](../../user/de/rates.md) | [Kanal](../../user/de/data-types.md#channels) |
| --- | --- | --- | --- | --- |
| Audioausgang | [Audio](../../user/de/data-types.md#audio) | −1, 0, +1 | [Audio](../../user/de/rates.md#audio) | [Auto](../../user/de/data-types.md#channels) |
| Trigger | [Trigger](../../user/de/data-types.md#trigger) | Ein Ereignis je Impuls, auch bei aufeinanderfolgenden Samples | [Event](../../user/de/rates.md#trigger) | Auto |

## Verhalten

Unabhängig prüft jedes Sample mit der Wahrscheinlichkeit Dichte / Samplerate; das Vorzeichen jedes Impulses wird unabhängig gewählt. Die Anzahl schwankt, Häufungen sind möglich. Velvet wählt je Intervall genau ein Sample und ein unabhängiges Vorzeichen. Die Intervalllänge beträgt Samplerate / Dichte; ein gebrochener Rest verteilt die Rundung auf wechselnde ganzzahlige Längen. Dichteänderungen gelten ab dem nächsten Intervall; Null stoppt sofort und verwirft das offene Intervall. Extrem lange Intervalle sind auf eine Billion Samples begrenzt.

Die Impulsbreite beträgt immer ein Sample. Bei Dichte = Samplerate ist jedes Sample ±1. Der Trigger-Ereignisstrom markiert jedes nichtnullige Sample, auch unmittelbar aufeinanderfolgende Impulse. Pegel und Impulsform lassen sich nachgeschaltet verändern; Dichte ist weder eine spektrale Farbe noch eine Lautheitsnormalisierung.

Seed −1 verwendet die Identität des logischen Nodes, gemeinsam für Kanal- und Instanzkopien. Explizite Seeds reproduzieren die Folge; Kontext-Seeds ermöglichen unabhängige Kopien. Ein neuer Seed oder eine andere Verteilung startet Zufallsfolge und Intervall neu. Mute schaltet beide Ausgänge stumm. Unterstützt Instance Groups und Quellexport; ein neuer Audiohost wird benötigt.

## Mute

| [Mutable](../../user/de/muting.md) | [Eingang](../../user/de/reference-tables.md#input-output) | [Ausgang](../../user/de/reference-tables.md#input-output) |
| --- | --- | --- |
| Ja | — | — |

## Einfügen

| [Eingang](../../user/de/reference-tables.md#input-output) | [Ausgang](../../user/de/reference-tables.md#input-output) |
| --- | --- |
| — | — |

## Delayable

| [Sampleweises Feedback](../../user/de/reference-tables.md#feedback) |
| --- |
| Unterstützt |

[Node-Verzeichnis](index.md) · [English](../en/impulse-noise.md)
