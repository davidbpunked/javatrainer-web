# JavaTrainer Web *(Arbeitstitel)*

Eine lokale, browserbasierte Java-Lern- und Übungsplattform zur Vorbereitung auf die IHK-Abschlussprüfung (*Fachinformatiker für Anwendungsentwicklung*). Die Anwendung kombiniert ein Spring-Boot-Backend mit einer lokalen KI-Anbindung über **Ollama** und einer lokalen **SQLite-Datenbank** zur dauerhaften Speicherung des Lernfortschritts.

## Funktionen

- **KI-gestützte Aufgabengenerierung:** Erstellt praxisnahe Java-Programmieraufgaben auf Deutsch zu wählbaren Fachthemen (von *Schleifen und Bedingungen* über *OOP & Vererbung* bis *Collections* und *Java NIO*) in vier Schwierigkeitsstufen (`1 - Leicht` bis `4 - Schwer`).
- **Automatische Musterlösung mit Sicherheitsnetz:** Generiert zu jeder Aufgabe eine kompilierbare Java-Musterlösung (inklusive automatischer Nachgenerierung, falls das Sprachmodell den Lösungsblock einmal auslässt).
- **Integrierter Java-Code-Editor:** Nutzt CodeMirror 5 mit Java-Syntax-Highlighting, Zeilennummern, Klammer-Matching und Tab-Einrückung.
- **Lern-Modus für Musterlösungen:** Aufklappbare Musterlösung mit deaktiviertem Copy-Paste, um aktives Nachvollziehen und eigenständiges Schreiben zu fördern.
- **Individuelles KI-Feedback:** Bewertet eingereichte Lösungen anhand von Aufgabenstellung und Referenzlösung in kurzen, konkreten Hinweisen.
- **Lokale Datenhaltung (SQLite):** Alle generierten Aufgaben, eigene Code-Entwürfe, KI-Feedbacks sowie der Bearbeitungsstatus (*Offen* / *Gelöst*) werden lokal auf dem Rechner in einer SQLite-Datenbank (`javatrainer.db`) gespeichert und bleiben über Neustarts hinweg erhalten.
- **Themenfilter & Verlaufsverwaltung:** Schnelles Filtern nach Fachthemen und Verwalten bisheriger Aufgaben inklusive Fortschrittsanzeige.
- **LAN-fähig:** Durch `server.address=0.0.0.0` auch vom Smartphone oder Tablet im selben lokalen Netzwerk erreichbar.

## Tech-Stack

- **Backend:** Java 25, Spring Boot 4.2 (Web MVC, Thymeleaf), Gradle
- **Persistenz:** SQLite (`org.xerial:sqlite-jdbc`) via JDBC
- **Frontend:** HTML5, CSS3, Vanilla JavaScript, CodeMirror 5
- **Lokale KI:** Ollama REST-API (`/api/generate`, Standardmodell: `qwen2.5-coder:3b`)

## Voraussetzungen

- **Java Development Kit (JDK) 25**
- **Ollama** (lokal installiert oder im lokalen Netzwerk erreichbar) mit einem geladenen Code-Modell, z. B. `ollama pull qwen2.5-coder:3b`

## Installation & Start

1. **Repository klonen:** `git clone https://github.com/davidbpunked/javatrainer-web.git` und in den Ordner `javatrainer-web` wechseln.
2. **Konfiguration prüfen (`src/main/resources/application.properties`):**
   - `server.address=0.0.0.0`
   - `server.port=8080`
   - `ollama.url=http://localhost:11434/api/generate`
   - `ollama.model=qwen2.5-coder:3b`
   - `sqlite.url=jdbc:sqlite:javatrainer.db`
3. **Anwendung starten:** Im Projektordner `./gradlew bootRun` (unter Windows `gradlew.bat bootRun`) ausführen oder direkt über IntelliJ IDEA starten.
4. **Im Browser öffnen:** `http://localhost:8080`

## Hinweis zur lokalen Datenspeicherung

Beim ersten Start der Anwendung wird automatisch die Datei **`javatrainer.db`** im Projekt- bzw. Arbeitsverzeichnis auf dem lokalen Rechner angelegt. Sämtliche Aufgaben, Code-Eingaben und Lernstände verbleiben ausschließlich lokal auf dem jeweiligen Gerät und werden nicht an externe Server übertragen (über `.gitignore` ist `*.db` zudem von der Versionskontrolle ausgeschlossen).

## Geplante Meilensteine (Roadmap)

- [x] **Grundgerüst & KI-Aufgabengenerierung:** Spring-Boot-Web-UI mit CodeMirror-Editor, Themenauswahl und lokaler Ollama-Anbindung
- [x] **Lokale SQLite-Persistenz:** Dauerhafte Speicherung von Aufgaben, eigenem Code, KI-Feedback und Lösungsstatus in `javatrainer.db`
- [ ] **Echter Java-Compiler-Check (`javac`):** Automatische Prüfung eingereichter Lösungen auf echte Syntax- und Typfehler vor oder ergänzend zum KI-Feedback
- [ ] **Lern-Statistiken & Fortschritts-Dashboard:** Themen- und niveauabhängige Auswertung der gelösten Aufgaben zur gezielten IHK-Prüfungsvorbereitung
- [ ] **Ollama-Status & Modell-Dropdown:** Live-Verbindungsanzeige zum konfigurierten Ollama-Server sowie dynamische Auswahl installierter Modelle (`/api/tags`)
- [ ] **Wiederholungsmodus & Export:** Gezieltes Wiederholen älterer Aufgaben sowie JSON-/Markdown-Export des eigenen Lernstands

## Status

Aktives Lern- und Praxisprojekt während der Umschulung zum Fachinformatiker für Anwendungsentwicklung (*Arbeitstitel – Funktionsumfang wird laufend erweitert*).
