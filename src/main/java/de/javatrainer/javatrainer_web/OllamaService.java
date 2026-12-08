package de.javatrainer.javatrainer_web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class OllamaService {

    private final String ollamaUrl;
    private final String defaultModel;
    private final HttpClient client;

    // Erkennt ---LOESUNG---, **LOESUNG:**, ### Lösung:, Musterlösung: usw.
    private static final Pattern LOESUNG_TRENNER = Pattern.compile(
            "(?im)^\\s*(?:[-#*]{2,}\\s*(?:MUSTER)?L(?:Ö|OE)SUNG\\s*[-#*:]*"
                    + "|\\*{0,2}(?:MUSTER)?L(?:Ö|OE)SUNG\\s*:?\\*{0,2})\\s*$"
    );

    public OllamaService(
            @Value("${ollama.url}") String ollamaUrl,
            @Value("${ollama.model}") String defaultModel) {
        this.ollamaUrl = ollamaUrl.trim();
        this.defaultModel = defaultModel.trim();
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public String getDefaultModel() {
        return defaultModel;
    }

    public String getOllamaUrl() {
        return ollamaUrl;
    }

    /**
     * Liefert String[2]: [0] = Aufgabentext, [1] = Musterloesung
     */
    public String[] generiereAufgabeMitLoesung(String thema, String modell, List<String> bisherigeAufgaben) {
        String aktivesModell = (modell == null || modell.isBlank()) ? defaultModel : modell.trim();
        String historieText = bisherigeAufgaben.isEmpty()
                ? "Keine"
                : String.join(" | ", bisherigeAufgaben);

        String prompt = """
                Du bist ein erfahrener Java-Ausbilder fuer Fachinformatiker (IHK).
                Erstelle EINE kompakte, praxisnahe Java-Programmieraufgabe auf Deutsch, die sich AUSSCHLIESSLICH um das gewaehlte Thema "%s" dreht.
                Halte dich strikt an dieses Ausgabeformat ohne Markdown-Sternchen (**):

                Aufgabe:
                <Maximal 4 Saetze oder 3 kurze Stichpunkte: klare Aufgabenbeschreibung mit genau einer Methode oder Klasse und einem kurzen Eingabe-/Ausgabe-Beispiel>

                ---LOESUNG---
                <Nur der reine, kompilierbare Java-Code der Musterloesung, ohne Erklaerungstext>

                Strikte Regeln:
                - Die Aufgabe MUSS fachlich zum Thema "%s" passen (erstelle z. B. keine reine Getter/Setter-Klassenaufgabe, wenn Schleifen, Arrays oder Exceptions gewaehlt wurden).
                - Liste NIEMALS einzelne Getter- oder Setter-Methoden nacheinander auf.
                - Halte den Aufgabentext kurz (unter 80 Woerter), damit genug Platz fuer ---LOESUNG--- bleibt.
                - Wiederhole keine dieser Aufgaben: %s
                - Schreibe vor ---LOESUNG--- KEINEN Java-Code.
                """.formatted(thema, thema, historieText);

        String antwort = sendeAnOllama(aktivesModell, prompt, 850, 0.35);
        if (antwort != null && !antwort.isBlank()) {
            return trenneAufgabeUndLoesung(antwort);
        }

        return holeFallback(thema);
    }

    private String[] trenneAufgabeUndLoesung(String rohtext) {
        Matcher matcher = LOESUNG_TRENNER.matcher(rohtext);
        if (matcher.find()) {
            String aufgabe = bereinigeAufgabentext(rohtext.substring(0, matcher.start()));
            String loesung = bereinigeCodeBlock(rohtext.substring(matcher.end()));
            return new String[]{aufgabe, loesung};
        }

        // Fallback, falls das Modell direkt einen ```java Block ohne Ueberschrift anhaengt
        int codeStart = rohtext.indexOf("```");
        if (codeStart > 20) {
            String aufgabe = bereinigeAufgabentext(rohtext.substring(0, codeStart));
            String loesung = bereinigeCodeBlock(rohtext.substring(codeStart));
            return new String[]{aufgabe, loesung};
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
            System.err.println("Ollama Verbindungsfehler (" + e.getMessage() + "), nutze Fallback.");
        }
        return null;
    }

    private String[] holeFallback(String thema) {
        String[][] pool = {
                {
                        "Schreibe eine Methode berechneDurchschnitt(int[] werte), die den Durchschnitt aller Zahlen im Array berechnet und als double zurueckgibt. Beispiel: {10, 20, 30} -> 20.0",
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
                        "Schreibe eine Methode zaehleGeradeZahlen(int[] zahlen), die alle geraden Zahlen im Array zaehlt und das Ergebnis als int zurueckgibt. Beispiel: {3, 4, 7, 8, 10} -> 3",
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
                        "Schreibe eine Methode kehreUm(String text), die einen uebergebenen String zeichenweise umkehrt und zurueckgibt. Beispiel: \"Java\" -> \"avaJ\"",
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