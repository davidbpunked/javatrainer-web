package de.javatrainer.javatrainer_web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class OllamaService {

    private final String ollamaUrl;
    private final String defaultModel;
    private final HttpClient client;

    private final ConcurrentHashMap<String, LaufendeAnfrage> laufendeAnfragen = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> vorabAbgebrochen = new ConcurrentHashMap<>();
    private static final long VORAB_TTL_MS = Duration.ofMinutes(2).toMillis();

    public static class AnfrageAbgebrochenException extends RuntimeException {
        public AnfrageAbgebrochenException(String message) {
            super(message);
        }
    }

    private static final class LaufendeAnfrage {
        private final AtomicBoolean abgebrochen = new AtomicBoolean(false);
        private volatile CompletableFuture<?> future;
        private volatile InputStream inputStream;

        boolean istAbgebrochen() {
            return abgebrochen.get();
        }

        void setFuture(CompletableFuture<?> future) {
            this.future = future;
            if (abgebrochen.get() && future != null) {
                future.cancel(true);
            }
        }

        void setInputStream(InputStream inputStream) {
            this.inputStream = inputStream;
            if (abgebrochen.get() && inputStream != null) {
                try {
                    inputStream.close();
                } catch (IOException ignored) {
                }
            }
        }

        void abbrechen() {
            abgebrochen.set(true);
            CompletableFuture<?> laufendesFuture = this.future;
            if (laufendesFuture != null) {
                laufendesFuture.cancel(true);
            }
            InputStream aktiverStream = this.inputStream;
            if (aktiverStream != null) {
                try {
                    aktiverStream.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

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
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public String getDefaultModel() {
        return defaultModel;
    }

    public String getOllamaUrl() {
        return ollamaUrl;
    }

    private LaufendeAnfrage registriereAnfrage(String requestId) {
        bereinigeVorabAbgebrochen();
        LaufendeAnfrage anfrage = new LaufendeAnfrage();
        if (requestId != null && !requestId.isBlank()) {
            laufendeAnfragen.put(requestId, anfrage);
            if (vorabAbgebrochen.remove(requestId) != null) {
                anfrage.abbrechen();
            }
        }
        return anfrage;
    }

    private void beendeAnfrage(String requestId) {
        if (requestId != null && !requestId.isBlank()) {
            laufendeAnfragen.remove(requestId);
        }
    }

    public boolean brecheAnfrageAb(String requestId) {
        if (requestId == null || requestId.isBlank()) {
            return false;
        }
        bereinigeVorabAbgebrochen();
        LaufendeAnfrage anfrage = laufendeAnfragen.get(requestId);
        if (anfrage != null) {
            anfrage.abbrechen();
            return true;
        }
        vorabAbgebrochen.put(requestId, System.currentTimeMillis());
        anfrage = laufendeAnfragen.get(requestId);
        if (anfrage != null) {
            vorabAbgebrochen.remove(requestId);
            anfrage.abbrechen();
            return true;
        }
        return false;
    }

    private void bereinigeVorabAbgebrochen() {
        long jetzt = System.currentTimeMillis();
        vorabAbgebrochen.entrySet().removeIf(e -> (jetzt - e.getValue()) > VORAB_TTL_MS);
    }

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

    public String[] generiereAufgabeMitLoesung(String thema, String modell, List<String> bisherigeAufgaben) {
        return generiereAufgabeMitLoesung(thema, "2 - Mittel", modell, bisherigeAufgaben, null);
    }

    public String[] generiereAufgabeMitLoesung(String thema, String niveau, String modell, List<String> bisherigeAufgaben) {
        return generiereAufgabeMitLoesung(thema, niveau, modell, bisherigeAufgaben, null);
    }

    public String[] generiereAufgabeMitLoesung(String thema, String niveau, String modell, List<String> bisherigeAufgaben, String requestId) {
        String aktivesModell = (modell == null || modell.isBlank()) ? defaultModel : modell.trim();
        String aktivesNiveau = (niveau == null || niveau.isBlank()) ? "2 - Mittel" : niveau.trim();
        String historieText = bisherigeAufgaben.isEmpty()
                ? "Keine"
                : String.join(" | ", bisherigeAufgaben);
        String szenario = SZENARIEN.get(ThreadLocalRandom.current().nextInt(SZENARIEN.size()));
        String niveauAnweisung = baueNiveauAnweisung(aktivesNiveau);
        String strukturRegel = baueStrukturRegel(thema);

        String prompt = """
                Du bist ein praeziser Java-Ausbilder fuer Fachinformatiker (IHK).
                Erstelle EINE eindeutige, vollstaendig spezifizierte Java-Programmieraufgabe auf Deutsch.
- Fachthema: "%s"
- Schwierigkeitsstufe: "%s" (%s)
- Anwendungsszenario: "%s"
- %s

                Antworte EXAKT in dieser Struktur (ohne Markdown-Sternchen **):

                Aufgabe:
                [3 bis 5 klare deutsche Saetze: Nenne exakt den Methodennamen bzw. Klassennamen, alle Parametertypen mit Bedeutung, den genauen Rueckgabetyp sowie JEDEN Sonderfall/Rueckgabewert bei ungueltigen Eingaben.]

                ===MUSTERLOESUNG===
                ```java
                [Hier nur der vollstaendige, kompilierbare Java-Code der Loesung]
                ```

                Strikte Regeln (UNBEDINGT EINHALTEN):
1. Schreibe vor ===MUSTERLOESUNG=== KEINE Beispiele, KEINE Klasse Main, KEINE main-Methode und KEINE Codebloecke.
2. Halte den Aufgabentext kompakt (ca. 45 bis 95 Woerter), aber nenne JEDE Anforderung explizit im Aufgabentext.
3. DECKUNGSGLEICHHEIT: Die Musterlösung darf NICHTS tun, was nicht ausdruecklich im Aufgabentext verlangt wurde! Erfinde in der Musterloesung KEINE ungefragten System.out.println-Ausgaben, KEINE ungefragten Fehlerwerte (wie return -1) und KEINE zusaetzliche Wrapper-Klasse, wenn nur eine statische Methode verlangt wurde.
4. Umgekehrt MUSS jeder im Aufgabentext genannte Parameter und jeder genannte Sonderfall in der Musterloesung vollstaendig umgesetzt sein.
5. Verwende durchgehend deutsche Bezeichner (Methoden-, Klassen- und Variablennamen auf Deutsch).
6. Thema "%s" und Niveau "%s" strikt einhalten.
7. Wiederhole keine dieser bisherigen Aufgaben: %s
                """.formatted(thema, aktivesNiveau, niveauAnweisung, szenario, strukturRegel, thema, aktivesNiveau, historieText);

        LaufendeAnfrage anfrage = registriereAnfrage(requestId);
        try {
            String antwort = sendeAnOllama(aktivesModell, prompt, 1200, 0.35, anfrage);
            if (anfrage.istAbgebrochen()) {
                throw new AnfrageAbgebrochenException("Anfrage wurde vom Nutzer abgebrochen.");
            }
            if (antwort != null && !antwort.isBlank()) {
                String[] getrennt = trenneAufgabeUndLoesung(antwort);
                if (getrennt[1].startsWith("// Keine separate Musterloesung")) {
                    if (anfrage.istAbgebrochen()) {
                        throw new AnfrageAbgebrochenException("Anfrage wurde vom Nutzer abgebrochen.");
                    }
                    String nachgelieferteLoesung = generiereMusterloesungZuAufgabe(getrennt[0], aktivesModell, anfrage);
                    if (!nachgelieferteLoesung.isBlank()) {
                        getrennt[1] = nachgelieferteLoesung;
                    }
                }
                return getrennt;
            }
            return holeFallback(thema);
        } finally {
            beendeAnfrage(requestId);
        }
    }

    private String generiereMusterloesungZuAufgabe(String aufgabentext, String modell, LaufendeAnfrage anfrage) {
        String prompt = """
                Schreibe NUR die kompilierbare, vollstaendige Java-Musterloesung fuer folgende Aufgabe.
                Setze exakt alle im Text genannten Anforderungen und Parameter um — erfinde KEINE zusaetzlichen Ausgaben (System.out.println), keine Wrapper-Klassen (falls nicht verlangt), keine main-Methode und keinen Scanner:

                %s

                Antworte ausschliesslich mit einem ```java ... ``` Codeblock.
                """.formatted(aufgabentext);

        String antwort = sendeAnOllama(modell, prompt, 700, 0.1, anfrage);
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
        return pruefeLoesung(aufgabe, musterloesung, userCode, modell, null);
    }

    public String pruefeLoesung(String aufgabe, String musterloesung, String userCode, String modell, String requestId) {
        String aktivesModell = (modell == null || modell.isBlank()) ? defaultModel : modell.trim();

        String prompt = """
                Du bist ein strenger, aber fairer Java-Ausbilder (IHK).
                Bewerte die Loesung eines Azubis anhand der Aufgabenstellung auf Deutsch (maximal 3 kurze Saetze, ohne Markdown-Sternchen und ohne Codebloecke).

                Aufgabenstellung:
                %s

                Referenz-Musterloesung (nur zur Orientierung):
                %s

                Eingereichter Code des Azubis:
                %s

                Wichtige Bewertungsregeln:
1. Pruefe zuerst Signatur und Syntax: Stimmen Methodenname, Parametertypen und Rueckgabetyp (z. B. double statt void bei return-Wert) und kompilierbares Java? Falls nicht, benenne diesen Fehler direkt.
2. Bewerte NUR Anforderungen, die ausdruecklich in der Aufgabenstellung stehen. Bemängle NIEMALS fehlende Ausgaben (System.out.println) oder Sonderfaelle, die in der Aufgabenstellung gar nicht verlangt wurden.
3. Wenn alle Anforderungen der Aufgabenstellung korrekt und kompilierbar erfuellt sind, bestaetige kurz, dass die Loesung korrekt ist.
                """.formatted(aufgabe, musterloesung, userCode);

        LaufendeAnfrage anfrage = registriereAnfrage(requestId);
        try {
            String feedback = sendeAnOllama(aktivesModell, prompt, 240, 0.1, anfrage);
            if (anfrage.istAbgebrochen()) {
                throw new AnfrageAbgebrochenException("Anfrage wurde vom Nutzer abgebrochen.");
            }
            if (feedback != null && !feedback.isBlank()) {
                return feedback.replace("**", "").trim();
            }
            return "Offline-Hinweis: Ollama ist gerade nicht erreichbar. Vergleiche deinen Code bitte direkt mit der aufklappbaren Musterloesung.";
        } finally {
            beendeAnfrage(requestId);
        }
    }

    private String sendeAnOllama(String model, String prompt, int maxTokens, double temperature, LaufendeAnfrage anfrage) {
        if (anfrage.istAbgebrochen()) {
            throw new AnfrageAbgebrochenException("Anfrage wurde vom Nutzer abgebrochen.");
        }

        String jsonPayload = """
                {
                    "model": "%s",
                    "prompt": "%s",
                    "stream": true,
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

            CompletableFuture<HttpResponse<InputStream>> future =
                    client.sendAsync(request, HttpResponse.BodyHandlers.ofInputStream());
            anfrage.setFuture(future);

            HttpResponse<InputStream> response;
            try {
                response = future.get();
            } catch (CancellationException e) {
                if (anfrage.istAbgebrochen()) {
                    throw new AnfrageAbgebrochenException("Anfrage wurde vom Nutzer abgebrochen.");
                }
                System.err.println("Ollama Anfrage wurde abgebrochen.");
                return null;
            } catch (ExecutionException e) {
                if (anfrage.istAbgebrochen()) {
                    throw new AnfrageAbgebrochenException("Anfrage wurde vom Nutzer abgebrochen.");
                }
                Throwable cause = e.getCause() != null ? e.getCause() : e;
                System.err.println("Ollama Verbindungsfehler (" + cause.getMessage() + "), nutze Fallback.");
                return null;
            } catch (InterruptedException e) {
                if (anfrage.istAbgebrochen()) {
                    throw new AnfrageAbgebrochenException("Anfrage wurde vom Nutzer abgebrochen.");
                }
                Thread.currentThread().interrupt();
                System.err.println("Ollama Anfrage unterbrochen (" + e.getMessage() + "), nutze Fallback.");
                return null;
            }

            try (InputStream bodyStream = response.body()) {
                anfrage.setInputStream(bodyStream);
                if (anfrage.istAbgebrochen()) {
                    throw new AnfrageAbgebrochenException("Anfrage wurde vom Nutzer abgebrochen.");
                }

                if (response.statusCode() == 200) {
                    StringBuilder gesamtAntwort = new StringBuilder();
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(bodyStream, StandardCharsets.UTF_8))) {
                        String zeile;
                        while ((zeile = reader.readLine()) != null) {
                            if (anfrage.istAbgebrochen()) {
                                throw new AnfrageAbgebrochenException("Anfrage wurde vom Nutzer abgebrochen.");
                            }
                            if (zeile.isBlank()) {
                                continue;
                            }
                            String chunk = extrahiereResponseFeld(zeile, false);
                            if (!chunk.isEmpty()) {
                                gesamtAntwort.append(chunk);
                            }
                        }
                    }
                    if (anfrage.istAbgebrochen()) {
                        throw new AnfrageAbgebrochenException("Anfrage wurde vom Nutzer abgebrochen.");
                    }
                    return gesamtAntwort.toString().trim();
                } else {
                    String fehlerBody = new String(bodyStream.readAllBytes(), StandardCharsets.UTF_8);
                    System.err.println("Ollama HTTP-Fehler " + response.statusCode() + ": " + fehlerBody);
                }
            }
        } catch (IOException e) {
            if (anfrage.istAbgebrochen()) {
                throw new AnfrageAbgebrochenException("Anfrage wurde vom Nutzer abgebrochen.");
            }
            System.err.println("Ollama Verbindungsfehler (" + e.getMessage() + "), nutze Fallback.");
        } finally {
            anfrage.setInputStream(null);
            anfrage.setFuture(null);
        }
        return null;
    }

    private String[] holeFallback(String thema) {
        String[][] pool = {
                {
                        "Schreibe eine statische Methode berechneDurchschnitt(int[] werte), die den Durchschnitt aller Zahlen im uebergebenen Array berechnet und als double zurueckgibt. Ist das Array null oder leer, soll 0.0 zurueckgegeben werden.",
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
                        "Schreibe eine statische Methode zaehleGeradeZahlen(int[] zahlen), die alle geraden Zahlen im uebergebenen Array zaehlt und die Gesamtanzahl als int zurueckgibt. Ist das Array null, soll 0 zurueckgegeben werden.",
                        """
                        public static int zaehleGeradeZahlen(int[] zahlen) {
                            if (zahlen == null) return 0;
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
                        "Schreibe eine statische Methode kehreUm(String text), die einen uebergebenen String zeichenweise umkehrt und das Ergebnis als String zurueckgibt. Wird null uebergeben, soll ebenfalls null zurueckgegeben werden.",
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

    private String extrahiereResponseFeld(String json, boolean trimmen) {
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
        return trimmen ? ergebnis.toString().trim() : ergebnis.toString();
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