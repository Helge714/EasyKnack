# MIDI und Steuerung

Verbinde **MIDI Input** mit passenden MIDI-Nodes. **MIDI Note** liefert musikalische Steuerwerte; **MIDI CC** liest Controller. MIDI-Nachrichten lassen sich nicht direkt als Audio oder Frequenz interpretieren. Verwende Graph-Nodes, wenn Ereignisse samplegenau in der Verarbeitung benötigt werden.

## Driver hinzufügen und verwalten

Öffne am Bedienelement **Driver → Add Driver…**. Besteht schon eine Zuordnung, bietet **Driver** die Einträge **Manage Driver…**, **Activate Driver** beziehungsweise **Deactivate Driver** und **Delete Driver**. Pro Ziel gibt es einen Driver. Die Checkbox **Aktiv** im Dialog und das Kontextmenü ändern denselben gespeicherten Zustand.

Mit **Copy Driver** und **Paste Driver** überträgst du die ganze Zuordnung auf ein kompatibles Bedienelement. Einfügen ersetzt eine vorhandene Zuordnung und lässt sich rückgängig machen.

MIDI und OSC verwenden dasselbe Formular: Verbindung, Mapping und Glättung. Erst **Speichern** übernimmt Änderungen; **Abbrechen** verwirft den Entwurf. Das Speichern spielt keinen alten Eingangswert ab. Zuordnungen und ihr Aktivzustand bleiben im Dokument gespeichert. Ein Signal am verbundenen Eingang hat Vorrang; nach dem Trennen wirkt erst eine neue Nachricht. Gekoppelte Gruppeneditoren erlauben keinen konkurrierenden Driver.

## MIDI Learn

Wähle als Quelle **MIDI**, dann Gerät, Nachrichtentyp, Kanal und CC- oder Notennummer. Alternativ füllt **MIDI anlernen** diese Felder beim Bewegen eines Controllers oder Drücken einer Taste. Speichere anschließend die erkannte Quelle. Anlernen allein verändert die Zuordnung nicht. Note On mit Velocity 0 gilt als Note Off; für numerische Note-Zuordnungen wird die Velocity verwendet.

## OSC-Eingangsmonitor und Zuordnung

Wähle als Quelle **OSC** und stelle den UDP-Empfangsport ein (Vorgabe 9000). Standardmäßig empfängt EasyKnack vom eigenen Rechner (`127.0.0.1`). Für einen Controller auf einem anderen Gerät aktiviere **Aus dem Netzwerk empfangen** und sende an die IP-Adresse des EasyKnack-Rechners.

Das Adressfeld lässt sich frei bearbeiten. Der Pfeil daneben zeigt bereits empfangene Befehle mit Sender und Empfangsalter. Der Dialog hört auf dem ausgewählten Port mit. Wähle das gewünschte Argument; die Zählung beginnt bei 1. Ein XY-Pad kann so über zwei Zuordnungen zwei Ziele steuern. Der optionale Senderfilter verwendet die IP-Adresse, nicht den wechselnden UDP-Quellport. Ein leeres Filterfeld akzeptiert jeden Sender.

Die Erkennung hält höchstens **256 Befehle** je Kombination aus Empfangsport/-adresse, Sender und OSC-Adresse. Nach **fünf Minuten ohne neue Nachricht** entfällt ein Befehl aus der Auswahl. Bei Platzmangel entfällt der am längsten nicht empfangene Befehl. Gespeicherte oder gerade eingetragene Adressen bleiben davon unberührt und funktionieren wieder, sobald neue Nachrichten eintreffen. Die Erkennungsliste wird nicht im Dokument gespeichert.

Unter **Ansicht → OSC-Eingangsmonitor…** kannst du unabhängig von einem Ziel beobachten. Stelle Port und Netzwerkempfang ein und starte den Monitor. Er zeigt je Argument den letzten Wert, Empfangsalter, beobachtetes Minimum/Maximum und Nachrichtenanzahl. Der Filter sucht in Adressen und Sendern. Es gibt keine Liste verwendender Slider. Stoppen oder Schließen des Monitors beendet nur dessen Empfang; aktive Driver empfangen weiter.

