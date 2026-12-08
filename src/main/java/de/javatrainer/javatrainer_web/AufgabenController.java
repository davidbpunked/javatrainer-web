package de.javatrainer.javatrainer_web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

@Controller
public class AufgabenController {

    private final OllamaService ollamaService;
    private final List<Aufgabe> aufgaben = new ArrayList<>();
    private final AtomicLong idGenerator = new AtomicLong(1);
    private Long ausgewaehlteId = null;
    private String ausgewaehltesNiveau = "Grundlagen";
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
            "Einsteiger",
            "Grundlagen",
            "IHK-Prüfungsniveau",
            "Fortgeschritten"
    );

    public AufgabenController(OllamaService ollamaService) {
        this.ollamaService = ollamaService;
        this.ausgewaehltesModell = ollamaService.getDefaultModel();

        Aufgabe start = new Aufgabe(
                idGenerator.getAndIncrement(),
                "Vererbung und Interfaces",
                "Grundlagen",
                "Erstelle eine Klasse Student, die von Person erbt, eine private Matrikelnummer (String) speichert und diese im Konstruktor initialisiert.",
                """
                public class Student extends Person {
                    private String matrikelnummer;

                    public Student(String name, String matrikelnummer) {
                        super(name);
                        this.matrikelnummer = matrikelnummer;
                    }
                }
                """
        );
        aufgaben.add(start);
        ausgewaehlteId = start.getId();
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

        List<Aufgabe> gefilterteAufgaben = "ALLE".equals(filter)
                ? aufgaben
                : aufgaben.stream().filter(a -> a.getThema().equals(filter)).toList();

        Aufgabe aktuelleAufgabe = gefilterteAufgaben.stream()
                .filter(a -> a.getId().equals(ausgewaehlteId))
                .findFirst()
                .orElse(gefilterteAufgaben.isEmpty() ? null : gefilterteAufgaben.get(gefilterteAufgaben.size() - 1));

        if (aktuelleAufgabe != null) {
            ausgewaehlteId = aktuelleAufgabe.getId();
        }

        long anzahlGeloest = aufgaben.stream().filter(Aufgabe::isGeloest).count();

        model.addAttribute("themen", THEMEN);
        model.addAttribute("niveaus", NIVEAUS);
        model.addAttribute("aktuellesNiveau", ausgewaehltesNiveau);
        model.addAttribute("aufgaben", gefilterteAufgaben);
        model.addAttribute("gesamtAnzahl", aufgaben.size());
        model.addAttribute("aktuelleAufgabe", aktuelleAufgabe);
        model.addAttribute("aktiverFilter", filter);
        model.addAttribute("anzahlGeloest", anzahlGeloest);
        model.addAttribute("defaultModel", ausgewaehltesModell);
        model.addAttribute("ollamaUrl", ollamaService.getOllamaUrl());

        return "index";
    }

    // CREATE: Neue Aufgabe per Ollama generieren
    @PostMapping("/aufgaben/neu")
    public String neueAufgabe(
            @RequestParam String thema,
            @RequestParam(defaultValue = "Grundlagen") String niveau,
            @RequestParam(required = false) String modell,
            RedirectAttributes redirectAttributes) {

        this.ausgewaehltesNiveau = niveau;
        if (modell != null && !modell.isBlank()) {
            this.ausgewaehltesModell = modell.trim();
        }

        List<String> historie = aufgaben.stream()
                .map(a -> a.getThema() + " (" + a.getNiveau() + "): " + a.getAufgabentext().lines().findFirst().orElse(""))
                .toList();

        String[] generiert = ollamaService.generiereAufgabeMitLoesung(thema, niveau, ausgewaehltesModell, historie);
        Aufgabe neu = new Aufgabe(idGenerator.getAndIncrement(), thema, niveau, generiert[0], generiert[1]);
        aufgaben.add(neu);
        ausgewaehlteId = neu.getId();

        redirectAttributes.addAttribute("filter", "ALLE");
        return "redirect:/";
    }

    // UPDATE: Code, Status und optional KI-Check speichern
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

        aufgaben.stream()
                .filter(a -> a.getId().equals(id))
                .findFirst()
                .ifPresent(a -> {
                    a.setEigenerCode(eigenerCode);
                    a.setGeloest(geloest);
                    if ("check".equals(aktion)) {
                        String feedback = ollamaService.pruefeLoesung(
                                a.getAufgabentext(),
                                a.getMusterloesung(),
                                eigenerCode,
                                pruefModell
                        );
                        a.setKiFeedback(feedback);
                    }
                });

        ausgewaehlteId = id;
        redirectAttributes.addAttribute("filter", filter);
        return "redirect:/";
    }

    // DELETE: Aufgabe aus der Historie entfernen
    @PostMapping("/aufgaben/{id}/loeschen")
    public String loeschen(
            @PathVariable Long id,
            @RequestParam(defaultValue = "ALLE") String filter,
            RedirectAttributes redirectAttributes) {

        aufgaben.removeIf(a -> a.getId().equals(id));
        if (id.equals(ausgewaehlteId)) {
            ausgewaehlteId = aufgaben.isEmpty() ? null : aufgaben.get(aufgaben.size() - 1).getId();
        }
        redirectAttributes.addAttribute("filter", filter);
        return "redirect:/";
    }
}