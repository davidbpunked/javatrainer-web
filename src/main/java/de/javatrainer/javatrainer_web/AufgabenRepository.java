package de.javatrainer.javatrainer_web;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class AufgabenRepository {

    private final String dbUrl;

    public AufgabenRepository(@Value("${sqlite.url:jdbc:sqlite:javatrainer.db}") String dbUrl) {
        this.dbUrl = dbUrl;
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("SQLite-JDBC-Treiber nicht im Classpath gefunden!", e);
        }
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(dbUrl);
    }

    @PostConstruct
    public void initDatenbank() {
        String createSql = """
                CREATE TABLE IF NOT EXISTS aufgaben (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    thema TEXT NOT NULL,
                    niveau TEXT NOT NULL,
                    aufgabentext TEXT NOT NULL,
                    musterloesung TEXT NOT NULL,
                    eigener_code TEXT NOT NULL,
                    ki_feedback TEXT NOT NULL,
                    geloest INTEGER NOT NULL DEFAULT 0
                );
                """;

        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(createSql);

            if (zaehleAufgaben() == 0) {
                erstelleStartAufgabe();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Fehler beim Initialisieren der SQLite-Datenbank: " + e.getMessage(), e);
        }
    }

    private void erstelleStartAufgabe() {
        speichereNeueAufgabe(new Aufgabe(
                null,
                "OOP: Vererbung, Abstrakte Klassen & Interfaces",
                "2 - Mittel",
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
        ));
    }

    public int zaehleAufgaben() {
        String sql = "SELECT COUNT(*) FROM aufgaben";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new RuntimeException("Fehler beim Zaehlen der Aufgaben", e);
        }
    }

    public List<Aufgabe> findeAlle() {
        String sql = "SELECT id, thema, niveau, aufgabentext, musterloesung, eigener_code, ki_feedback, geloest FROM aufgaben ORDER BY id ASC";
        List<Aufgabe> liste = new ArrayList<>();

        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                liste.add(mapRow(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Fehler beim Laden aller Aufgaben", e);
        }
        return liste;
    }

    public Optional<Aufgabe> findeNachId(Long id) {
        String sql = "SELECT id, thema, niveau, aufgabentext, musterloesung, eigener_code, ki_feedback, geloest FROM aufgaben WHERE id = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setLong(1, id);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Fehler beim Laden der Aufgabe ID " + id, e);
        }
        return Optional.empty();
    }

    public Aufgabe speichereNeueAufgabe(Aufgabe aufgabe) {
        String sql = """
                INSERT INTO aufgaben (thema, niveau, aufgabentext, musterloesung, eigener_code, ki_feedback, geloest)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setString(1, aufgabe.getThema());
            pstmt.setString(2, aufgabe.getNiveau());
            pstmt.setString(3, aufgabe.getAufgabentext());
            pstmt.setString(4, aufgabe.getMusterloesung());
            pstmt.setString(5, aufgabe.getEigenerCode());
            pstmt.setString(6, aufgabe.getKiFeedback() == null ? "" : aufgabe.getKiFeedback());
            pstmt.setInt(7, aufgabe.isGeloest() ? 1 : 0);
            pstmt.executeUpdate();

            try (ResultSet keys = pstmt.getGeneratedKeys()) {
                if (keys.next()) {
                    aufgabe.setId(keys.getLong(1));
                }
            }
            return aufgabe;
        } catch (SQLException e) {
            throw new RuntimeException("Fehler beim Speichern einer neuen Aufgabe", e);
        }
    }

    public void aktualisiereBearbeitung(Long id, String eigenerCode, String kiFeedback, boolean geloest) {
        String sql = """
                UPDATE aufgaben
                SET eigener_code = ?, ki_feedback = ?, geloest = ?
                WHERE id = ?
                """;

        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, eigenerCode);
            pstmt.setString(2, kiFeedback == null ? "" : kiFeedback);
            pstmt.setInt(3, geloest ? 1 : 0);
            pstmt.setLong(4, id);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Fehler beim Aktualisieren der Aufgabe ID " + id, e);
        }
    }

    public void loescheNachId(Long id) {
        String sql = "DELETE FROM aufgaben WHERE id = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setLong(1, id);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Fehler beim Loeschen der Aufgabe ID " + id, e);
        }
    }

    /**
     * DANGER ZONE: Loescht alle gespeicherten Aufgaben, setzt den ID-Zaehler zurueck
     * und legt wieder die Startaufgabe mit ID 1 an.
     */
    public void datenbankZuruecksetzen() {
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.executeUpdate("DELETE FROM aufgaben");
            stmt.executeUpdate("DELETE FROM sqlite_sequence WHERE name = 'aufgaben'");
        } catch (SQLException e) {
            throw new RuntimeException("Fehler beim Zuruecksetzen der SQLite-Datenbank", e);
        }
        erstelleStartAufgabe();
    }

    private Aufgabe mapRow(ResultSet rs) throws SQLException {
        Aufgabe a = new Aufgabe(
                rs.getLong("id"),
                rs.getString("thema"),
                rs.getString("niveau"),
                rs.getString("aufgabentext"),
                rs.getString("musterloesung")
        );
        a.setEigenerCode(rs.getString("eigener_code"));
        a.setKiFeedback(rs.getString("ki_feedback"));
        a.setGeloest(rs.getInt("geloest") == 1);
        return a;
    }
}