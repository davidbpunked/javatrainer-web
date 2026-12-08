package de.javatrainer.javatrainer_web;

public class Aufgabe {

    private Long id;
    private String thema;
    private String niveau;
    private String aufgabentext;
    private String musterloesung;
    private String eigenerCode;
    private String kiFeedback;
    private boolean geloest;

    public Aufgabe(Long id, String thema, String aufgabentext, String musterloesung) {
        this(id, thema, "Grundlagen", aufgabentext, musterloesung);
    }

    public Aufgabe(Long id, String thema, String niveau, String aufgabentext, String musterloesung) {
        this.id = id;
        this.thema = thema;
        this.niveau = (niveau == null || niveau.isBlank()) ? "Grundlagen" : niveau;
        this.aufgabentext = aufgabentext;
        this.musterloesung = musterloesung;
        this.eigenerCode = "// Schreibe hier deine Java-Loesung...\n";
        this.kiFeedback = "";
        this.geloest = false;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getThema() {
        return thema;
    }

    public void setThema(String thema) {
        this.thema = thema;
    }

    public String getNiveau() {
        return niveau;
    }

    public void setNiveau(String niveau) {
        this.niveau = niveau;
    }

    public String getAufgabentext() {
        return aufgabentext;
    }

    public void setAufgabentext(String aufgabentext) {
        this.aufgabentext = aufgabentext;
    }

    public String getMusterloesung() {
        return musterloesung;
    }

    public void setMusterloesung(String musterloesung) {
        this.musterloesung = musterloesung;
    }

    public String getEigenerCode() {
        return eigenerCode;
    }

    public void setEigenerCode(String eigenerCode) {
        this.eigenerCode = eigenerCode;
    }

    public String getKiFeedback() {
        return kiFeedback;
    }

    public void setKiFeedback(String kiFeedback) {
        this.kiFeedback = kiFeedback;
    }

    public boolean isGeloest() {
        return geloest;
    }

    public void setGeloest(boolean geloest) {
        this.geloest = geloest;
    }
}