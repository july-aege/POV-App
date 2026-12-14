package ch.idpa.povdisplay.mathe;

/*
 * ============================================================================
 *  Helligkeit.java  –  Ziel M3: Helligkeitskorrektur über den Radius
 * ============================================================================
 *
 *  Was macht diese Datei?
 *  Innen liegen die Pixel dichter als aussen, darum bekommt ein innerer Ring
 *  mehr Licht pro mm. Damit jeder Ring gleich viel Licht pro mm bekommt wie
 *  der äusserste, wird jede LED mit ihrem Korrekturfaktor abgedunkelt.
 *  Die äusserste LED behält 100 %.
 *
 *    Formel:  f_i = r_i / r_max = (r0 + i · d) / (r0 + (n − 1) · d)
 *             Wert_neu = runden(Wert · f_i)   für Rot, Grün und Blau
 *
 *  Annahme: Die Lichtmenge ist proportional zum Farbwert (8 Bit, 0 bis 255).
 */

import static ch.idpa.povdisplay.mathe.Grundwerte.*;

public final class Helligkeit {

    private Helligkeit() { }

    /** Korrekturfaktor der LED i.   Formel:  f_i = r_i / r_max */
    public static double faktor(int i) {
        return Umrechnung.radius(i) / rMax;
    }

    /** Gibt eine NEUE Tabelle zurück, in der jede Farbe von LED i mit f_i multipliziert ist.
     *  Die Tabelle T selbst bleibt unverändert. */
    public static int[][][] korrigieren(int[][][] T) {
        int[][][] K = new int[T.length][n][3];
        for (int k = 0; k < T.length; k++) {
            for (int i = 0; i < n; i++) {
                double f = faktor(i);
                for (int kanal = 0; kanal < 3; kanal++) {
                    K[k][i][kanal] = (int) Math.round(T[k][i][kanal] * f);   // Wert_neu = runden(Wert · f_i)
                }
            }
        }
        return K;
    }

    /** Schreibt die Korrekturfaktoren aller LEDs in die Konsole (Kontrolle mit der Tabelle in der Doku). */
    static void ausgeben() {
        System.out.println("=== Ziel M3: Korrekturfaktor f_i = r_i / r_max ===");
        System.out.println("  i   r_i [mm]   f_i     max. Farbwert");
        for (int i = 0; i < n; i++) {
            System.out.printf("%3d   %7.1f   %.3f   %3d%n", i, Umrechnung.radius(i), faktor(i),
                    Math.round(255 * faktor(i)));
        }
        System.out.println();
    }
}
