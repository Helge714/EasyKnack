# Formula Group – Formeln

Erstelle eine Formula Group und definiere ihre Ports in Group-IO. Verwende die dortigen Code-Bezeichner im Editor. Die anfänglichen numerischen Ports heißen `signal` und `result`:

```c
result = clamp(signal * 2, -1, 1);
```

Weise jedem numerischen Ausgang auf jedem Ausführungspfad einen Wert zu. Trigger-Eingänge sind boolesch; ein wahrer Trigger-Ausgang erzeugt ein Ereignis und startet bei jeder Auswertung wieder falsch.

Lokale Variablen gelten nur für eine Auswertung. Dauerhafte Werte stehen als `state` vor den übrigen Anweisungen. Mit einem zusätzlichen Eingang `frequency` in Hz und Audio-Rate:

```c
state double phase = 0;
result = sin(tau * phase);
phase += frequency / sampleRate;
phase -= floor(phase);
```

Auto, Audio oder Control bestimmen die Auswertungsrate. Die eigene [Sprachreferenz](formula-language.md) erklärt Syntax, state/final/const, Datentypen, Funktionen, Schleifen und Buffer-Zugriffe. Vervollständigung und Hover-Hilfe zeigen verfügbare Funktionen und Kontextwerte. Digital Noise ist eine Alternative für zeitlich wechselnde Zufallssteuerung.

Buffer-Eingänge erlauben indizierte Reads und Metadaten; ein Audioeingang besitzt keine beliebig abrufbare Vergangenheit. **Live** übernimmt gültigen Code nach einer kurzen Pause; sonst **Apply** verwenden. Ungültiger Code zeigt Diagnosen. Gespeichert werden Code und Anfangszustände, nicht der laufende DSP-Zustand.

[Handbuch](index.md) · [Node-Verzeichnis](../../nodes/de/index.md) · [English](../en/formula-group.md)

### Oversampling

Unter **Group-General → Oversampling** lassen sich nichtlineare Audioformeln mit 2×, 4× oder 8× der Audio-Samplerate ausführen. Interpolations- und Antialiasfilter übernehmen die Ratenumsetzung vor und nach der Formel. Aus erhält die normale Ausführung. Auto wählt Audio; eine ausdrücklich gesetzte Control-Rate ist damit nicht kombinierbar. Spektrale Bin-Formeln unterstützen kein Oversampling.

`sampleRate`, `samplePosition`, `sampleIndex` und `blockSize` beziehen sich dann auf das hochgerechnete Signal. Die Zeit in Sekunden bleibt unverändert. Indizes, Länge, Schreibposition und Samplerate einer Buffer-Ressource bleiben in deren ursprünglichem Samplebereich. Persistenter Zustand wird mit der höheren Rate und getrennt pro Kanal und Stimme aktualisiert. Trigger werden einmal zum ursprünglichen Samplezeitpunkt ausgelöst; ausgehende Trigger werden auf dieses Sample zurückgeführt und nicht gefiltert.

Die Filterlatenz eines numerischen Eingangs bis zum Ausgang beträgt **64 Audio-Samples**, unabhängig vom Faktor. Bei Formeln, die Audio ohne numerischen Signalpfad erzeugen, beträgt die Ausgangsfilterlatenz **32 Samples**. Bei 48 kHz entspricht das etwa 1,33 ms beziehungsweise 0,67 ms. Parallele Pfade werden nicht automatisch angeglichen: Den trockenen Pfad entsprechend verzögern. Die Filter dämpfen Frequenzen nahe Nyquist. Eine Lautheitsnormierung findet nicht statt. Vorschau, native Optimierung, Bake und Export verwenden dieselben Filter. Sampleweises Feedback bleibt mit dieser zusätzlichen Filterverzögerung möglich.
