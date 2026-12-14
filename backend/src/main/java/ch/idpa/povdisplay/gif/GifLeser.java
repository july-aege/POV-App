package ch.idpa.povdisplay.gif;

/*
 * ============================================================================
 *  GifLeser.java  –  animiertes GIF in einzelne Bilder zerlegen
 * ============================================================================
 *
 *  Was macht diese Datei?
 *  Ein animiertes GIF besteht aus mehreren Bildern (Frames). Jedes Frame ist oft
 *  nur ein kleines Rechteck, das über das vorherige Bild gemalt wird. Darum
 *  wird hier jedes Frame auf eine «Leinwand» in voller GIF-Grösse gemalt, damit
 *  am Schluss jedes Frame ein vollständiges Bild ist.
 *
 *  Pro Frame stehen in den GIF-Metadaten:
 *    imageLeftPosition / imageTopPosition   wo das Rechteck auf der Leinwand liegt
 *    delayTime                              wie lange das Frame gezeigt wird (in 1/100 s)
 *    disposalMethod                         was nach dem Frame mit der Leinwand passiert:
 *        none / doNotDispose      stehen lassen (nächstes Frame malt darüber)
 *        restoreToBackgroundColor Rechteck wieder durchsichtig machen
 *        restoreToPrevious        Leinwand wie vor diesem Frame
 *
 *  Java-Hinweis:
 *  "ImageReader" liest Bilder Frame für Frame. "IIOMetadata" enthält die
 *  Zusatzangaben eines Frames als Baum (wie XML), "Node" ist ein Knoten darin.
 */

