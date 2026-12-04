# Granulator

## Übersicht

Erzeugt überlagerte, gefensterte Grains aus einer Buffer-Ressource.

## Eingänge

| [Bezeichnung](../../user/de/reference-tables.md#name) | [Datentyp](../../user/de/data-types.md) | [Reglerbereich](../../user/de/reference-tables.md#editor-range) | [Signalbereich](../../user/de/reference-tables.md#signal-range) | [Standardwert](../../user/de/reference-tables.md#default) | [Einheit](../../user/de/units.md) | [Rate](../../user/de/rates.md) | [Sichtbarkeit](../../user/de/reference-tables.md#visibility) |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Buffer | [Buffer-Ressource](../../user/de/data-types.md#buffer) | — | Buffer | — | — | [Control](../../user/de/rates.md#control) | Immer |
| Position | [Wert](../../user/de/data-types.md#value) | 0–1 | 0–1 | 0.5 | — | [Auto](../../user/de/rates.md#auto) | Immer |
| Positionsstreuung (Position spread) | [Wert](../../user/de/data-types.md#value) | 0–1 | 0–1 | 1 | — | [Auto](../../user/de/rates.md#auto) | Immer |
| Grainlänge (Grain duration) | [Wert](../../user/de/data-types.md#value) | 0.1–10000 ms | 0.001–10000 ms | 50 ms | [ms](../../user/de/units.md), [s](../../user/de/units.md), [smp](../../user/de/units.md) | [Auto](../../user/de/rates.md#auto) | Immer |
| Längenstreuung (Duration variation) | [Wert](../../user/de/data-types.md#value) | 0–1 | 0–1 | 0 | — | [Auto](../../user/de/rates.md#auto) | Immer |
| Dichte (Density) | [Wert](../../user/de/data-types.md#value) | 0–1000 Hz | 0–sampleRate/2 Hz | 40 Hz | [Hz](../../user/de/units.md), [kHz](../../user/de/units.md) | [Auto](../../user/de/rates.md#auto) | Immer |
| Geschwindigkeit (Speed) | [Wert](../../user/de/data-types.md#value) | ±8 | ±8 | 1 | — | [Auto](../../user/de/rates.md#auto) | Immer |
| Zeitstreuung (Timing randomness) | [Wert](../../user/de/data-types.md#value) | 0–1 | 0–1 | 0 | — | [Auto](../../user/de/rates.md#auto) | Immer |
| Seed | [Wert](../../user/de/data-types.md#value) | -1–16777215 | -1–16777215 | -1 | — | [Control](../../user/de/rates.md#control) | Immer |
| Hüllkurve (Envelope) | [Editor](../../user/de/reference-tables.md) | Hann / Dreieck | — | Hann | — | — | Inspektor |
| Überlagerung normieren (Normalize overlap) | [Editor](../../user/de/reference-tables.md) | Aus / An | — | An | — | — | Inspektor |

## Ausgänge

| [Bezeichnung](../../user/de/reference-tables.md#name) | [Datentyp](../../user/de/data-types.md) | [Wertebereich](../../user/de/reference-tables.md#range) | [Rate](../../user/de/rates.md) | [Kanal](../../user/de/data-types.md#channels) |
| --- | --- | --- | --- | --- |
| Audioausgang (Audio Out) | [Audio](../../user/de/data-types.md#audio) | ±∞ | [Audio](../../user/de/rates.md#audio) | [Auto](../../user/de/data-types.md#channels) |

## Verhalten

Dateibuffer werden zirkulär gelesen. Position 0–1 bezeichnet Anfang bis Ende; Positionsstreuung ist die Breite eines gleichverteilten Bereichs um diese Position, an 0 und 1 beschnitten. Aufnahmebuffer verwenden den verfügbaren Bereich zwischen ältestem Sample und Schreibkopf. Dieser Bereich wird für die gewählte Grainlänge und Geschwindigkeit so eingeschränkt, dass das Grain weder ungeschriebene noch inzwischen überschriebene Samples benötigt. Ist kein sicherer Bereich verfügbar, entfällt der Start.

Grainlänge, Geschwindigkeit, Position und Hüllkurve werden beim Start festgelegt. Die Länge wird gleichverteilt aus `Grainlänge × (1 ± Längenstreuung)` gewählt und auf mindestens 3 Samples und höchstens 20 s begrenzt. Geschwindigkeit 1 spielt normal, negative Werte rückwärts und 0 hält einen Samplewert. Dateibuffer berücksichtigen unterschiedliche Sample-Raten.

Dichte legt die gewünschte Gesamtzahl der Starts pro Sekunde fest. Zeitstreuung 0 erzeugt regelmäßige Abstände; 1 streut die Abstände annähernd zwischen 0 und dem Doppelten des regulären Abstands (Minimum: 5 %). Bei Dichte 0 enden laufende Grains ohne neue Starts. Die aktive Stimmenzahl ergibt sich automatisch aus Grainlänge und Dichte, ohne einstellbares Stimmenlimit. Eine technische Schutzgrenze von 32768 gleichzeitigen Grains überspringt zusätzliche Starts, ohne laufende Grains abzuschneiden.

Hann und Dreieck beginnen und enden bei 0. Ohne Normierung werden die Grains addiert. Die optionale Überlagerungsnormierung teilt die Summe durch `sqrt(max(1, Σ w²))`, wobei `w` die aktuellen Hüllkurvengewichte bezeichnet. Sie garantiert weder einen Peak-Grenzwert noch gleiche wahrgenommene Lautheit.

Seed -1 verwendet die Node-Identität; gleiche explizite Seeds und Steuersignale ergeben dieselbe Zufallsfolge. Beide Stereokanäle teilen Startzeiten und Zufallsentscheidungen, behalten aber ihre eigenen Audiodaten. Ein Seed- oder Bufferwechsel verwirft laufende Grains und startet die Folge neu. Für unabhängige Instanzen kann Instance Index den Seed steuern. Die vorhandene Granulationsgruppe bleibt unverändert.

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
| Nicht unterstützt |

[Node-Index](index.md) · [English](../en/granulator.md)
