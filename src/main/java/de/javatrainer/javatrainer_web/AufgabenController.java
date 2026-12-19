package de.javatrainer.javatrainer_web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Map;

@Controller
public class AufgabenController {

    private final OllamaService ollamaService;
    private final AufgabenRepository aufgabenRepository;
    private final DiscordTicketService discordTicketService;
    private Long ausgewaehlteId = null;
    private String ausgewaehltesNiveau = "2 - Mittel";
    private String ausgewaehltesModell;

    private static final List<String> THEMEN = List.of(
            "Elementare Datentypen & Sprachelemente",
            "Kontrollstrukturen (if-Abfragen & Schleifen)",
            "Arrays",
            "Methoden",
            "OOP: Klassen, Konstruktoren, static & Kapselung",
            "OOP: Vererbung, Abstrakte Klassen & Interfaces",
            "Generics",
            "Exception Handling (try-catch & eigene Exceptions)"
    );

    private static final List<String> NIVEAUS = List.of(
            "1 - Leicht",
            "2 - Mittel",
            "3 - IHK-Prüfungsniveau",
            "4 - Schwer"
    );

    public AufgabenController(
            OllamaService ollamaService,
            AufgabenRepository aufgabenRepository,
            DiscordTicketService discordTicketService) {
        this.ollamaService = ollamaService;
        this.aufgabenRepository = aufgabenRepository;
        this.discordTicketService = discordTicketService;
        this.ausgewaehltesModell = ollamaService.getDefaultModel();
    }

    // READ: Hauptseite mit optionalem Themenfilter anzeigen
    @GetMapping("/")
    public String index(
            @RequestParam(required = false) Long id,
            @RequestParam(required = false, defaultValue = "ALLE") String filter,
            Model model) {

        if (id != null) {
            ausgewaehlteId = id;
        }

        List<Aufgabe> alleAufgaben = aufgabenRepository.findeAlle();
        List<Aufgabe> gefilterteAufgaben = "ALLE".equals(filter)
                ? alleAufgaben
                : alleAufgaben.stream().filter(a -> a.getThema().equals(filter)).toList();

        Aufgabe aktuelleAufgabe = gefilterteAufgaben.stream()
                .filter(a -> a.getId().equals(ausgewaehlteId))
                .findFirst()
                .orElse(gefilterteAufgaben.isEmpty() ? null : gefilterteAufgaben.get(gefilterteAufgaben.size() - 1));

        if (aktuelleAufgabe != null) {
            ausgewaehlteId = aktuelleAufgabe.getId();
        }

        long anzahlGeloest = alleAufgaben.stream().filter(Aufgabe::isGeloest).count();
        OllamaService.OllamaStatus ollamaStatus = ollamaService.pruefeStatusUndModelle();

        List<String> verfuegbareModelle = ollamaStatus.modelle();
        if (!verfuegbareModelle.contains(ausgewaehltesModell) && !verfuegbareModelle.isEmpty()) {
            ausgewaehltesModell = verfuegbareModelle.get(0);
        }

        model.addAttribute("themen", THEMEN);
        model.addAttribute("niveaus", NIVEAUS);
        model.addAttribute("aktuellesNiveau", ausgewaehltesNiveau);
        model.addAttribute("aufgaben", gefilterteAufgaben);
        model.addAttribute("gesamtAnzahl", alleAufgaben.size());
        model.addAttribute("aktuelleAufgabe", aktuelleAufgabe);
        model.addAttribute("aktiverFilter", filter);
        model.addAttribute("anzahlGeloest", anzahlGeloest);
        model.addAttribute("defaultModel", ausgewaehltesModell);
        model.addAttribute("ollamaUrl", ollamaService.getOllamaUrl());
        model.addAttribute("ollamaOnline", ollamaStatus.online());
        model.addAttribute("verfuegbareModelle", verfuegbareModelle);
        model.addAttribute("ticketAktiv", discordTicketService.istKonfiguriert());

        return "index";
    }

    // LIVE-CHECK: Ollama-Status und installierte Modelle fuer den Refresh-Button im Header
    @GetMapping("/api/ollama/status")
    @ResponseBody
    public OllamaService.OllamaStatus ollamaStatus() {
        return ollamaService.pruefeStatusUndModelle();
    }

    // ABBRUCH: Laufende Ollama-Anfrage (Generieren oder Pruefen) serverseitig abbrechen
    @PostMapping("/api/ollama/abbrechen")
    @ResponseBody
    public Map<String, Object> ollamaAbbrechen(@RequestParam String requestId) {
        boolean laufendGefunden = ollamaService.brecheAnfrageAb(requestId);
        return Map.of("abgebrochen", true, "laufendGefunden", laufendGefunden);
    }

