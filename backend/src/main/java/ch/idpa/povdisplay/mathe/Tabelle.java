package ch.idpa.povdisplay.mathe;

/*
 * ============================================================================
 *  Tabelle.java  –  die fertige Tabelle für den ESP32
 * ============================================================================
 *
 *  Was macht diese Datei?
 *  1. berechnen(): Für JEDE Stellung k und JEDE LED i wird die Farbe bestimmt
 *     (Schritte 1 bis 6) und in die Tabelle T[k][i] geschrieben.
 *  2. speichern(): Die Tabelle wird als lange Reihe von Bytes in eine Datei
 *     geschrieben. Genau diese Bytes bekommt der ESP32.
 *
 *  Aufbau der Tabelle:
 *    Zeilen  = Stellungen k = 0 … N − 1
 *    Spalten = LEDs i       = 0 … n − 1   (LED 0 ist innen)
 *    Zelle   = {Rot, Grün, Blau}, je 1 Byte (0 bis 255)
 *
 *  Beide Arme brauchen nur diese EINE Tabelle:
 *    Strip A zeigt Zeile k,  Strip B (gegenüber, 180°) Zeile (k + N/2) mod N.
 *
 *  Java-Hinweis:
 *  int[][][] ist ein Array mit drei Indizes: T[k][i][kanal].
 */

import java.io.FileOutputStream;
import java.io.IOException;
import java.awt.image.BufferedImage;
import java.io.File;

import static ch.idpa.povdisplay.mathe.Grundwerte.*;

public final class Tabelle {

    private Tabelle() { }

    /** Wie berechnen(bildKlein), danach optional mit der Helligkeitskorrektur aus Ziel M3 (Helligkeit.java). */
    public static int[][][] berechnen(BufferedImage bildKlein, boolean korrektur) {
        int[][][] T = berechnen(bildKlein);
        return korrektur ? Helligkeit.korrigieren(T) : T;
    }

    /** Berechnet T[k][i] = {R, G, B} aus dem verkleinerten Bild (W × W Pixel). */
    public static int[][][] berechnen(BufferedImage bildKlein) {
        int[][][] T = new int[N][n][];

        for (int k = 0; k < N; k++) {             // für jede Stellung k = 0, 1, …, N−1
            for (int i = 0; i < n; i++) {         // für jede LED i = 0, 1, …, n−1

                // Schritt 1: Winkel und Abstand
                double theta = Umrechnung.theta(k);      // θ_k = k · Δθ
                double r     = Umrechnung.radius(i);     // r_i = r0 + i · d

                // Schritt 2: Position in mm
                double x = Umrechnung.x(r, theta);       // x = r · cos θ
                double y = Umrechnung.y(r, theta);       // y = r · sin θ

                // Schritt 3: Position im Bild in Pixeln
                double u = Umrechnung.u(x);              // u = W/2 + x · s
                double v = Umrechnung.v(y);              // v = W/2 − y · s

                // Schritte 4 bis 6: Farbe aus den 4 umliegenden Pixeln mischen
                T[k][i] = Farbe.ledFarbe(bildKlein, u, v);
            }
        }
        return T;
    }

    /**
     * Speichert die Tabelle als Byte-Reihe, Stellung für Stellung:
     *
     *   | Stellung 0: LED 0 (R G B) LED 1 (R G B) … | Stellung 1: LED 0 (R G B) … | …
     *
     * Position der Farben von LED i bei Stellung k:
     *   Formel:  Index = (k · n + i) · 3      Rot bei Index, Grün bei Index + 1, Blau bei Index + 2
     * Grösse der Datei:  N · n · 3 Bytes
     *
     * Auf dem ESP32 liegt ein C-Array  uint8_t T[N][n][3]  genau in dieser
     * Reihenfolge im Speicher.
     */
    public static void speichern(int[][][] T, File datei) throws IOException {
        try (FileOutputStream ausgabe = new FileOutputStream(datei)) {
            ausgabe.write(bytes(T));
        }
    }

    /** Die Tabelle als Byte-Reihe (gleicher Aufbau wie in der Datei). Wird auch von der App benutzt. */
    public static byte[] bytes(int[][][] T) {
        byte[] daten = new byte[N * n * 3];

        for (int k = 0; k < N; k++) {
            for (int i = 0; i < n; i++) {
                int index = (k * n + i) * 3;
                daten[index]     = (byte) T[k][i][0];   // Rot
                daten[index + 1] = (byte) T[k][i][1];   // Grün
                daten[index + 2] = (byte) T[k][i][2];   // Blau
            }
        }
        return daten;
    }
}
