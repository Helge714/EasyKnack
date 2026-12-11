# MIDI und Steuerung

Verbinde **MIDI Input** mit passenden MIDI-Nodes. **MIDI Note** liefert musikalische Steuerwerte; **MIDI CC** liest Controller. MIDI-Nachrichten lassen sich nicht direkt als Audio oder Frequenz interpretieren. Verwende Graph-Nodes, wenn Ereignisse samplegenau in der Verarbeitung benötigt werden.

## MIDI Learn

Öffne am Editor **MIDI Driver → Learn MIDI** und bewege den Controller. Slider lernen CC; andere unterstützte Editoren können Note On lernen. Die Lernbewegung weist nur zu. Gerät, MIDI-Kanal und Controller-/Notennummer werden im Dokument gespeichert.

Slider bilden CC 0–127 auf ihren Zielbereich ab. Comboboxen wählen per CC einen Eintrag oder schalten pro Note On weiter. Checkboxen schalten beziehungsweise halten per Note und verwenden bei CC einen Schwellwert. Trigger feuern bei Note On oder aufsteigender CC-Schwellwertüberschreitung. Note On mit Velocity 0 gilt als Note Off.

**Configure MIDI driver** bietet Zielbereich, Umkehrung, logarithmisches Mapping für positive Bereiche und **Pickup**. Pickup wartet auf das Erreichen/Kreuzen des aktuellen Softwarewertes. Mappingwerte verwenden die angezeigte gespeicherte Parametereinheit. Eine Graphverbindung hat Vorrang vor dem Editor; nach dem Trennen wird MIDI mit einer neuen Nachricht wieder aktiv. Gekoppelte Gruppeneditoren erlauben keinen konkurrierenden Treiber.

## OSC-Eingangsmonitor und Zuordnung

Öffne **Ansicht → OSC-Eingangsmonitor…**. Wähle den UDP-Empfangsport (Vorgabe 9000)
und **Monitor starten**. Standardmäßig empfängt EasyKnack nur vom eigenen Rechner
(`127.0.0.1`). Für einen Controller auf einem anderen Gerät aktiviere
**Aus Netzwerk empfangen** und sende an die IP-Adresse des EasyKnack-Rechners.

Die linke Liste zeigt je Sender, OSC-Adresse und Argument eine Zeile. Neue Werte
aktualisieren diese Zeile; die Aktivitätsmarkierung leuchtet kurz auf. Der Filter
sucht in Adressen und Sender-IP-Adressen. Nach Auswahl siehst du den aktuellen Wert,
beobachtetes Minimum/Maximum und die Nachrichtenanzahl. Die Übersicht hält bis zu
512 Argumentzeilen; bei weiteren Adressen entfällt die älteste Zeile.

Wähle links ein numerisches Argument, rechts einen Zielparameter und dann
**Eingang zuordnen…**. Alternativ öffnet das Kontextmenü eines Reglers unter **OSC**
den Monitor mit vorausgewähltem Ziel. Mit **Manuell zuordnen / bearbeiten…** kannst
du eine Adresse ohne aktiven Sender eingeben oder eine vorhandene Zuordnung ändern.
Die Argumentzählung beginnt bei 1. Ein XY-Pad kann so zwei verschiedene Ziele steuern.
Der Senderfilter verwendet die IP-Adresse, nicht den wechselnden UDP-Quellport;
ein leeres Filterfeld akzeptiert jeden Sender.

Im Zuordnungsdialog sind Eingangs- und Zielbereich getrennt. Beispielsweise wird
`/pad/xy`, Argument 2, von −1…1 auf 20…20000 Hz abgebildet. Werte außerhalb des
Eingangsbereichs werden begrenzt. Für positive Zielbereiche ist logarithmisches
Mapping möglich, außerdem Umkehrung und Pickup. **Beobachtetes Minimum / Maximum
übernehmen** kalibriert den Eingangsbereich ausdrücklich; es ändert ihn nicht automatisch.
**Eingangswert direkt übernehmen** umgeht Bereichsumrechnung und Pickup, etwa für
bereits in Hz gesendete Frequenzen. Die Grenzen des Zielparameters gelten weiterhin.
Auswahlfelder verwenden normierte Werte oder bei direkter Übernahme einen Index ab 0.
Schalter und Trigger verwenden einen Schwellwert im normierten Eingangsbereich;
Trigger feuern auf steigenden Flanken, Schalter können alternativ auf diesen Flanken umschalten.

Erst **Zuordnung übernehmen** speichert die Einstellungen. Dies spielt keinen alten
Monitorwert ab. Pro Ziel gibt es einen Treiber; eine OSC-Zuordnung ersetzt dort eine
MIDI-Zuordnung und umgekehrt. Ein Signal am verbundenen Eingang hat Vorrang.
Zuordnungen werden mit dem Dokument gespeichert und beim Öffnen wieder aktiviert.
**Zuordnung aktiv** schaltet eine Zuordnung aus oder ein; das Stoppen/Schließen des
Monitors stoppt nur die Beobachtung. Aktive Zuordnungen empfangen weiter, bis das
Dokument geschlossen oder die Zuordnung deaktiviert/entfernt wird.

Unterstützt werden exakte Adressen, numerische und boolesche Steuerwerte über UDP
sowie sofort auszuführende OSC-Bundles. Text und Blobs werden zur Diagnose angezeigt,
aber nicht auf Parameter abgebildet. Zeitgeplante Bundles, Adressmuster, Arrays und
unbekannte Argumenttypen werden verworfen. Die Statuszeile meldet Bindefehler und
die Anzahl verworfener Pakete/Ereignisse. Netzwerkempfang und Warteschlange sind
begrenzt; diese Parametersteuerung ist nicht samplegenau. Es gibt keinen OSC-Rückkanal.

## Glättung

Dokumenteneinstellungen bieten gepufferte Interpolation, Kantenrundung oder adaptive Übergänge. Pufferung glättet mit zusätzlicher Steuerlatenz; adaptive Übergänge benötigen keinen Lookahead. Ein MIDI- oder OSC-Treiber kann Dokumentstandard, eigene Werte oder Aus verwenden. Diskrete Auswahlen, Counts und Seeds wechseln direkt. Für Änderungen pro Sample braucht der Signalweg Audio-Rate.

Zuordnung und Mappingänderungen sind undo-fähig; eingehende MIDI-/OSC-Werte erzeugen keine Undo-Einträge, werden aber als Parameterwerte mitgespeichert.

[Handbuch](index.md) · [Node-Verzeichnis](../../nodes/de/index.md) · [English](../en/midi.md)
