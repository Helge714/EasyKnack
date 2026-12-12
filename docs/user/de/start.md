# Einstieg und Bedienung

## Installation und Deinstallation

Installiere mit `EasyKnack-Setup-<Version>-x64.exe`; `EasyKnack.exe` startet das Programm. Benötigt werden Windows x64 und ein externes x64-JDK 25 einschließlich `javac`. Zum Entfernen schließe EasyKnack und wähle **Einstellungen → Apps → Installierte Apps → EasyKnack → Deinstallieren**, oder starte das Setup erneut und wähle das Entfernen. Eine eigene Uninstall-EXE ist nicht nötig. Deine Dokumente und das separat installierte JDK bleiben erhalten.

Das Setup prüft Java vor dem Kopieren der Programmdateien. Fehlt ein kompatibles JDK, kannst du seinen Ordner auswählen oder ausdrücklich eine externe JDK-Installation starten. Abbrechen beendet das Setup; Java bleibt separat installiert.

Wähle **Datei → Neu**, stelle am **Audio Output** dein Ausgabegerät und eine niedrige Lautstärke ein und starte Audio. Der Anfangsgraph verbindet einen Oscillator mit dem Ausgang. Für Mikrofon oder externe Signale verwende Audio Input.

Füge Nodes über das Add-Menü hinzu. Ziehe vom Ausgang zum passenden Eingang; Warnungen erklären abgelehnte Verbindungen. Der Inspector zeigt die Einstellungen der Auswahl. **N** schaltet ihn um, **Strg+Umschalt+L** ordnet den aktuellen Graphen an. Menüs zeigen weitere Tastenkürzel. Ausblenden spart Platz, stoppt aber keine Berechnung.

Speichere als `.knack`. Beispiele öffnen ein neues Dokument; speichere eigene Varianten unter einem neuen Namen. Undo/Redo gilt für den geöffneten Graphen, Speichern für das gesamte Dokument. Kamerabewegungen allein machen ein Dokument nicht geändert. Nach einem Absturz bietet der nächste Start vorhandene Wiederherstellungskopien an; sie ersetzen kein regelmäßiges Speichern.

Klicke zum Schließen der Startübersicht neben den Dialog in den Graphen. Beim Start und unter **Datei → Neu** erscheint derselbe Graph mit Oszillator, Gain und Audio Output. Startübersicht und **Datei → Zuletzt geöffnet** verwenden dieselbe Projektliste. Angeheftete Projekte bleiben oben. Im Menü kannst du Einträge unter **Projekte verwalten** anheften, lösen oder aus der Liste entfernen. Bei gleichen Dateinamen zeigt EasyKnack zusätzlich den Ordner.

## Audio und Dateien

WASAPI verwendet Windows-Geräte; ASIO benötigt einen installierten passenden Treiber. Gerätestärke am WASAPI-Ausgang verändert den Windows-Endpunkt; Gain verändert das Signal im Graphen. Copy-Aufnahme von System-/Anwendungsaudio lässt den ursprünglichen Wiedergabeweg bestehen. Für ausschließlich bearbeiteten Ton leite die Quellanwendung über ein separat installiertes virtuelles Kabel zu EasyKnack und von dort zum physischen Ausgang.

Audiodateien und Plugins werden nicht in `.knack` eingebettet. Prüfe sie nach dem Weitergeben oder Verschieben. Bei Aussetzern prüfe Gerätestatus und Renderdiagnose. Für Fehlerberichte helfen **Hilfe → Über**, die Meldung und ein kleines Beispieldokument.

## Einstellungen und Hilfe

Öffne **Einstellungen → Programmeinstellungen** (**Strg+,**) und wähle links einen Bereich. Unter **Darstellung** werden Theme, Verbindungskrümmung und Eckenrundung für Nodes und die übrige GUI (einschließlich Menüs, Listen und Dialogen) sofort angezeigt. Die Radien verwenden logische Pixel (0–64 px). **Abbrechen** stellt Darstellung und Tastenkürzel wieder her.

Doppelklicke ein Tastenkürzel zum Bearbeiten. Die bisherige Kombination bleibt grau, bis du eine neue drückst. Enter oder Verlassen des Felds übernimmt sie; Escape bricht ab. Bestätige Konflikte, um eine Kombination zu übertragen; andere Belegungen bleiben erhalten. Systemkürzel wie Alt+F4 lassen sich nicht umbelegen. Speichern erhält Änderungen über Neustarts. Entfernen und Zurücksetzen bleiben verfügbar. Alt+M spiegelt Nodes; Alt+D öffnet ihre Dokumentation. Texteingabe und MIDI-Keyboard-Fokus haben Vorrang.

Unter **Audio/MIDI** wählst du DSP-Samplerate und Blockgröße. Speichern einer Änderung startet den Audiohost neu und setzt zuvor laufendes Audio fort. Kleinere Blöcke verringern die Latenz, lassen aber weniger Zeit für die Berechnung. Geräte und Treiber müssen das gewählte Format unterstützen.

