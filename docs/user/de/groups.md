# Gruppen und Gruppeneinstellungen

Markiere Nodes und erstelle eine Gruppe. Öffne sie zum Bearbeiten; Input und Output verbinden ihren inneren Graphen mit der öffentlichen Schnittstelle. Eine Definition kann mehrfach verwendet werden: Änderungen am Aufbau gelten für ihre Instanzen, deren Parameterwerte bleiben individuell.

## Einstellungen

| Bereich | Bedeutung |
| --- | --- |
| Allgemein | Name, Node-Typ/Titelfarbe und Add-Menükategorie bestimmen Darstellung und Auffindbarkeit. |
| Einfügen | Wähle Eingang und Ausgang für das Einsetzen in eine vorhandene Verbindung. |
| Mute-Bypass | Wähle den Eingang und Ausgang, die bei Mute verbunden werden sollen. |
| IO | Eingänge/Ausgänge anlegen, benennen, sortieren, verbinden und entfernen; Datentyp, Rate und Einheiten passend zum inneren Ziel wählen. |
| Sichtbarkeit | Ein öffentlicher Eingang kann nur einen Editor zeigen; sein innerer Port und seine Verdrahtung bleiben bestehen. |
| Editoren | Kein Editor, Slider, Checkbox, Button, Combobox oder Copy Editor. Checkbox liefert 0/1; Button löst Trigger aus. |
| Slider | Minimum/Maximum, Standardwert, Ganzzahligkeit, Balken-/Buttondarstellung, erlaubte Einheiten und Standardeinheit. Leere Grenzen erlauben unbeschränkte Werte. |
| Combobox | Dokumentvorlage mit Bezeichnungen und Zahlenwerten sowie Standardauswahl. Vorlagen werden im Editoren-Bereich verwaltet. |
| Spezialgruppen | Instance: Maximum und Mix; Spectral: leere Bins überspringen und Parallelverarbeitung; Formula: Verarbeitungsrate und Code-Bezeichner. Details stehen im jeweiligen Kapitel. |

Ziehen einer Verbindung auf einen Grenz-Node legt schnell einen Port an. Prüfe danach Typ, Rate, Editor und Routing. Die erlaubten Einheiten müssen die Standardeinheit enthalten. Ein verbundener Eingang hat Vorrang vor seinem manuellen Wert.

Ein Gruppenausgang gibt den eingehenden Zahlenwert unverändert weiter. Wenn die Quelle eine bekannte Einheit hat, dient diese als Vorgabe. Du kannst die Beschriftung in den Gruppeneinstellungen festlegen. Für eine Umrechnung setze einen **Unit Converter** vor den Ausgang.

## Copy Editor

Copy Editor übernimmt einen passenden inneren Editor mit Typ, Grenzen und Einheiten. Auch öffentliche Editoren verschachtelter Gruppen können Quellen sein. Bei unterstützten Editoren ohne eigenen Port wählst du das zu steuernde Ziel ausdrücklich aus. Gekoppelte Originale erscheinen deaktiviert; ein Ziel kann nicht gleichzeitig von mehreren öffentlichen Editoren gesteuert werden. Nicht jeder Spezialeditor ist kopierbar. Änderungen an der Schnittstelle können unbrauchbare Verknüpfungen entfernen; prüfe danach deine Verdrahtung.

## Verwalten und Weitergeben

Unter **Dokumenteneinstellungen → Gruppen verwalten** siehst du Definitionen, direkte Verwendungen und ihre Orte. Nur unbenutzte, nicht gerade geöffnete Definitionen lassen sich löschen; Undo stellt sie wieder her. Count einer Instance Group vervielfacht diese Verwendungszahl nicht. Die Option zum Erhalten unbenutzter Gruppen betrifft das Speichern.

Import kopiert ausgewählte Definitionen samt Abhängigkeiten und Editorvorlagen, ohne Live-Verknüpfung zur Quelldatei. **Ungroup** entpackt eine gewöhnliche Instanz; Spezialgruppen behalten ihren Ausführungskontext und lassen sich nicht entsprechend entpacken.

Ungroup erhält Eingangswerte und Verbindungen. Überflüssige automatisch erzeugte Einheitenadapter entfallen; echte Umrechnungen und für das Steuerungsverhalten benötigte Adapter bleiben bestehen. Selbst angelegte Unit Converter bleiben erhalten.

