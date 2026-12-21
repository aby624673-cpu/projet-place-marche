package com.placemarche.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// Trace dans un fichier journal : alertes de stock, e-mails et SMS simulés
public final class Journal {

    private static final Path FICHIER = Paths.get("journal.log");
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private Journal() {
    }

    public static synchronized void ecrire(String message) {
        // Un message ne doit jamais pouvoir forger de fausses lignes de journal (injection de saut de ligne)
        String propre = message == null ? "" : message.replaceAll("[\\r\\n\\t]+", " ");
        String ligne = LocalDateTime.now().format(FORMAT) + " " + propre + System.lineSeparator();
        try {
            Files.writeString(FICHIER, ligne, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.err.println("Journal indisponible : " + e.getMessage());
        }
    }
}
