# Stochastische Binsynthese

Die Gruppenbibliothek enthält **34 Stochastic Bin Synthesis**. Die Gruppe braucht kein Eingangssignal: Eine FFT auf Stille liefert nur das Frame-Raster; eine Spectral Group erzeugt neue komplexe Koeffizienten, die IFFT überlagert die gefensterten Frames.

| Eingang | Bedeutung | Standard |
| --- | --- | --- |
| count | Anzahl aktiver positiver Bins K; abgerundet, auf verfügbare Bins begrenzt; 0 ist stumm | 32 |
| minimum / maximum | Frequenzgrenzen in Hz; vertauschte Grenzen werden sortiert | 20 / 20000 |
| seed | Reproduzierbare Auswahl, Phasen und Amplituden | 0 |
| amplitudeVariation | Amplitudenvariation v: Faktor gleichverteilt in [1−v, 1] | 0 |

Pro Frame wählt die Gruppe genau K verschiedene positive Bins zwischen den Grenzen. DC und Nyquist bleiben frei. Die Auswahl verwendet eine zufällig verschobene affine Permutation mit teilerfremdem Schritt; jeder Bin hat dieselbe Auswahlwahrscheinlichkeit. Die Teilmengen sind korreliert und nicht alle K-elementigen Teilmengen gleich wahrscheinlich. Ein nicht teilerfremder zufälliger Schritt fällt auf Schritt 1 zurück. Dieses Verfahren ist eine definierte stochastische Variante, keine unabhängige Bernoulli-Auswahl und keine vollständige Zufallspermutation.

Jeder aktive Bin erhält eine neue gleichverteilte Phase zwischen −π und π. Der Betrag ist 512 / sqrt(K), optional multipliziert mit dem zufälligen Amplitudenfaktor. Die Energie wird damit näherungsweise über K vergleichbar gehalten; Amplitudenvariation senkt sie. Eine Peak- oder wahrgenommene Lautheitsnormierung findet nicht statt. Leere Frequenzintervalle geben Stille aus. Nicht angeschlossene Regler verwenden ihre Gruppen-Standardwerte.

Die interne synchrone FFT verwendet 2048 Samples, Hann und 75 % Überlappung: bei 48 kHz sind das 23,4375 Hz Binabstand und 10,67 ms Hop. Ihre Größe und Überlappung können innerhalb der Gruppe geändert werden; die Auswahl folgt dem tatsächlichen Binraster. Die Betragsskalierung 512 bleibt dabei fest und kann für einen kalibrierten Vergleich in der internen Formula angepasst werden. Zwischen Frames gibt es keine Persistenz; neue Phasen und Belegungen können hörbare Modulation und spektrale Verbreiterung erzeugen. Das Ausgangsspektrum des überlagerten Audios besteht deshalb nicht nur aus K idealen Spektrallinien.

[Handbuch](index.md) · [English](../en/stochastic-bin-synthesis.md)
