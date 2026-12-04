# Komplementäres Rauschen nach Ablinger

`Ablinger_Rauschen.knack` über Gruppen → Gruppen importieren öffnen. Beide Hauptgruppen und ihre Abhängigkeiten sind enthalten. Der Hauptgraph der Bibliothek ist absichtlich leer; ungenutzte Gruppen bleiben erhalten.

- **29 Ablinger - Complementary White Noise** erzeugt ein gemeinsames weißes Rauschen und verteilt es auf zwölf Ausgänge.
- **29 Ablinger - Complementary Band Splitter** teilt ein eigenes Signal am Audioeingang entsprechend auf.

`referenceHz` steht standardmäßig auf 440 Hz und bezieht sich auf Ausgang A. Die Ausgänge heißen A, ASharp, B, C, CSharp, D, DSharp, E, F, FSharp, G und GSharp. Jeder enthält halbtonbreite Bänder derselben Tonklasse über alle Oktaven. Sharp bezeichnet den erhöhten Halbton; B entspricht dem deutschen H. `reference-out` ist die zeitlich passende Vollband-IFFT: Die Summe aller zwölf Ausgänge mit Verstärkung 1 rekonstruiert sie bis auf Gleitkommafehler. Für diese Eigenschaft die Bänder nicht einzeln normalisieren. Ihre Leistungen können sich unterscheiden, insbesondere an der oberen Frequenzgrenze.

Der Splitter verwendet eine gemeinsame synchrone FFT mit 16384 Samples, Hann-Fenster und 75 % Überlappung. Die Bänder folgen dem FFT-Binraster; tiefe Bänder können deshalb nur wenige Bins enthalten. Eine größere interne FFT verbessert die Grenzauflösung und erhöht Latenz und Rechenaufwand. DC wird A zugeordnet, Nyquist nach derselben Tonklassenregel. Vorhandene Aufnahme- und Testdokumente werden beim Import nicht verändert.

Dies realisiert die komplementäre spektrale Aufteilung aus [Ablingers WEISS / WEISSLICH 27d](https://ablinger.mur.at/docs/ww27.pdf), nicht die Raumakustik der ursprünglichen Zwölf-Lautsprecher-Installation.

[Handbuch](index.md) · [English](../en/ablinger-noise.md)