Unterstützt werden exakte Adressen, numerische und boolesche Steuerwerte über UDP sowie sofort auszuführende OSC-Bundles. Text und Blobs werden zur Diagnose angezeigt, aber nicht auf Parameter abgebildet. Zeitgeplante Bundles, Adressmuster, Arrays und unbekannte Argumenttypen werden verworfen. Die Statuszeile meldet Bindefehler und verworfene Pakete/Ereignisse. Netzwerkempfang und Warteschlange sind begrenzt; diese Parametersteuerung ist nicht samplegenau. Es gibt keinen OSC-Rückkanal.

## Mapping

Bei numerischen Reglern beschreibt **From min / From max** den Eingangsbereich, **To min / To max** den Zielbereich in der gespeicherten Parametereinheit. Beispielsweise wird OSC −1…1 auf 20…20000 Hz abgebildet. MIDI verwendet zunächst 0…127; auch dieser Bereich ist einstellbar. Mit **Min begrenzen** und **Max begrenzen** am Ausgang wählst du unabhängig, ob Werte außerhalb des Eingangsbereichs über die jeweilige Zielgrenze hinausgerechnet werden. Standardmäßig sind beide Grenzen aktiv. Vertauschte Zielgrenzen kehren die Richtung um. Positive Zielbereiche unterstützen logarithmische Abbildung. **Wert direkt verwenden** umgeht Bereichsumrechnung und Pickup; die Grenzen des Zielparameters gelten weiterhin.

**Pickup** verhindert Sprünge: Der Eingang übernimmt erst, wenn sein abgebildeter Wert den aktuellen Softwarewert erreicht oder kreuzt. Nach einer manuellen Änderung wartet Pickup erneut auf die Übernahme.

Für diskrete Bedienelemente gibt es passende Verfahren:

- **Combobox:** Eingangsbereich gleichmäßig auf Einträge verteilen, jedem Eintrag einen exakten Eingangswert zuordnen oder bei steigender Flanke zum nächsten Eintrag wechseln. Exakte Zuordnungen bleiben an der Eintrags-ID hängen, auch wenn sich die Reihenfolge ändert. Unbekannte Werte ändern die Auswahl nicht.
- **Checkbox/Schalter:** Dem Eingang folgen (Gate) oder bei steigender Flanke umschalten.
- **Button/Trigger:** Einmal bei steigender Flanke auslösen.

Flanken verwenden eine Ein- und eine niedrigere Ausschaltschwelle in Eingangseinheiten. Ein weiterer Impuls wird erst möglich, nachdem der Eingang wieder auf oder unter die Ausschaltschwelle gefallen ist. Das verhindert mehrfaches Auslösen durch Schwankungen nahe der Einschaltschwelle.

## Glättung

Kontinuierliche Regler verwenden zunächst **Dokumentvorgaben verwenden**. Deaktiviere die Checkbox, um eigene Einstellungen einzublenden: gepufferte Interpolation mit Pufferdauer, adaptive Übergänge mit Übergangsdauer nach einer Pause und Pausenschwelle oder Aus. Zusätzlich lässt sich die Kantenrundung in Millisekunden einstellen; 0 deaktiviert sie. Pufferung erzeugt zusätzliche Steuerlatenz, adaptive Übergänge benötigen keinen Lookahead. Diskrete Auswahlen, Counts und Seeds wechseln direkt ohne Glättung. Für Änderungen pro Sample braucht der Signalweg Audio-Rate.

Zuordnung, Aktivierung und Mappingänderungen sind undo-fähig; eingehende MIDI-/OSC-Werte erzeugen keine Undo-Einträge, werden aber als Parameterwerte mitgespeichert.

[Handbuch](index.md) · [Node-Verzeichnis](../../nodes/de/index.md) · [English](../en/midi.md)

Die Einstellung **Anzeigerate für Driver-Werte** unter **Allgemein** bestimmt, wie oft live übernommene Reglerwerte in der Oberfläche aktualisiert werden. Der Audio-Host verarbeitet direkt routbare numerische Werte aus MIDI und OSC in Empfangsreihenfolge. Ein- und Ausschalten der Glättung steuert weiterhin die Übergänge im Host.
