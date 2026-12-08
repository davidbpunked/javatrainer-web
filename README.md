# JavaTrainer Web *(Arbeitstitel)*

Eine interaktive Spring-Boot-Webanwendung zur IHK-Prüfungsvorbereitung (*Fachinformatiker für Anwendungsentwicklung*). Die Anwendung generiert praxisnahe Java-Programmieraufgaben mithilfe eines lokalen Sprachmodells über **Ollama**, bietet einen integrierten Code-Editor mit Java-Syntax-Highlighting und bewertet eingereichte Lösungen automatisch mit konstruktivem KI-Feedback.

## Features

- **KI-gestützte Aufgabengenerierung mit Schwierigkeitsstufen:** Erstellt abwechslungsreiche Java-Übungsaufgaben inklusive separater Musterlösung zu zentralen IHK-Themen (Schleifen, Arrays, OOP, Vererbung, Exceptions, Collections, File-I/O) in wählbaren Niveaustufen via Ollama REST-API (`qwen2.5-coder:3b`) sowie integrierter Historien-Prüfung gegen Duplikate.
- **Automatisierte Lösungsbewertung:** Vergleicht den eingereichten Code mit Aufgabenstellung und Referenz-Musterlösung (deterministisch mit niedriger Temperatur) und gibt präzises Feedback.
- **Integrierter IDE-Code-Editor:** Nutzt **CodeMirror 5** mit Java-Syntax-Highlighting, Zeilennummern, Klammer-Matching und Tab-Einrückung in einem eigenen Dark-Theme.
- **Didaktischer Musterlösungs-Spoiler:** Aufklappbare Musterlösung mit deaktivierter Textmarkierung/Zwischenablage (`readOnly: "nocursor"` + Event-Blockierung) zur Förderung des aktiven Lernens.
- **Themenfilter & Offline-Fallback:** Filterbare Aufgaben-Historie, Fortschrittsanzeige (*Offen* / *Gelöst*) und automatischer Fallback-Pool, falls kein Ollama-Server erreichbar ist.

## Tech-Stack

- **Backend:** Java 25, Spring Boot 4.2 (Spring Web MVC, Thymeleaf, DevTools), Gradle
- **KI-Integration:** Ollama REST-API (`java.net.http.HttpClient`, lokales Modell `qwen2.5-coder:3b`)
- **Frontend:** HTML5, CSS3 (Custom Theme), Thymeleaf, CodeMirror 5

---

## Installation & Start – Windows (Empfohlen)

1. **JDK 25 und Ollama installieren:**
   ```powershell
   winget install EclipseAdoptium.Temurin.25.JDK
   winget install Ollama.Ollama
   ```
   > **Hinweis nach der Installation:** Nach der Ollama-Installation öffnet sich automatisch ein **Ollama-Anmelde-/Login-Fenster** (Ollama Cloud Account). Dieses Fenster wird für die lokale Nutzung **nicht** benötigt – einfach ignorieren und über das `X` schließen. Anschließend ein neues PowerShell-Fenster öffnen, damit `java` und `ollama` im `PATH` verfügbar sind.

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
   `http://localhost:8080` aufrufen und auf **+ Neue Aufgabe** klicken.
   > **Hinweis:** Direkt nach dem Start ist bereits eine vordefinierte Startaufgabe (Aufgabe 1) geladen. Beim ersten Klick auf **+ Neue Aufgabe** wird die erste KI-generierte Aufgabe (Aufgabe 2) erstellt – dieser Vorgang dauert einmalig etwas länger, da Ollama das Sprachmodell zunächst vollständig in den Arbeits- bzw. GPU-Speicher laden muss (Cold Start). Jede weitere KI-Aufgabe danach wird deutlich schneller generiert.

---

## Installation & Start – Linux *(Experimentell)*

> **Hinweis:** Die Anwendung läuft unter Linux zwar grundsätzlich, die lokale Modellausführung über Ollama (insbesondere auf Systemen mit integrierter Grafik / ROCm) ist aktuell jedoch noch sehr langsam und instabil. Für den produktiven Einsatz wird daher vorerst **Windows** empfohlen. Eine optimierte Linux-Veröffentlichung ist für einen späteren Meilenstein geplant.

1. **JDK 25 und Ollama installieren:**
   - **JDK 25** über den Paketmanager deiner Distribution (z. B. `sudo dnf install -y java-25-openjdk-devel` unter Fedora oder über [Adoptium Temurin](https://adoptium.net/)) installieren.
   - **Ollama** installieren (ggf. vorher `zstd` installieren, falls noch nicht vorhanden):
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
   `http://localhost:8080` aufrufen und auf **+ Neue Aufgabe** klicken.

---

## Optionale Konfiguration

Falls Ollama auf einem separaten Rechner oder Server im lokalen Netzwerk läuft, kann die Ziel-Adresse in `src/main/resources/application.properties` über `ollama.url` angepasst werden (Standard: `http://localhost:11434`).

## Geplante Erweiterungen (Roadmap)

- [ ] Dauerhafte Persistenz der Aufgaben und Fortschritte über **SQLite (JDBC)**
- [ ] Automatisierte Unit- und Integrationstests mit **JUnit 5** und **MockMvc**
- [ ] Export von Aufgaben und Lösungen als Java-Quelldateien
- [ ] Stabile und performante **Linux-Veröffentlichung** (inkl. optimierter Ollama-/Backend-Konfiguration)