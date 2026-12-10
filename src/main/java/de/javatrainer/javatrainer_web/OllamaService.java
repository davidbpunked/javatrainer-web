package de.javatrainer.javatrainer_web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class OllamaService {

    private final String ollamaUrl;
    private final String defaultModel;
    private final HttpClient client;

    // Erkennt ===MUSTERLOESUNG===, ---LOESUNG---, **Musterlösung:** usw.
    private static final Pattern LOESUNG_TRENNER = Pattern.compile(
            "(?im)^\\s*(?:[-=#*]{2,}\\s*(?:MUSTER)?L(?:Ö|OE)SUNG\\s*[-=#*:]*"
                    + "|\\*{0,2}(?:MUSTER)?L(?:Ö|OE)SUNG\\s*:?\\*{0,2})\\s*$"
    );

    private static final Pattern TAG_NAME_PATTERN = Pattern.compile("\"name\"\\s*:\\s*\"([^\"]+)\"");

    private static final List<String> SZENARIEN = List.of(
            "Lagerlogistik & Versand",
            "Wetterstation & Messwerte",
            "Onlineshop & Rabattberechnung",
            "Passwort- & Eingabevalidierung",
            "Notenverwaltung & Auswertung",
            "Kassensystem & Wechselgeld",
            "Bibliothek & Ausleihfristen",
            "Smart-Home & Sensorsteuerung"
    );

    public record OllamaStatus(boolean online, String url, List<String> modelle) {}

    public OllamaService(
            @Value("${ollama.url}") String ollamaUrl,
            @Value("${ollama.model}") String defaultModel) {
        this.ollamaUrl = ollamaUrl.trim();
        this.defaultModel = defaultModel.trim();
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public String getDefaultModel() {
        return defaultModel;
    }

    public String getOllamaUrl() {
        return ollamaUrl;
    }

    /**
     * Prueft die Erreichbarkeit von Ollama und liest ueber /api/tags alle installierten Modelle aus.
     */
    public OllamaStatus pruefeStatusUndModelle() {
        String tagsUrl = baueTagsUrl();
        Set<String> gefundeneModelle = new LinkedHashSet<>();
        boolean online = false;

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(tagsUrl))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                online = true;
                Matcher matcher = TAG_NAME_PATTERN.matcher(response.body());
                while (matcher.find()) {
                    String name = matcher.group(1).trim();
                    if (!name.isEmpty()) {
                        gefundeneModelle.add(name);
                    }
                }
            }
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            online = false;
        }

        if (gefundeneModelle.isEmpty() && !defaultModel.isBlank()) {
            gefundeneModelle.add(defaultModel);
        }

        return new OllamaStatus(online, ollamaUrl, new ArrayList<>(gefundeneModelle));
    }

    private String baueTagsUrl() {
        int apiIndex = ollamaUrl.indexOf("/api/");
        if (apiIndex != -1) {
            return ollamaUrl.substring(0, apiIndex) + "/api/tags";
        }
        return ollamaUrl.endsWith("/") ? ollamaUrl + "api/tags" : ollamaUrl + "/api/tags";
    }

    /**
     * Abwaertskompatibler Aufruf mit Standard-Niveau "2 - Mittel".
     */
    public String[] generiereAufgabeMitLoesung(String thema, String modell, List<String> bisherigeAufgaben) {
        return generiereAufgabeMitLoesung(thema, "2 - Mittel", modell, bisherigeAufgaben);
    }

    /**
     * Liefert String[2]: [0] = Aufgabentext, [1] = Musterloesung
     */
    public String[] generiereAufgabeMitLoesung(String thema, String niveau, String modell, List<String> bisherigeAufgaben) {
        String aktivesModell = (modell == null || modell.isBlank()) ? defaultModel : modell.trim();
        String aktivesNiveau = (niveau == null || niveau.isBlank()) ? "2 - Mittel" : niveau.trim();
        String historieText = bisherigeAufgaben.isEmpty()
                ? "Keine"
                : String.join(" | ", bisherigeAufgaben);
        String szenario = SZENARIEN.get(ThreadLocalRandom.current().nextInt(SZENARIEN.size()));
        String niveauAnweisung = baueNiveauAnweisung(aktivesNiveau);
        String strukturRegel = baueStrukturRegel(thema);

        String prompt = """
                Du bist ein Java-Ausbilder fuer Fachinformatiker (IHK).
                Erfinde EINE kurze, praezise Java-Programmieraufgabe auf Deutsch.
                - Fachthema: "%s"
                - Schwierigkeitsstufe: "%s" (%s)
                - Anwendungsszenario: "%s"
                - %s

                Antworte EXAKT in dieser Struktur (ohne Markdown-Sternchen **):

                Aufgabe:
                [Maximal 3 bis 4 kurze, klare deutsche Saetze zur Aufgabenstellung inklusive Methodenname, Parametertypen und Rueckgabetyp.]

                ===MUSTERLOESUNG===
                ```java
                [Hier nur der vollstaendige, kompilierbare Java-Code der Loesung]
                ```

                Strikte Regeln:
                - Schreibe im Teil vor ===MUSTERLOESUNG=== KEINE Beispiele, KEINE Klasse Main, KEINE main-Methode und KEINE Codebloecke.
                - Halte den Aufgabentext kurz (unter 85 Woerter), damit danach genug Platz fuer ===MUSTERLOESUNG=== bleibt.
                - Verwende durchgehend deutsche Bezeichner (Methoden- und Variablennamen auf Deutsch).
                - JEDE Anforderung und JEDER Parameter aus der Aufgabenstellung MUSS in der Musterloesung vollstaendig verarbeitet werden (keine ungenutzten Parameter oder trivialen Einzeiler!).
                - Thema "%s" und Niveau "%s" strikt einhalten.
                - Wiederhole keine dieser bisherigen Aufgaben: %s
                """.formatted(thema, aktivesNiveau, niveauAnweisung, szenario, strukturRegel, thema, aktivesNiveau, historieText);

        String antwort = sendeAnOllama(aktivesModell, prompt, 1200, 0.45);
        if (antwort != null && !antwort.isBlank()) {
            String[] getrennt = trenneAufgabeUndLoesung(antwort);
            if (getrennt[1].startsWith("// Keine separate Musterloesung")) {
                String nachgelieferteLoesung = generiereMusterloesungZuAufgabe(getrennt[0], aktivesModell);
                if (!nachgelieferteLoesung.isBlank()) {
                    getrennt[1] = nachgelieferteLoesung;
                }
            }
            return getrennt;
        }

        return holeFallback(thema);
    }

    private String generiereMusterloesungZuAufgabe(String aufgabentext, String modell) {
        String prompt = """
                Schreibe NUR die kompilierbare, vollstaendige Java-Musterloesung fuer folgende Aufgabe (alle Parameter muessen sinnvoll verarbeitet werden, keine Erklaerung, keine main-Methode, kein Scanner):

                %s

                Antworte ausschliesslich mit einem ```java ... ``` Codeblock.
                """.formatted(aufgabentext);

        String antwort = sendeAnOllama(modell, prompt, 700, 0.15);
        if (antwort == null || antwort.isBlank()) {
            return "";
        }
        return bereinigeCodeBlock(antwort);
    }

    private String baueStrukturRegel(String thema) {
        String norm = thema.toLowerCase(Locale.ROOT);
        if (norm.contains("vererbung") || norm.contains("abstrakt") || norm.contains("interface")) {
            return "Fordere eine kompakte Vererbungs- oder Interface-Struktur (z. B. Basisklasse oder Interface plus eine abgeleitete Klasse mit Konstruktor und ueberschriebener Methode, ohne Scanner und ohne main-Methode).";
        }
        if (norm.contains("oop") || norm.contains("kapselung") || norm.contains("konstruktor")) {
            return "Fordere EINE kompakte Java-Klasse mit privaten Attributen, Konstruktor, Gettern/Settern (Kapselung) und 1 bis 2 fachlichen Methoden (ohne Scanner und ohne main-Methode).";
        }
        if (norm.contains("generics")) {
            return "Fordere eine typsichere generische Java-Klasse oder generische Methode mit Typparameter <T> (ohne Scanner und ohne main-Methode).";
        }
        if (norm.contains("exception")) {
            return "Fordere eine Methode mit gezielter Fehlerbehandlung (try-catch oder throw IllegalArgumentException / eigene Exception-Klasse bei ungueltigen Werten, ohne Scanner und ohne main-Methode).";
        }
        if (norm.contains("kontrollstrukturen") || norm.contains("schleifen")) {
            return "Fordere genau EINE statische Java-Methode mit Parametern und Rueckgabewert, deren Loesung zwingend eine Schleife (for/while) und Verzweigungen (if/else) benoetigt – erfinde KEINE eigenen Klassen, KEINEN Scanner und KEINE main-Methode.";
        }
        return "Fordere genau EINE statische Java-Methode mit Parametern und Rueckgabewert – erfinde KEINE eigenen Klassen, KEINE inneren Klassen, KEINE Listen von Objekten, KEINEN Scanner und KEINE main-Methode.";
    }

    private String baueNiveauAnweisung(String niveau) {
        String norm = niveau.toLowerCase(Locale.ROOT);
        if (norm.contains("leicht")) {
            return "Einfache Grundlogik mit 1 Schleife oder 1 bis 2 Verzweigungen, nur primitive Datentypen oder String/Array.";
        } else if (norm.contains("ihk")) {
            return "Praxisnahe IHK-Abschlusspruefungsaufgabe (AP2) mit fachlicher Logik, mehreren Bedingungen und Pruefung typischer Randfaelle wie null oder leeren Eingaben.";
        } else if (norm.contains("schwer")) {
            return "Anspruchsvolle Aufgabe mit mehrstufiger Fachlogik, verschachtelten Kontrollstrukturen oder mehrteiliger Datenauswertung bzw. OOP-Zusammenwirken.";
        }
        return "Solide Uebungsaufgabe mittlerer Komplexitaet mit 2 bis 3 zusammenhaengenden Verarbeitungsschritten und ueblichen Randfaellen.";
    }

    private String[] trenneAufgabeUndLoesung(String rohtext) {
        Matcher matcher = LOESUNG_TRENNER.matcher(rohtext);
        if (matcher.find()) {
            String aufgabe = bereinigeAufgabentext(rohtext.substring(0, matcher.start()));
            String loesung = bereinigeCodeBlock(rohtext.substring(matcher.end()));
            if (!loesung.isBlank()) {
                return new String[]{aufgabe, loesung};
            }
        }

        int letztesEnde = rohtext.lastIndexOf("```");
        if (letztesEnde > 20) {
            int letzterStart = rohtext.lastIndexOf("```", letztesEnde - 1);
            if (letzterStart > 20) {
                String aufgabe = bereinigeAufgabentext(rohtext.substring(0, letzterStart));
                String loesung = bereinigeCodeBlock(rohtext.substring(letzterStart, letztesEnde + 3));
                if (!loesung.isBlank()) {
                    return new String[]{aufgabe, loesung};
                }
            }
        }

        return new String[]{
                bereinigeAufgabentext(rohtext),
                "// Keine separate Musterloesung vom Modell erkannt."
        };
    }

    private String bereinigeAufgabentext(String text) {
        return text
                .replace("**", "")
                .replaceAll("```[a-zA-Z]*\\s*", "")
                .replace("```", "")
                .replace("`", "")
                .trim();
    }

    private String bereinigeCodeBlock(String code) {
        String bereinigt = code.trim();
        int ersterFence = bereinigt.indexOf("```");
        if (ersterFence != -1) {
            int zeilenEnde = bereinigt.indexOf('\n', ersterFence);
            int zweiterFence = (zeilenEnde != -1) ? bereinigt.indexOf("```", zeilenEnde) : -1;
            if (zeilenEnde != -1 && zweiterFence != -1) {
                bereinigt = bereinigt.substring(zeilenEnde + 1, zweiterFence).trim();
            } else {
                bereinigt = bereinigt.replaceAll("^```[a-zA-Z]*\\s*", "")
                        .replaceAll("```\\s*$", "")
                        .trim();
            }
        }
        return bereinigt;
    }

    public String pruefeLoesung(String aufgabe, String musterloesung, String userCode, String modell) {
        String aktivesModell = (modell == null || modell.isBlank()) ? defaultModel : modell.trim();

        String prompt = """
                Du bist ein strenger, aber fairer Java-Ausbilder (IHK).
                Bewerte die Loesung eines Azubis anhand der Aufgabenstellung und der Referenz-Musterloesung auf Deutsch (maximal 3 Saetze, ohne Markdown-Sternchen).

                Aufgabenstellung:
                %s

                Referenz-Musterloesung (nur zur Orientierung, andere gleichwertige Java-Loesungen sind ebenfalls voll gueltig):
                %s

                Eingereichter Code des Azubis:
                %s

                Wichtige Bewertungsregeln:
                - Wenn der Code alle Anforderungen der Aufgabenstellung erfuellt (auch wenn er der Musterloesung entspricht oder sauber anders geloest ist), bestaetige kurz, dass die Loesung korrekt und vollstaendig ist.
                - Erfinde KEINE widerspruechlichen oder unnoetigen Aenderungsvorschlaege (z. B. Datentypen aendern, die in der Aufgabe vorgegeben waren).
                - Gib nur dann einen konkreten Hinweis, wenn wirklich etwas fehlt oder ein Syntax-/Logikfehler vorliegt.
                """.formatted(aufgabe, musterloesung, userCode);

        String feedback = sendeAnOllama(aktivesModell, prompt, 240, 0.1);
        if (feedback != null && !feedback.isBlank()) {
            return feedback.replace("**", "").trim();
        }
        return "Offline-Hinweis: Ollama ist gerade nicht erreichbar. Vergleiche deinen Code bitte direkt mit der aufklappbaren Musterloesung.";
    }

    private String sendeAnOllama(String model, String prompt, int maxTokens, double temperature) {
        String jsonPayload = """
                {
                    "model": "%s",
                    "prompt": "%s",
                    "stream": false,
                    "keep_alive": "10m",
                    "options": {
                        "num_predict": %d,
                        "num_ctx": 2048,
                        "temperature": %s,
                        "repeat_penalty": 1.18
                    }
                }
                """.formatted(
                escapeJson(model),
                escapeJson(prompt),
                maxTokens,
                String.format(Locale.US, "%.2f", temperature)
        );

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(ollamaUrl))
                    .timeout(Duration.ofMinutes(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                return extrahiereResponseFeld(response.body());
            } else {
                System.err.println("Ollama HTTP-Fehler " + response.statusCode() + ": " + response.body());
            }
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            System.err.println("Ollama Verbindungsfehler (" + e.getMessage() + "), nutze Fallback.");
        }
        return null;
    }

    private String[] holeFallback(String thema) {
        String[][] pool = {
                {
                        "Schreibe eine Methode berechneDurchschnitt(int[] werte), die den Durchschnitt aller Zahlen im uebergebenen Array berechnet und als double zurueckgibt. Ist das Array null oder leer, soll 0.0 zurueckgegeben werden.",
                        """
                        public static double berechneDurchschnitt(int[] werte) {
                            if (werte == null || werte.length == 0) return 0.0;
                            int summe = 0;
                            for (int w : werte) {
                                summe += w;
                            }
                            return (double) summe / werte.length;
                        }
                        """
                },
                {
                        "Schreibe eine Methode zaehleGeradeZahlen(int[] zahlen), die alle geraden Zahlen im uebergebenen Array zaehlt und die Gesamtanzahl als int zurueckgibt.",
                        """
                        public static int zaehleGeradeZahlen(int[] zahlen) {
                            int anzahl = 0;
                            for (int z : zahlen) {
                                if (z % 2 == 0) {
                                    anzahl++;
                                }
                            }
                            return anzahl;
                        }
                        """
                },
                {
                        "Schreibe eine Methode kehreUm(String text), die einen uebergebenen String zeichenweise umkehrt und das Ergebnis als String zurueckgibt. Wird null uebergeben, soll ebenfalls null zurueckgegeben werden.",
                        """
                        public static String kehreUm(String text) {
                            if (text == null) return null;
                            return new StringBuilder(text).reverse().toString();
                        }
                        """
                }
        };

        int idx = ThreadLocalRandom.current().nextInt(pool.length);
        return new String[]{
                "(Offline-Fallback – Thema: " + thema + ")\n" + pool[idx][0],
                pool[idx][1]
        };
    }

    private String extrahiereResponseFeld(String json) {
        int keyIndex = json.indexOf("\"response\"");
        if (keyIndex == -1) return "";

        int colonIndex = json.indexOf(':', keyIndex + 10);
        if (colonIndex == -1) return "";

        int startQuote = json.indexOf('"', colonIndex + 1);
        if (startQuote == -1) return "";

        StringBuilder ergebnis = new StringBuilder();
        boolean escaped = false;

        for (int i = startQuote + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (escaped) {
                switch (c) {
                    case 'n' -> ergebnis.append('\n');
                    case 'r' -> ergebnis.append('\r');
                    case 't' -> ergebnis.append('\t');
                    case '"' -> ergebnis.append('"');
                    case '\\' -> ergebnis.append('\\');
                    case 'u' -> {
                        if (i + 4 < json.length()) {
                            String hex = json.substring(i + 1, i + 5);
                            try {
                                ergebnis.append((char) Integer.parseInt(hex, 16));
                                i += 4;
                            } catch (NumberFormatException e) {
                                ergebnis.append("\\u").append(hex);
                                i += 4;
                            }
                        }
                    }
                    default -> ergebnis.append(c);
                }
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '"') {
                break;
            } else {
                ergebnis.append(c);
            }
        }
        return ergebnis.toString().trim();
    }

    private String escapeJson(String text) {
        return text
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r\n", "\\n")
                .replace("\n", "\\n")
                .replace("\t", "\\t");
    }
}