    // CREATE: Neue Aufgabe per Ollama generieren und in SQLite speichern
    @PostMapping("/aufgaben/neu")
    public String neueAufgabe(
            @RequestParam(required = false) String thema,
            @RequestParam(defaultValue = "2 - Mittel") String niveau,
            @RequestParam(required = false) String modell,
            @RequestParam(required = false) String requestId,
            RedirectAttributes redirectAttributes) {

        String aktivesThema = (thema == null || thema.isBlank()) ? THEMEN.get(0) : thema.trim();
        this.ausgewaehltesNiveau = (niveau == null || niveau.isBlank()) ? "2 - Mittel" : niveau.trim();
        if (modell != null && !modell.isBlank()) {
            this.ausgewaehltesModell = modell.trim();
        }

        List<String> historie = aufgabenRepository.findeAlle().stream()
                .map(a -> a.getThema() + " (" + a.getNiveau() + "): " + a.getAufgabentext().lines().findFirst().orElse(""))
                .toList();

        try {
            String[] generiert = ollamaService.generiereAufgabeMitLoesung(
                    aktivesThema,
                    this.ausgewaehltesNiveau,
                    ausgewaehltesModell,
                    historie,
                    requestId
            );
            Aufgabe neu = aufgabenRepository.speichereNeueAufgabe(
                    new Aufgabe(null, aktivesThema, this.ausgewaehltesNiveau, generiert[0], generiert[1])
            );
            ausgewaehlteId = neu.getId();
        } catch (OllamaService.AnfrageAbgebrochenException e) {
            return "redirect:/";
        }

        redirectAttributes.addAttribute("filter", "ALLE");
        return "redirect:/";
    }

    // UPDATE: Code, Status und optional KI-Check in SQLite speichern
    @PostMapping("/aufgaben/{id}/speichern")
    public String speichern(
            @PathVariable Long id,
            @RequestParam String eigenerCode,
            @RequestParam(defaultValue = "false") boolean geloest,
            @RequestParam(defaultValue = "save") String aktion,
            @RequestParam(required = false) String modell,
            @RequestParam(required = false) String requestId,
            @RequestParam(defaultValue = "ALLE") String filter,
            RedirectAttributes redirectAttributes) {

        if (modell != null && !modell.isBlank()) {
            this.ausgewaehltesModell = modell.trim();
        }
        String pruefModell = this.ausgewaehltesModell;

        try {
            aufgabenRepository.findeNachId(id).ifPresent(a -> {
                String aktuellesFeedback = a.getKiFeedback();
                if ("check".equals(aktion)) {
                    aktuellesFeedback = ollamaService.pruefeLoesung(
                            a.getAufgabentext(),
                            a.getMusterloesung(),
                            eigenerCode,
                            pruefModell,
                            requestId
                    );
                }
                aufgabenRepository.aktualisiereBearbeitung(id, eigenerCode, aktuellesFeedback, geloest);
            });
        } catch (OllamaService.AnfrageAbgebrochenException e) {
            redirectAttributes.addAttribute("filter", filter);
            return "redirect:/";
        }

        ausgewaehlteId = id;
        redirectAttributes.addAttribute("filter", filter);
        return "redirect:/";
    }

    // TICKET: Aufgabe, Musterloesung & Tester-Kommentar an Discord-Webhook senden
    @PostMapping("/aufgaben/{id}/melden")
    public String melden(
            @PathVariable Long id,
            @RequestParam(defaultValue = "") String testerName,
            @RequestParam(defaultValue = "") String kommentar,
            @RequestParam(required = false) String modell,
            @RequestParam(defaultValue = "ALLE") String filter,
            RedirectAttributes redirectAttributes) {

        String verwendetesModell = (modell != null && !modell.isBlank()) ? modell.trim() : this.ausgewaehltesModell;

        aufgabenRepository.findeNachId(id).ifPresent(a -> {
            boolean gesendet = discordTicketService.sendeTicket(a, verwendetesModell, testerName, kommentar);
            if (gesendet) {
                redirectAttributes.addFlashAttribute("systemMeldung", "Ticket zu Aufgabe #" + id + " wurde an Discord gesendet. Danke fürs Testen!");
            } else {
                redirectAttributes.addFlashAttribute("fehlerMeldung", "Ticket konnte nicht gesendet werden (bitte Discord-Webhook-Konfiguration prüfen).");
            }
        });

        ausgewaehlteId = id;
        redirectAttributes.addAttribute("filter", filter);
        return "redirect:/";
    }

    // DELETE: Einzelne Aufgabe aus SQLite entfernen
    @PostMapping("/aufgaben/{id}/loeschen")
    public String loeschen(
            @PathVariable Long id,
            @RequestParam(defaultValue = "ALLE") String filter,
            RedirectAttributes redirectAttributes) {

        aufgabenRepository.loescheNachId(id);
        if (id.equals(ausgewaehlteId)) {
            List<Aufgabe> verbleibende = aufgabenRepository.findeAlle();
            ausgewaehlteId = verbleibende.isEmpty() ? null : verbleibende.get(verbleibende.size() - 1).getId();
        }
        redirectAttributes.addAttribute("filter", filter);
        return "redirect:/";
    }

    // DANGER ZONE: Gesamte SQLite-Datenbank nach expliziter RESET-Bestaetigung zuruecksetzen
    @PostMapping("/datenbank/reset")
    public String datenbankZuruecksetzen(
            @RequestParam(defaultValue = "") String bestaetigung,
            RedirectAttributes redirectAttributes) {

        if ("RESET".equals(bestaetigung.trim())) {
            aufgabenRepository.datenbankZuruecksetzen();
            ausgewaehlteId = 1L;
            redirectAttributes.addFlashAttribute("systemMeldung", "Datenbank wurde komplett zurückgesetzt (Startzustand wiederhergestellt).");
        }
        redirectAttributes.addAttribute("filter", "ALLE");
        return "redirect:/";
    }
}