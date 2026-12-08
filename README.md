# JavaTrainer Web *(Arbeitstitel)*

Eine interaktive Spring-Boot-Webanwendung zur IHK-Prüfungsvorbereitung (*Fachinformatiker für Anwendungsentwicklung*). Die Anwendung generiert praxisnahe Java-Programmieraufgaben mithilfe eines lokalen Sprachmodells über **Ollama**, bietet einen integrierten Code-Editor mit Java-Syntax-Highlighting und bewertet eingereichte Lösungen automatisch mit konstruktivem KI-Feedback.

## Features

- **KI-gestützte Aufgabengenerierung:** Erstellt abwechslungsreiche Java-Übungsaufgaben inklusive separater Musterlösung zu zentralen IHK-Themen (Schleifen, Arrays, OOP, Vererbung, Exceptions, Collections, File-I/O) via Ollama REST-API (`qwen2.5-coder:3b`) sowie integrierter Historien-Prüfung gegen Duplikate.
- **Automatisierte Lösungsbewertung:** Vergleicht den eingereichten Code mit Aufgabenstellung und Referenz-Musterlösung (deterministisch mit niedriger Temperatur) und gibt präzises Feedback.
- **Integrierter IDE-Code-Editor:** Nutzt **CodeMirror 5** mit Java-Syntax-Highlighting, Zeilennummern, Klammer-Matching und Tab-Einrückung in einem eigenen Dark-Theme.
- **Didaktischer Musterlösungs-Spoiler:** Aufklappbare Musterlösung mit deaktivierter Textmarkierung/Zwischenablage (`readOnly: "nocursor"` + Event-Blockierung) zur Förderung des aktiven Lernens.
- **Themenfilter & Offline-Fallback:** Filterbare Aufgaben-Historie, Fortschrittsanzeige (*Offen* / *Gelöst*) und automatischer Fallback-Pool, falls kein Ollama-Server erreichbar ist.

## Tech-Stack

- **Backend:** Java 25, Spring Boot 4.2 (Spring Web MVC, Thymeleaf, DevTools), Gradle
- **KI-Integration:** Ollama REST-API (`java.net.http.HttpClient`, lokales Modell `qwen2.5-coder:3b`)
- **Frontend:** HTML5, CSS3 (Custom Theme), Thymeleaf, CodeMirror 5

---

## Installation & Start – Windows (PowerShell)

1. **JDK 25 und Ollama installieren:**
   ```powershell
   winget install EclipseAdoptium.Temurin.25.JDK
   winget install Ollama.Ollama
   ```
   *(Anschließend ein neues PowerShell-Fenster öffnen, damit `java` und `ollama` im `PATH` verfügbar sind.)*

2. **Sprachmodell herunterladen:**
   ```powershell
   ollama pull qwen2.5-coder:3b
   ```

3. **Repository klonen und starten:**
   ```powershell
   git clone [https://github.com/davidbpunked/javatrainer-web.git](https://github.com/davidbpunked/javatrainer-web.git)
   cd javatrainer-web
   .\gradlew.bat bootRun
   ```

4. **Im Browser öffnen:**
   `http://localhost:8080` aufrufen.

---

## Installation & Start – Linux (Bash)

1. **JDK 25 und Ollama installieren:**
   - **JDK 25** über den Paketmanager deiner Distribution (z. B. `dnf` / `apt`) oder [Adoptium Temurin](https://adoptium.net/) installieren.
   - **Ollama** installieren:
     ```bash
     curl -fsSL [https://ollama.com/install.sh](https://ollama.com/install.sh) | sh
     ```

2. **Sprachmodell herunterladen:**
   ```bash
   ollama pull qwen2.5-coder:3b
   ```

3. **Repository klonen und starten:**
   ```bash
   git clone [https://github.com/davidbpunked/javatrainer-web.git](https://github.com/davidbpunked/javatrainer-web.git)
   cd javatrainer-web
   chmod +x gradlew
   ./gradlew bootRun
   ```

4. **Im Browser öffnen:**
   `http://localhost:8080` aufrufen.

---

## Optionale Konfiguration

Falls Ollama auf einem separaten Rechner oder Server im lokalen Netzwerk läuft, kann die Ziel-Adresse in `src/main/resources/application.properties` über `ollama.url` angepasst werden (Standard: `http://localhost:11434`).

## Geplante Erweiterungen

- [ ] Dauerhafte Persistenz der Aufgaben und Fortschritte über **SQLite (JDBC)**
- [ ] Automatisierte Unit- und Integrationstests mit **JUnit 5** und **MockMvc**
- [ ] Export von Aufgaben und Lösungen als Java-Quelldateien