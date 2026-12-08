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
- **Ollama** (lokal installiert oder im lokalen Netzwerk erreichbar) mit einem geladenen Code-Modell, z. B.:
  ```bash
  ollama pull qwen2.5-coder:3b