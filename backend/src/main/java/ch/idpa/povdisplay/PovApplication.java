package ch.idpa.povdisplay;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Backend der POV-App.
 * Nimmt ein Bild aus dem Frontend an, rechnet mit den Klassen aus ch.idpa.povdisplay.mathe (Ziel M1/M3)
 * die Tabelle und schickt sie an den ESP32. Für Ziel M2 leitet es Einstellungen und
 * Messwerte zwischen Frontend und ESP32 weiter.
 */
@SpringBootApplication
public class PovApplication {
    public static void main(String[] args) {
        SpringApplication.run(PovApplication.class, args);
    }
}