**Bake** kompiliert lokal und lässt den Graphen bearbeitbar. Interne Rechenänderungen können Neukompilation erfordern; Bake garantiert keinen Geschwindigkeitsgewinn. Der lokale Binärcache ist nicht im Dokument. Gruppenexport erzeugt ein Source-Plugin; Installation kompiliert es. Gekoppelte eigenständige skalare Slider, Vektoreditoren, Checkboxen, Comboboxen und Triggerbuttons bleiben nach dem Export bedienbar, auch in normalen verschachtelten Gruppen. Änderungen am äußeren skalaren Regler oder Vektoreditor verwerfen seinen Bake nicht. Gekoppelte Zahlen- und Vektoreinstellungen erreichen auch unterstützte Prozessoren innerhalb kompilierter Instance-, Spectral- und Partial-Gruppen, einschließlich verschachtelter Instance-Gruppen. Eigene Prozessoren benötigen einen adressierbaren Parametervertrag; nicht unterstützte Kopplungen führen zu einer Fehlermeldung. Prüfe die Oberfläche vor Weitergabe; externe Medien bleiben externe Dateien.
### Plugins verwalten

**Plugins → Plugins verwalten …** öffnet die Plugin-Seite der Einstellungen. Die Checkbox jeder Pluginzeile aktiviert oder deaktiviert das Plugin. Das Papierkorbsymbol löscht es nach Bestätigung. Installation, Neubau und C++-Compiler-Konfiguration stehen auf derselben Seite. Diese Aktionen werden sofort gespeichert und nach dem nächsten Programmstart wirksam. Löschen entfernt die installierten Quelldateien; bereits geladener Cache-Code bleibt für die laufende Anwendung verfügbar.

Um die Oberfläche einer exportierten Gruppe zu aktualisieren, exportiere die Gruppe erneut und installiere das neue Paket. Ein Plugin-Neubau kompiliert die installierten Quellen; er erzeugt deren Oberfläche nicht erneut aus der Gruppe.


[Handbuch](index.md) · [Node-Verzeichnis](../../nodes/de/index.md) · [English](../en/groups.md)

<a id="aktuellen-graphen-anordnen"></a>
<a id="gruppen-im-dokument-verwalten"></a>

Klicke eine Pluginzeile an, um sie auszuwählen; Hoch/Runter wechselt die Auswahl. Checkbox und Papierkorb lassen sich unabhängig davon bedienen. Installation und Neubau erscheinen als temporäre Zeile mit der aktuellen Phase und animiertem Hintergrund. Ihr Stopbutton bricht den Bau ab und erhält die bisher installierten Pluginquellen. Hat die abschließende Übernahme bereits begonnen, wird dieser kurze Schritt noch vollständig abgeschlossen.

### Fehlende Plugins und Versionswarnungen

Dokumente speichern IDs und Versionen der verwendeten Plugins, ohne deren Code einzubetten. Beim Öffnen erscheint eine Warnung, wenn ein Plugin fehlt oder eine andere Version geladen ist. **Dennoch öffnen** erhält fehlende Nodes mit Einstellungen und Verbindungen als Platzhalter; sie können erst mit verfügbarem Plugin wieder Audio verarbeiten. Ältere Dateien können möglicherweise nur den unbekannten Nodetyp nennen. Speichere beim Prüfen inkompatibler Dokumente eine Kopie. Verschiedene Pluginversionen werden nicht automatisch als kompatibel angesehen.

EasyKnack warnt auch bei einer anderen Hauptversion beziehungsweise einer anderen Nebenversion während der 0.x-Entwicklung. Unlesbare oder nicht unterstützte Dateiformate können dadurch nicht geöffnet werden.

Neue normale Gruppen erscheinen unter **Routing**. In Group-General wählst du ihre Kategorie im Add-Menü unabhängig von der Titelfarbe; beim Export bleibt sie erhalten. Plugin-Autoren können in Java auch eigene Kategorien definieren. Vektoreditoren behalten ihre XYZ-Regler und Einheiten beim Export. Ein älteres exportiertes Paket muss erneut exportiert und installiert werden; ein Neubau seiner vorhandenen Quellen ergänzt keine fehlenden Editordefinitionen.

Kompilierte Gruppen erhalten automatische Eingangsraten. Für kontinuierliche räumliche Bewegung verwende ein Vektorsignal mit Audiorate oder einen interpolierten, unverbundenen Vektoreditor. Eine ausdrücklich gewählte Controlrate liefert weiterhin einen Wert pro Block. Ältere exportierte Plugins müssen erneut exportiert und installiert werden, um korrigierte Ratenmetadaten zu erhalten; ein Neubau ihrer alten Quellen erzeugt diese nicht neu.