import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class GifLeser {

    /** Ein fertiges Frame: das vollständige Bild und wie lange es gezeigt wird (in ms). */
    public record Frame(BufferedImage bild, int ms) { }

    /** Wird verwendet, wenn das GIF keine oder eine sehr kurze Zeit angibt (Browser machen es gleich). */
    static final int STANDARD_MS = 100;

    private GifLeser() { }

    /** true, wenn die Daten mit "GIF8" beginnen (so beginnt jede GIF-Datei). */
    public static boolean istGif(byte[] daten) {
        return daten.length > 4 && daten[0] == 'G' && daten[1] == 'I' && daten[2] == 'F' && daten[3] == '8';
    }

    /** Zählt nur die Bilder im GIF (schnell, ohne sie zu zeichnen). */
    public static int anzahlBilder(byte[] daten) throws IOException {
        Iterator<ImageReader> leser = ImageIO.getImageReadersByFormatName("gif");
        if (!leser.hasNext()) return 1;
        ImageReader reader = leser.next();
        try (ImageInputStream eingang = ImageIO.createImageInputStream(new ByteArrayInputStream(daten))) {
            reader.setInput(eingang, false);
            return reader.getNumImages(true);
        } finally {
            reader.dispose();
        }
    }

    /** Zerlegt ein GIF in vollständige Frames. */
    public static List<Frame> lesen(byte[] daten) throws IOException {
        Iterator<ImageReader> leser = ImageIO.getImageReadersByFormatName("gif");
        if (!leser.hasNext()) throw new IOException("Kein GIF-Leser in Java vorhanden.");
        ImageReader reader = leser.next();

        try (ImageInputStream eingang = ImageIO.createImageInputStream(new ByteArrayInputStream(daten))) {
            reader.setInput(eingang, false);
            int anzahl = reader.getNumImages(true);            // Anzahl Frames im GIF

            // ---- Grösse der Leinwand (steht einmal für das ganze GIF in der Datei) ----
            int breite = 0, hoehe = 0;
            IIOMetadata gesamt = reader.getStreamMetadata();
            if (gesamt != null) {
                Node screen = suchen(gesamt.getAsTree(gesamt.getNativeMetadataFormatName()), "LogicalScreenDescriptor");
                if (screen != null) {
                    breite = zahl(screen, "logicalScreenWidth", 0);
                    hoehe = zahl(screen, "logicalScreenHeight", 0);
                }
            }
            if (breite <= 0 || hoehe <= 0) {                   // Notlösung: Grösse des ersten Frames
                breite = reader.getWidth(0);
                hoehe = reader.getHeight(0);
            }

            // Leinwand, auf die alle Frames nacheinander gemalt werden (durchsichtig am Anfang)
            BufferedImage leinwand = new BufferedImage(breite, hoehe, BufferedImage.TYPE_INT_ARGB);
            List<Frame> frames = new ArrayList<>();

            for (int f = 0; f < anzahl; f++) {
                BufferedImage teil = reader.read(f);            // das (oft kleine) Rechteck dieses Frames

                // ---- Metadaten dieses Frames lesen ----
                IIOMetadata meta = reader.getImageMetadata(f);
                Node baum = meta.getAsTree(meta.getNativeMetadataFormatName());
                Node lage = suchen(baum, "ImageDescriptor");
                Node steuerung = suchen(baum, "GraphicControlExtension");
                int x = lage == null ? 0 : zahl(lage, "imageLeftPosition", 0);
                int y = lage == null ? 0 : zahl(lage, "imageTopPosition", 0);
                int hundertstel = steuerung == null ? 0 : zahl(steuerung, "delayTime", 0);
                String entsorgen = steuerung == null ? "none" : text(steuerung, "disposalMethod", "none");

                // Leinwand merken, falls sie nach dem Frame wiederhergestellt werden muss
                BufferedImage vorher = "restoreToPrevious".equals(entsorgen) ? kopie(leinwand) : null;

                // ---- Frame auf die Leinwand malen und das fertige Bild speichern ----
                Graphics2D pinsel = leinwand.createGraphics();
                pinsel.drawImage(teil, x, y, null);
                pinsel.dispose();
                int ms = hundertstel <= 1 ? STANDARD_MS : hundertstel * 10;   // 1/100 s → ms
                frames.add(new Frame(kopie(leinwand), ms));

                // ---- Leinwand für das nächste Frame vorbereiten ----
                if ("restoreToBackgroundColor".equals(entsorgen)) {
                    Graphics2D loescher = leinwand.createGraphics();
                    loescher.setComposite(AlphaComposite.Clear);            // Rechteck durchsichtig machen
                    loescher.fillRect(x, y, teil.getWidth(), teil.getHeight());
                    loescher.dispose();
                } else if (vorher != null) {
                    leinwand = vorher;                                       // wie vor dem Frame
                }
            }
            return frames;
        } finally {
            reader.dispose();
        }
    }

    // ---- Hilfsfunktionen für den Metadaten-Baum --------------------------------

    /** Sucht im Baum den ersten Knoten mit diesem Namen. */
    static Node suchen(Node knoten, String name) {
        if (knoten == null) return null;
        if (name.equals(knoten.getNodeName())) return knoten;
        for (Node kind = knoten.getFirstChild(); kind != null; kind = kind.getNextSibling()) {
            Node treffer = suchen(kind, name);
            if (treffer != null) return treffer;
        }
        return null;
    }

    /** Liest eine Angabe eines Knotens als Text (oder den Ersatzwert). */
    static String text(Node knoten, String name, String ersatz) {
        Node wert = knoten.getAttributes() == null ? null : knoten.getAttributes().getNamedItem(name);
        return wert == null ? ersatz : wert.getNodeValue();
    }

    /** Liest eine Angabe eines Knotens als ganze Zahl (oder den Ersatzwert). */
    static int zahl(Node knoten, String name, int ersatz) {
        try {
            return Integer.parseInt(text(knoten, name, String.valueOf(ersatz)));
        } catch (NumberFormatException e) {
            return ersatz;
        }
    }

    /** Kopiert ein Bild (damit spätere Änderungen an der Leinwand das gespeicherte Frame nicht verändern). */
    static BufferedImage kopie(BufferedImage bild) {
        BufferedImage neu = new BufferedImage(bild.getWidth(), bild.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D pinsel = neu.createGraphics();
        pinsel.drawImage(bild, 0, 0, null);
        pinsel.dispose();
        return neu;
    }
}
