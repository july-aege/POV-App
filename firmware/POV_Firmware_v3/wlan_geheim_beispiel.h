// ============================================================================
//  wlan_geheim_beispiel.h  –  VORLAGE für wlan_geheim.h (diese Datei ist auf GitHub)
// ============================================================================
//
//  1. Diese Datei kopieren und die Kopie in «wlan_geheim.h» umbenennen (gleicher Ordner).
//  2. Eigene Passwörter eintragen. wlan_geheim.h kommt NICHT auf GitHub (.gitignore).
//
//  WLAN_PASSWORT  Passwort des WLANs «POV-Display» (mindestens 8 Zeichen).
//  OTA_PASSWORT   Passwort für Firmware-Updates über WLAN (Arduino IDE fragt danach).
//                 Anders wählen als das WLAN-Passwort: wer ins WLAN darf, soll nicht
//                 automatisch eine eigene Firmware hochladen können.
// ============================================================================

#pragma once

const char* WLAN_PASSWORT = "HIER-WLAN-PASSWORT";
const char* OTA_PASSWORT = "HIER-OTA-PASSWORT";
