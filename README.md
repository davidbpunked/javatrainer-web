# JavaTrainer Web (Arbeitstitel)

Eine lokale, browserbasierte Java-Lern- und Übungsplattform zur Vorbereitung auf die IHK-Abschlussprüfung (Fachinformatiker für Anwendungsentwicklung) sowie die Java-Zertifizierung. Die Anwendung kombiniert ein Spring-Boot-Backend mit einer lokalen KI-Anbindung über Ollama und einer lokalen SQLite-Datenbank zur dauerhaften Speicherung des Lernfortschritts.

> [!IMPORTANT]
> **Bitte vor dem ersten Start kurz durchlesen!**
> Diese README beantwortet bereits viele häufige Fragen rund um [Installation & Start](#installation--start) (inkl. Ollama-Start und typischem Port-`11434`-Fehler), die [lokale Datenspeicherung](#hinweis-zur-lokalen-datenspeicherung) sowie die [Grenzen lokaler KI-Modelle](#hinweise--grenzen-lokaler-ki-modelle). Ein kurzer Blick vorab spart meist direkt die erste Fehlersuche – falls danach trotzdem etwas klemmt oder unklar ist, gerne über das Ticketsystem melden.

## Funktionen

- **KI-gestützte Aufgabengenerierung:** Erstellt praxisnahe Java-Programmieraufgaben auf Deutsch entlang der relevanten Skriptkapitel (Elementare Datentypen & Sprachelemente, Kontrollstrukturen, Arrays, Methoden, OOP: Klassen, Konstruktoren, static & Kapselung, OOP: Vererbung, Abstrakte Klassen & Interfaces, Generics sowie Exception Handling) in vier Schwierigkeitsstufen (`1 - Leicht` bis `4 - Schwer`).
- **Live-Ollama-Status & Modellauswahl:** Zeigt im Header den Verbindungsstatus zum konfigurierten Ollama-Server an und liest installierte Modelle dynamisch über `/api/tags` aus.
- **Automatische Musterlösung mit Sicherheitsnetz:** Generiert zu jeder Aufgabe eine kompilierbare Java-Musterlösung (inklusive automatischer Nachgenerierung, falls das Sprachmodell den Lösungsblock einmal auslässt).
- **Integrierter Java-Code-Editor:** Nutzt CodeMirror 5 mit Java-Syntax-Highlighting, Zeilennummern, Klammer-Matching und Tab-Einrückung.
- **Lern-Modus für Musterlösungen:** Aufklappbare Musterlösung mit deaktiviertem Copy-Paste, um aktives Nachvollziehen und eigenständiges Schreiben zu fördern.
- **Individuelles KI-Feedback:** Bewertet eingereichte Lösungen anhand von Aufgabenstellung und Referenzlösung in kurzen, konkreten Hinweisen.
- **Hybrid-Ticketsystem (GitHub-Issues & Discord-Webhook):** Ermöglicht es Nutzern direkt aus der UI heraus, unklare Aufgabenstellungen, fehlerhafte Musterlösungen oder unpassendes KI-Feedback samt Code-Kontext als vorausgefülltes GitHub-Issue zu melden (mit automatischer Weiterleitung an Discord) oder bei hinterlegtem lokalem Webhook direkt an Discord zu senden.
- **Lokale Datenhaltung (SQLite):** Alle generierten Aufgaben, eigene Code-Entwürfe, KI-Feedbacks sowie der Bearbeitungsstatus (`Offen` / `Gelöst`) werden lokal auf dem Rechner in einer SQLite-Datenbank (`javatrainer.db`) gespeichert und bleiben über Neustarts hinweg erhalten.
- **Themenfilter, Verlaufsverwaltung & Danger Zone:** Schnelles Filtern nach Fachthemen, einklappbare Seitenleiste sowie eine geschützte Danger Zone (`RESET`-Bestätigung) zum vollständigen Zurücksetzen der Datenbank.
- **LAN-fähig:** Durch `server.address=0.0.0.0` auch vom Smartphone oder Tablet im selben lokalen Netzwerk erreichbar.

## Tech-Stack

- **Backend:** Java 25, Spring Boot 4.2 (Web MVC, Thymeleaf), Gradle
- **Persistenz:** SQLite (`org.xerial:sqlite-jdbc`) via JDBC
- **Frontend:** HTML5, CSS3, Vanilla JavaScript, CodeMirror 5
- **Lokale KI & Integrationen:** Ollama REST-API (`/api/generate` und `/api/tags`, Standardmodell: `qwen2.5-coder:3b`), GitHub Issues & Discord Webhook API

## Voraussetzungen

- Java Development Kit (JDK) 25
- Ollama (lokal installiert oder im lokalen Netzwerk erreichbar) mit einem geladenen Code-Modell, z. B. `ollama pull qwen2.5-coder:3b`

## Installation & Start

1. **Repository klonen & Konfiguration prüfen:**
   - `git clone https://github.com/davidbpunked/javatrainer-web.git` und in den Ordner `javatrainer-web` wechseln.
   - Standardwerte in `src/main/resources/application.properties` prüfen:
     ```properties
     server.address=0.0.0.0
     server.port=8080
     ollama.url=http://localhost:11434/api/generate
     ollama.model=qwen2.5-coder:3b
     sqlite.url=jdbc:sqlite:javatrainer.db
     ```

2. **Ollama starten (lokale KI):**
   - **Wenn Ollama bereits installiert ist:**
     - **Windows:** Im Startmenü **Ollama** starten (läuft meist im Infobereich/Tray neben der Uhr). Alternativ im Terminal `ollama serve` ausführen.
     - **macOS:** **Ollama** über *Programme* oder Spotlight öffnen (erscheint in der Menüleiste) oder im Terminal `ollama serve` ausführen.
     - **Linux:** Falls als Systemdienst eingerichtet, `sudo systemctl start ollama` (Status prüfen mit `sudo systemctl status ollama`). Sonst im Terminal `ollama serve` starten.
   - **Erreichbarkeit & Modell prüfen:**
     - Im Browser `http://localhost:11434` öffnen — bei laufendem Dienst erscheint `Ollama is running`.
     - Im Terminal mit `ollama list` prüfen, ob ein Modell geladen ist (falls nicht, z. B. `ollama pull qwen2.5-coder:3b` ausführen).
   - **Typischer Fehler beim Start (`bind: Only one usage of each socket address` auf Port `11434`):**
     - Diese Meldung zeigt in der Regel, dass **Ollama bereits im Hintergrund läuft** (meist als Tray-App) und kein zweiter Start mit `ollama serve` nötig ist.
     - Unter Windows prüfen, welcher Prozess Port `11434` belegt:
       ```powershell
       Get-NetTCPConnection -LocalPort 11434 -State Listen -ErrorAction SilentlyContinue |
           Select-Object -ExpandProperty OwningProcess -Unique |
           ForEach-Object { Get-Process -Id $_ }
       ollama list
       ```
     - Falls der Prozess hängt oder `ollama serve` bewusst im Terminal laufen soll: Ollama im Infobereich (Tray) über **Quit Ollama** beenden oder in der PowerShell stoppen (`Stop-Process -Name "ollama","ollama app" -Force -ErrorAction SilentlyContinue`) und anschließend neu starten.
   - **Hinweis zum Offline-Fallback:** Ist Ollama noch nicht erreichbar oder zeigt `ollama.url` auf eine andere Adresse, springt sofort der statische `Offline-Fallback` an (das Lade-Overlay wird dabei übersprungen). Nach dem Start von Ollama oben rechts im Header auf **`↻`** klicken, bis **Ollama Online** angezeigt wird.

3. **Feedback- & Ticketsystem (Hybrid) & optionale lokale Konfiguration:**
   - Standardmäßig können Nutzer Probleme mit einer Aufgabe oder Musterlösung direkt über ein vorausgefülltes **GitHub-Issue** melden (neue Issues im Repository werden automatisch an den Discord-Ticketkanal weitergeleitet).
   - Für eingeladene Tester lässt sich zusätzlich in `src/main/resources/application-local.properties` (Vorlage: `application-local.properties.example`; nur `application-local.properties` wird von Git ignoriert) `discord.webhook.url=https://discord.com/api/webhooks/...` hinterlegen, wodurch Tickets direkt an Discord gesendet werden.
   - **Optional (Ollama auf einem anderen Rechner/Server):** In derselben Datei können `ollama.url` und `ollama.model` lokal überschrieben werden, ohne die versionierte `application.properties` anzupassen:
     ```properties
     ollama.url=http://DEINE-SERVER-IP:11434/api/generate
     ollama.model=qwen2.5-coder:7b
     ```

4. **Anwendung starten:** Im Projektordner `./gradlew bootRun` (unter Windows `gradlew.bat bootRun`) ausführen oder direkt über IntelliJ IDEA starten.

5. **Im Browser öffnen:** `http://localhost:8080`

## Hinweis zur lokalen Datenspeicherung

Beim ersten Start der Anwendung wird automatisch die Datei `javatrainer.db` im Projekt- bzw. Arbeitsverzeichnis auf dem lokalen Rechner angelegt. Sämtliche Aufgaben, Code-Eingaben und Lernstände verbleiben ausschließlich lokal auf dem jeweiligen Gerät (über `.gitignore` ist `*.db` von der Versionskontrolle ausgeschlossen). Lediglich bei aktivem Absenden eines Tickets werden die Daten der jeweiligen Einzelaufgabe an GitHub bzw. den konfigurierten Discord-Webhook übertragen.

## Hinweise & Grenzen lokaler KI-Modelle

Da JavaTrainer Web bewusst komplett lokal und ohne externe Cloud-APIs arbeitet, hängt die Qualität der generierten Aufgaben und Bewertungen stark von der Größe des gewählten Ollama-Modells ab:

- **Sprachliche Ungenauigkeiten:** Kompakte Modelle (z. B. 3B-Parameter wie `qwen2.5-coder:3b`) laufen zwar schnell auf regulärer Laptop-Hardware, formulieren deutsche Aufgabenstellungen aber gelegentlich etwas holprig oder missverständlich.
- **Unvollständige Musterlösungen & Halluzinationen:** Kleinere Modelle lassen bei mehrteiligen Anforderungen mitunter einzelne Parameter ungenutzt oder erfinden im Feedback Nebendetails. Musterlösungen sollten daher kritisch gegen die Aufgabenstellung geprüft werden.
- **Empfehlung für bessere Ergebnisse:** Sofern ausreichend VRAM/RAM vorhanden ist, empfiehlt sich über das Modell-Dropdown der Wechsel auf ein größeres Modell (z. B. `qwen2.5-coder:7b` oder `14b`), da diese in der Regel deutlich saubereres Deutsch und konsistentere Java-Lösungen erzeugen.

## Geplante Meilensteine (Roadmap)

- [x] **Grundgerüst & KI-Aufgabengenerierung:** Spring-Boot-Web-UI mit CodeMirror-Editor, Themenauswahl und lokaler Ollama-Anbindung
- [x] **Lokale SQLite-Persistenz & Danger Zone:** Dauerhafte Speicherung in `javatrainer.db` inklusive geschützter Reset-Funktion
- [x] **Ollama-Status & Modell-Dropdown:** Live-Verbindungsanzeige zum konfigurierten Ollama-Server sowie dynamische Auswahl installierter Modelle (`/api/tags`)
- [x] **Hybrid-Ticketsystem (GitHub-Issues & Discord-Webhook):** Direktes Melden fehlerhafter Aufgaben, Musterlösungen oder KI-Bewertungen inklusive Code-Kontext
- [ ] **Echter Java-Compiler-Check (`javac`):** Automatische Prüfung eingereichter Lösungen auf echte Syntax- und Typfehler vor oder ergänzend zum KI-Feedback
- [ ] **Lern-Statistiken & Fortschritts-Dashboard:** Themen- und niveauabhängige Auswertung der gelösten Aufgaben zur gezielten Prüfungsvorbereitung
- [ ] **Erweiterung auf weiterführende Themen (Skript-Kapitel 5–7):** Aufnahme der nicht-zertifikatsrelevanten Vertiefungskapitel für das spätere Selbststudium
- [ ] **Wiederholungsmodus & Export:** Gezieltes Wiederholen älterer Aufgaben sowie JSON-/Markdown-Export des eigenen Lernstands
- [ ] **FAQ-Bereich (`FAQ.md`) & kurzer Hinweis in der UI:** Verständliche Antworten auf häufige Fragen (z. B. was die KI genau macht, wie Generierung, Code-Prüfung und Datenhaltung zusammenspielen sowie wie man Probleme meldet) inklusive dezentem Link im Footer

## Status

Aktives Lern- und Praxisprojekt während der Umschulung zum Fachinformatiker für Anwendungsentwicklung (Arbeitstitel – Funktionsumfang wird laufend erweitert).