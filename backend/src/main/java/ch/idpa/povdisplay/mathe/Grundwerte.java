package ch.idpa.povdisplay.mathe;

/*
 * ============================================================================
 *  Grundwerte.java  –  Schritt 0: die festen Zahlen des Displays
 * ============================================================================
 *
 *  Was macht diese Datei?
 *  Hier stehen alle Grössen, die für die ganze Rechnung gebraucht werden.
 *  Oben die gemessenen Werte der Hardware, darunter die Werte, die daraus
 *  berechnet werden. Alle Masse sind in Millimetern (mm).
 *
 *  Java-Hinweis:
 *  "static final" heisst: ein fester Wert, der sich während des Programms
 *  nicht ändert. "int" ist eine ganze Zahl, "double" eine Kommazahl.
 */
public final class Grundwerte {

    // ------------------------------------------------------------------------
    //  A) Hardware: gemessen oder gezählt  →  HIER ÄNDERN, wenn nötig
    // ------------------------------------------------------------------------

    /** Anzahl LEDs pro Arm. */
    public static final int n = 21;

    /** Abstand von LED-Mitte zu LED-Mitte in mm. */
    public static final double d = 7.0;

    /** Abstand von der Achsmitte bis zur Mitte der innersten LED in mm.
     *  ACHTUNG: noch ein PLATZHALTER, muss am fertigen Display gemessen werden! */
    public static final double r0 = 20.0;

    // ------------------------------------------------------------------------
    //  B) Daraus berechnet  →  nicht von Hand ändern
    // ------------------------------------------------------------------------

    /** Radius der äussersten LED (LED Nummer n−1).
     *  Formel:  r_max = r0 + (n − 1) · d */
    public static final double rMax = r0 + (n - 1) * d;

    /** Radius des Bildkreises. Jede LED ist für einen Ring der Breite d
     *  zuständig, darum reicht das Bild noch d/2 über die äusserste LED hinaus.
     *  Formel:  R = r_max + d/2 */
    public static final double R = rMax + d / 2;

    /** Anzahl Stellungen pro Umdrehung. Der Bogen der äussersten LED pro Schritt
     *  soll etwa so lang sein wie ein LED-Abstand (b ≈ d).
     *  Formel:  N ≈ 2π · r_max / d,  auf eine GERADE Zahl aufgerundet
     *  (gerade, weil Arm B die Stellung k + N/2 braucht). */
    public static final int N = geradeAufrunden(2 * Math.PI * rMax / d);

    /** Winkelschritt zwischen zwei Stellungen in Grad.
     *  Formel:  Δθ = 360° / N */
    public static final double deltaTheta = 360.0 / N;

    /** Breite (und Höhe) des verkleinerten Bildes in Pixeln.
     *  Über den Durchmesser passen 2R/d LED-Abstände. Wir wollen 4 Pixel pro LED
     *  (2 × 2), also doppelt so viele Pixel pro Richtung.
     *  Formel:  W = 2 · 2R / d,  auf eine gerade Zahl gerundet */
    public static final int W = geradeRunden(2 * (2 * R / d));

    /** Massstab: wie viele Pixel einem mm entsprechen.
     *  Der Bildkreis ist 2R mm breit und im Bild W Pixel breit.
     *  Formel:  s = W / (2R) */
    public static final double s = W / (2 * R);

    // ------------------------------------------------------------------------
    //  Hilfsfunktionen
    // ------------------------------------------------------------------------

    private Grundwerte() { }   // von dieser Klasse wird kein Objekt erzeugt

    /** Rundet auf die nächste GERADE Zahl auf, z. B. 143.6 → 144. */
    static int geradeAufrunden(double wert) {
        return 2 * (int) Math.ceil(wert / 2);
    }

    /** Rundet auf die nächste GERADE Zahl, z. B. 93.4 → 94. */
    static int geradeRunden(double wert) {
        return 2 * (int) Math.round(wert / 2);
    }

    /** Schreibt alle Grundwerte mit ihrer Rechnung in die Konsole. */
    static void ausgeben() {
        System.out.println("=== Schritt 0: Grundwerte ===");
        System.out.printf("n = %d,  d = %.1f mm,  r0 = %.1f mm  (r0 ist ein Platzhalter)%n", n, d, r0);
        System.out.printf("r_max  = r0 + (n-1)*d     = %.1f mm%n", rMax);
        System.out.printf("R      = r_max + d/2      = %.1f mm%n", R);
        System.out.printf("N      = 2*pi*r_max / d   = %.1f  -> gerade aufgerundet: %d%n", 2 * Math.PI * rMax / d, N);
        System.out.printf("dTheta = 360 / N          = %.3f Grad%n", deltaTheta);
        System.out.printf("W      = 2 * 2R / d       = %.1f  -> gerade gerundet: %d px%n", 2 * (2 * R / d), W);
        System.out.printf("s      = W / (2R)         = %.4f px pro mm%n%n", s);
    }
}