Programmeinstellungen betreffen Sprache und Darstellung. Dokumenteneinstellungen betreffen unter anderem Steuerungsglättung, unbenutzte Gruppen und experimentelle Funktionen. Alte Dokumente mit experimentellen Nodes aktivieren die Freigabe automatisch, sofern kein ausdrückliches Aus gespeichert ist. Ausschalten bei vorhandenen experimentellen Nodes verlangt eine Warnungsbestätigung; vorhandene Nodes bleiben erhalten.

Die Dokuansicht speichert **Wie Anwendung / Deutsch / English** unabhängig von der Programmsprache. Node-Kontextmenü und Hilfe öffnen die passende Node-Referenz; Zurück/Vorwärts folgt lokalen Links. **Suchen / Strg+F** durchsucht die aktuelle Seite mit denselben Optionen wie der Text-/Codeeditor; **F3 / Umschalt+F3** wählt den nächsten/vorherigen markierten Treffer.

[Handbuch](index.md) · [Node-Verzeichnis](../../nodes/de/index.md) · [English](../en/start.md)

Standardordner für Projekte ist `Dokumente/EasyKnack/Projects`, für Aufnahmen `Dokumente/EasyKnack/Recordings`. Mitgelieferte Beispiele liegen bei der Installation. Eigene Varianten speicherst du unter Projects. Früher im Dokumenteordner angelegte Beispielkopien bleiben unangetastet.

Anordnen (**Strg+Umschalt+L**) berücksichtigt die grobe Anordnung und Zweigreihenfolge, rückt verbundene Nodes kompakt zusammen und bereinigt Überschneidungen. Platziere zusammengehörige Nodes vorher neben- oder übereinander; Signalfluss und Gruppenränder haben Vorrang. Undo stellt die vorherigen Positionen wieder her.

Für Feedback-Schleifen wähle **Horizontal spiegeln** im Node-Kontextmenü oder
aktiviere **Gespiegelt** im Inspektor. Eingänge liegen dann rechts und Ausgänge
links; Signalrichtung und Verarbeitung bleiben unverändert. Die Einstellung wird
im Dokument gespeichert und unterstützt Undo. Anordnen platziert gespiegelte
Ketten von rechts nach links.

Ein Spiegel-Symbol neben dem Titel kennzeichnet gespiegelte Nodes. Anordnen
berücksichtigt die tatsächlichen Portseiten: Verbindungen auf derselben Seite
wechseln in die nächste Zeile, gespiegelte Rückführungen können unter dem Hinweg
liegen. Ausrichtung und Signalverbindungen bleiben dabei unverändert.

## Plugins entfernen und fehlende Nodes

Unter **Einstellungen → Plugins** merkt der Papierkorb ein Plugin zum Löschen vor und graut seine Zeile aus. **Löschen zurücknehmen** in derselben Zeile behält das Plugin. **Abbrechen** verwirft noch nicht gespeicherte Markierungen. **Speichern** in den Einstellungen übernimmt sie und führt sie aus. Normales Dokumentspeichern und Autosave entfernen keine Plugins.

Plugins ohne Referenzen in allen offenen Dokumenten und deren Undo-/Redo-History werden sofort entfernt. Bei verwendeten Plugins kannst du das Löschen bestätigen: Nodes und Verbindungen bleiben als schreibgeschützte, stummgeschaltete Fehlerplatzhalter erhalten. Abbrechen führt zurück zu Plugins zum Zurücknehmen der Markierungen; unbenutzte Plugins wurden bereits entfernt.

Dieselben Platzhalter erscheinen beim Öffnen einer Datei mit fehlenden Plugins. Ihre Ausgänge werden ignoriert; folgende Eingänge verhalten sich wie unverbundene Eingänge. Werte, Verbindungen und der ursprüngliche Mutezustand bleiben gespeichert. Die erneute Installation des passenden Plugins stellt seine Nodes wieder her. Alte Dokumente ohne Abhängigkeitsangaben können nur den fehlenden Nodetyp statt des Pluginnamens nennen.

Aktivieren und Deaktivieren werden im Dialog vorgemerkt; **Abbrechen** verwirft sie. **Speichern** übernimmt sie ohne Neustart in allen offenen Fenstern. Deaktivieren behält das Plugin installiert, entfernt seine Add-Menüeinträge und zeigt seine Nodes als dieselben gesperrten, stummen Platzhalter. Aktivieren stellt sie wieder her; bereits geladener Code wird wiederverwendet. War das Plugin beim Start ausgeschlossen, ist zunächst ein Build oder Laden aus dem Cache nötig; der Fortschritt steht in der Liste. Der ausklappbare Bereich **Erweitert** unter der Pluginliste enthält den Quellcode-Neubau und die C++-Compilerkonfiguration; beides ist für normales Aktivieren unnötig.
