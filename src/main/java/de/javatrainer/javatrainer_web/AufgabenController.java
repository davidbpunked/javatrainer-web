package de.javatrainer.javatrainer_web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class AufgabenController {

    private final OllamaService ollamaService;
    private final AufgabenRepository aufgabenRepository;
    private Long ausgewaehlteId = null;
    private String ausgewaehltesNiveau = "2 - Mittel";
    private String ausgewaehltesModell;

    private static final List<String> THEMEN = List.of(
            "Schleifen und Bedingungen",
            "Arrays und ArrayList",
            "Strings und Methoden",
            "OOP: Klassen und Kapselung",
            "Vererbung und Interfaces",
            "Exception-Handling (try-catch)",
            "HashMap und Collections",
            "Java NIO File-I/O"
    );

    private static final List<String> NIVEAUS = List.of(
            "1 - Leicht",
            "2 - Mittel",
            "3 - IHK-Prüfungsniveau",
            "4 - Schwer"
    );

    public AufgabenController(OllamaService ollamaService, AufgabenRepository aufgabenRepository) {
        this.ollamaService = ollamaService;
        this.aufgabenRepository = aufgabenRepository;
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

        return "index";
    }

    // CREATE: Neue Aufgabe per Ollama generieren und in SQLite speichern
    @PostMapping("/aufgaben/neu")
    public String neueAufgabe(
            @RequestParam String thema,
            @RequestParam(defaultValue = "2 - Mittel") String niveau,
            @RequestParam(required = false) String modell,
            RedirectAttributes redirectAttributes) {

        this.ausgewaehltesNiveau = niveau;
        if (modell != null && !modell.isBlank()) {
            this.ausgewaehltesModell = modell.trim();
        }

        List<String> historie = aufgabenRepository.findeAlle().stream()
                .map(a -> a.getThema() + " (" + a.getNiveau() + "): " + a.getAufgabentext().lines().findFirst().orElse(""))
                .toList();

        String[] generiert = ollamaService.generiereAufgabeMitLoesung(thema, niveau, ausgewaehltesModell, historie);
        Aufgabe neu = aufgabenRepository.speichereNeueAufgabe(
                new Aufgabe(null, thema, niveau, generiert[0], generiert[1])
        );
        ausgewaehlteId = neu.getId();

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
            @RequestParam(defaultValue = "ALLE") String filter,
            RedirectAttributes redirectAttributes) {

        String pruefModell = (modell != null && !modell.isBlank()) ? modell.trim() : ausgewaehltesModell;

        aufgabenRepository.findeNachId(id).ifPresent(a -> {
            String aktuellesFeedback = a.getKiFeedback();
            if ("check".equals(aktion)) {
                aktuellesFeedback = ollamaService.pruefeLoesung(
                        a.getAufgabentext(),
                        a.getMusterloesung(),
                        eigenerCode,
                        pruefModell
                );
            }
            aufgabenRepository.aktualisiereBearbeitung(id, eigenerCode, aktuellesFeedback, geloest);
        });

        ausgewaehlteId = id;
        redirectAttributes.addAttribute("filter", filter);
        return "redirect:/";
    }

    // DELETE: Aufgabe aus SQLite entfernen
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
}