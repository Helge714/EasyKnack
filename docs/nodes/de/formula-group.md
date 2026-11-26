# Formelgruppe (Formula Group)

Unter macOS benötigt die native Optimierung Apples Command Line Tools oder Xcode.
Ohne nativen Compiler bleibt der Interpreter verfügbar. Compilerfehler enthalten
ein Protokoll; nach Installation der Werkzeuge die native Optimierung erneut starten.

## Übersicht

Berechnet eigene Formeln mit konfigurierbarer Gruppenschnittstelle.

## Eingänge

| [Bezeichnung](../../user/de/reference-tables.md#name) | [Datentyp](../../user/de/data-types.md) | [Reglerbereich](../../user/de/reference-tables.md#editor-range) | [Signalbereich](../../user/de/reference-tables.md#signal-range) | [Standardwert](../../user/de/reference-tables.md#default) | [Einheit](../../user/de/units.md) | [Rate](../../user/de/rates.md) | [Sichtbarkeit](../../user/de/reference-tables.md#visibility) |
| --- | --- | --- | --- | --- | --- | --- | --- |
| signal | [Wert](../../user/de/data-types.md#value) | ±∞ | ±∞ | 0 | — | [Auto](../../user/de/rates.md#auto) | Immer |
| Quelltext (Source) | [Editor](../../user/de/reference-tables.md) | Formeleditor | — | result = signal; | — | — | Inspektor |
| Rate | [Editor](../../user/de/reference-tables.md) | Auto, Audio, Control | — | Auto | — | — | Inspektor |
| Oversampling | [Editor](../../user/de/reference-tables.md) | Aus, 2×, 4×, 8× | — | Aus | — | — | Group-General |
| Live-Vorschau (Live preview) | [Editor](../../user/de/reference-tables.md) | Aus / An | — | An | — | — | Inspektor |
| Gruppenschnittstelle (Group IO) | [Editor](../../user/de/reference-tables.md) | Zahlen-, Trigger- und Bufferports | — | signal → result | — | — | Inspektor |

## Ausgänge

| [Bezeichnung](../../user/de/reference-tables.md#name) | [Datentyp](../../user/de/data-types.md) | [Wertebereich](../../user/de/reference-tables.md#range) | [Rate](../../user/de/rates.md) | [Kanal](../../user/de/data-types.md#channels) |
| --- | --- | --- | --- | --- |
| result | [Wert](../../user/de/data-types.md#value) | ±∞ | [Auto](../../user/de/rates.md#auto) | [Auto](../../user/de/data-types.md#channels) |

## Verhalten

Ein geometrisches Funktionssymbol im Titel unterscheidet sie von normalen Gruppen.

Group-IO legt Portbeschriftungen, Einheiten und stabile Codebezeichner fest. Die Anfangsschnittstelle ist signal → result. Für einen Buffer-Eingang **Buffer-Ressource** wählen; Ressourcen sind nur als Eingänge unterstützt.

Audio wertet pro Sample aus, Control pro Block; Auto wählt die zulässige Rate anhand der verwendeten Eingänge. Verwendete Audio-/Trigger-Eingänge dürfen durch eine unpassende Control-Einstellung nicht verloren gehen. In Spectral Groups laufen Formeln pro Bin/Frame.

Die [Formula-Sprachreferenz](../../user/de/formula-language.md) erklärt Syntax, state/final/const, Datentypen, Kontext, Buffer-Zugriffe, Funktionen und Schleifen. Der [Arbeitsablauf](../../user/de/formula-group.md) zeigt eine erste Formel.

### Oversampling

Unter **Group-General → Oversampling** lassen sich nichtlineare Audioformeln mit 2×, 4× oder 8× der Audio-Samplerate ausführen. Interpolations- und Antialiasfilter übernehmen die Ratenumsetzung vor und nach der Formel. Aus erhält die normale Ausführung. Auto wählt Audio; eine ausdrücklich gesetzte Control-Rate ist damit nicht kombinierbar. Spektrale Bin-Formeln unterstützen kein Oversampling.

`sampleRate`, `samplePosition`, `sampleIndex` und `blockSize` beziehen sich dann auf das hochgerechnete Signal. Die Zeit in Sekunden bleibt unverändert. Indizes, Länge, Schreibposition und Samplerate einer Buffer-Ressource bleiben in deren ursprünglichem Samplebereich. Persistenter Zustand wird mit der höheren Rate und getrennt pro Kanal und Stimme aktualisiert. Trigger werden einmal zum ursprünglichen Samplezeitpunkt ausgelöst; ausgehende Trigger werden auf dieses Sample zurückgeführt und nicht gefiltert.

Die Filterlatenz eines numerischen Eingangs bis zum Ausgang beträgt **64 Audio-Samples**, unabhängig vom Faktor. Bei Formeln, die Audio ohne numerischen Signalpfad erzeugen, beträgt die Ausgangsfilterlatenz **32 Samples**. Bei 48 kHz entspricht das etwa 1,33 ms beziehungsweise 0,67 ms. Parallele Pfade werden nicht automatisch angeglichen: Den trockenen Pfad entsprechend verzögern. Die Filter dämpfen Frequenzen nahe Nyquist. Eine Lautheitsnormierung findet nicht statt. Vorschau, native Optimierung, Bake und Export verwenden dieselben Filter. Sampleweises Feedback bleibt mit dieser zusätzlichen Filterverzögerung möglich.

### Editor

Vervollständigung erscheint beim Tippen von Bezeichnern oder mit Strg+Leertaste. Hover, Signaturhilfe und eingeblendete Argumentnamen erklären Funktionen. Strg+Linksklick springt zur eigenen Deklaration oder öffnet die eingebaute Funktion in der Sprachreferenz, in der unabhängig eingestellten Dokusprache. Enter und Format rücken Code ein; Aufrufe verwenden `name(...)`, Definitionen `name(...) {`.

Der Status unterscheidet Übernommen, Noch nicht übernommen und Ungültiger Entwurf vom Stand der nativen Optimierung. Live-Vorschau übernimmt gültige Änderungen nach einer kurzen Pause; sonst Apply verwenden. Ungültige Entwürfe lassen das letzte übernommene Programm weiterlaufen und zeigen ein kontrastierendes ! im Formula-Nodetitel; Hover zeigt den Fehler. Läuft die Editorvorbereitung noch im Hintergrund, erscheint eine Ladeanzeige.

## Mute

| [Mutable](../../user/de/muting.md) | [Eingang](../../user/de/reference-tables.md#input-output) | [Ausgang](../../user/de/reference-tables.md#input-output) |
| --- | --- | --- |
| Ja | Gewählter Gruppeneingang (Configured group input) | Gewählter Gruppenausgang (Configured group output) |

## Einfügen

| [Eingang](../../user/de/reference-tables.md#input-output) | [Ausgang](../../user/de/reference-tables.md#input-output) |
| --- | --- |
| Gewählter Gruppeneingang (Configured group input) | Gewählter Gruppenausgang (Configured group output) |

## Delayable

| [Sampleweises Feedback](../../user/de/reference-tables.md#feedback) |
| --- |
| Unterstützt |

[Node-Verzeichnis](index.md) · [English](../en/formula-group.md)
