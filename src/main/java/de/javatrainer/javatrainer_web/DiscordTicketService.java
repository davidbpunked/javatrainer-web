package de.javatrainer.javatrainer_web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

@Service
public class DiscordTicketService {

    private final String webhookUrl;
    private final HttpClient client;

    public DiscordTicketService(@Value("${discord.webhook.url:}") String webhookUrl) {
        this.webhookUrl = webhookUrl == null ? "" : webhookUrl.trim();
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public boolean istKonfiguriert() {
        return !webhookUrl.isBlank();
    }

    public boolean sendeTicket(Aufgabe aufgabe, String modell, String testerName, String kommentar) {
        if (!istKonfiguriert()) {
            System.err.println("Discord-Webhook ist nicht konfiguriert (discord.webhook.url fehlt).");
            return false;
        }

        String absender = (testerName == null || testerName.isBlank()) ? "Anonym" : testerName.trim();
        String grund = (kommentar == null || kommentar.isBlank()) ? "Kein Kommentar angegeben." : kommentar.trim();
        String aktivesModell = (modell == null || modell.isBlank()) ? "Unbekannt" : modell.trim();

        String aufgabeText = kuerze(aufgabe.getAufgabentext(), 950);
        String musterText = "```java\n" + kuerze(aufgabe.getMusterloesung(), 900) + "\n```";
        String userCodeText = (aufgabe.getEigenerCode() == null || aufgabe.getEigenerCode().isBlank())
                ? "_Kein Code eingegeben_"
                : "```java\n" + kuerze(aufgabe.getEigenerCode(), 900) + "\n```";
        String feedbackText = (aufgabe.getKiFeedback() == null || aufgabe.getKiFeedback().isBlank())
                ? "_Noch kein KI-Feedback_"
                : kuerze(aufgabe.getKiFeedback(), 950);

        String jsonPayload = """
                {
                  "username": "JavaTrainer Ticket-Bot",
                  "embeds": [
                    {
                      "title": "🐛 Neues Tester-Ticket (Aufgabe #%d)",
                      "color": 14264731,
                      "timestamp": "%s",
                      "fields": [
                        { "name": "Tester", "value": "%s", "inline": true },
                        { "name": "KI-Modell", "value": "%s", "inline": true },
                        { "name": "Thema & Niveau", "value": "%s (%s)", "inline": false },
                        { "name": "Gemeldetes Problem", "value": "%s", "inline": false },
                        { "name": "Aufgabenstellung", "value": "%s", "inline": false },
                        { "name": "Musterlösung", "value": "%s", "inline": false },
                        { "name": "Eingereichter Code", "value": "%s", "inline": false },
                        { "name": "KI-Feedback", "value": "%s", "inline": false }
                      ]
                    }
                  ]
                }
                """.formatted(
                aufgabe.getId(),
                Instant.now().toString(),
                escapeJson(kuerze(absender, 100)),
                escapeJson(kuerze(aktivesModell, 100)),
                escapeJson(aufgabe.getThema()),
                escapeJson(aufgabe.getNiveau()),
                escapeJson(kuerze(grund, 950)),
                escapeJson(aufgabeText),
                escapeJson(musterText),
                escapeJson(userCodeText),
                escapeJson(feedbackText)
        );

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(webhookUrl))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonPayload, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return true;
            }
            System.err.println("Discord-Webhook HTTP-Fehler " + response.statusCode() + ": " + response.body());
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            System.err.println("Discord-Webhook Verbindungsfehler: " + e.getMessage());
        }
        return false;
    }

    private String kuerze(String text, int maxLen) {
        if (text == null) return "";
        String trimmed = text.trim();
        if (trimmed.length() <= maxLen) return trimmed;
        return trimmed.substring(0, maxLen - 3) + "...";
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