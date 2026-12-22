package ma.estk.gridlock3d.io;

import ma.estk.gridlock3d.model.Board;
import ma.estk.gridlock3d.model.Level;
import ma.estk.gridlock3d.model.World;
import ma.estk.gridlock3d.util.Constants;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Analyseur du format texte {@code .lvl} décrit dans le cahier des charges.
 */
public final class LevelParser {

    private LevelParser() {}

    public static Level parse(String resourcePath) {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        try (InputStream in = cl.getResourceAsStream(resourcePath)) {
            if (in == null) {
                throw new IllegalStateException("Fichier de niveau introuvable : " + resourcePath);
            }
            return parse(in, resourcePath);
        } catch (IOException | LevelFormatException e) {
            throw new IllegalStateException("Erreur de chargement du niveau " + resourcePath + " : " + e.getMessage(), e);
        }
    }

    public static Level parse(Path path) throws IOException, LevelFormatException {
        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return parse(reader, path.toString());
        }
    }

    public static Level parse(InputStream in, String sourceName) throws IOException, LevelFormatException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            return parse(reader, sourceName);
        }
    }

    public static Level parseString(String content, String sourceName) throws LevelFormatException {
        try (BufferedReader reader = new BufferedReader(new StringReader(content))) {
            return parse(reader, sourceName);
        } catch (IOException e) {
            throw new LevelFormatException("Erreur de lecture interne : " + e.getMessage(), e);
        }
    }

    public static Level parse(Reader rawReader, String sourceName) throws IOException, LevelFormatException {
        BufferedReader reader = (rawReader instanceof BufferedReader br) ? br : new BufferedReader(rawReader);

        Integer id = null;
        String name = null;
        World world = null;
        Integer star3 = null;
        Integer star2 = null;
        boolean readingGrid = false;
        List<String> gridRows = new ArrayList<>(Board.SIZE);

        String line;
        int lineNum = 0;
        while ((line = reader.readLine()) != null) {
            lineNum++;
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            if (readingGrid) {
                if (trimmed.length() != Board.SIZE) {
                    throw new LevelFormatException(
                            sourceName + " ligne " + lineNum + " : chaque ligne de grille doit faire 6 caractères.");
                }
                gridRows.add(trimmed);
                if (gridRows.size() == Board.SIZE) {
                    readingGrid = false;
                }
                continue;
            }

            if (trimmed.equalsIgnoreCase("grid:")) {
                readingGrid = true;
                continue;
            }

            int colon = trimmed.indexOf(':');
            if (colon < 0) {
                throw new LevelFormatException(
                        sourceName + " ligne " + lineNum + " : syntaxe attendue 'clé: valeur', reçu '" + trimmed + "'.");
            }
            String key = trimmed.substring(0, colon).trim().toLowerCase();
            String value = trimmed.substring(colon + 1).trim();

            switch (key) {
                case "id" -> id = parsePositiveInt(value, "id", sourceName, lineNum);
                case "name" -> name = value;
                case "world" -> {
                    try {
                        world = World.fromString(value);
                    } catch (IllegalArgumentException e) {
                        throw new LevelFormatException(sourceName + " ligne " + lineNum + " : " + e.getMessage(), e);
                    }
                }
                case "star3" -> star3 = parsePositiveInt(value, "star3", sourceName, lineNum);
                case "star2" -> star2 = parsePositiveInt(value, "star2", sourceName, lineNum);
                default -> throw new LevelFormatException(
                        sourceName + " ligne " + lineNum + " : clé inconnue '" + key + "'.");
            }
        }

        if (id == null) throw new LevelFormatException(sourceName + " : champ 'id:' manquant.");
        if (name == null || name.isEmpty()) throw new LevelFormatException(sourceName + " : champ 'name:' manquant.");
        if (world == null) throw new LevelFormatException(sourceName + " : champ 'world:' manquant.");
        if (star3 == null) throw new LevelFormatException(sourceName + " : champ 'star3:' manquant.");
        if (star2 == null) throw new LevelFormatException(sourceName + " : champ 'star2:' manquant.");
        if (star2 < star3) {
            throw new LevelFormatException(sourceName + " : star2 (" + star2 + ") doit être ≥ star3 (" + star3 + ").");
        }
        if (gridRows.size() != Board.SIZE) {
            throw new LevelFormatException(
                    sourceName + " : la grille doit contenir 6 lignes (trouvé : " + gridRows.size() + ").");
        }

        StringBuilder grid36 = new StringBuilder(Board.SIZE * Board.SIZE);
        for (String row : gridRows) {
            grid36.append(row);
        }

        Board board;
        try {
            board = Board.fromGridString(grid36.toString());
        } catch (IllegalArgumentException e) {
            throw new LevelFormatException(sourceName + " : grille invalide — " + e.getMessage(), e);
        }

        return new Level(id, name, world, star3, star2, board, -1, sourceName);
    }

    private static int parsePositiveInt(String raw, String field, String sourceName, int lineNum)
            throws LevelFormatException {
        try {
            int val = Integer.parseInt(raw);
            if (val <= 0) {
                throw new LevelFormatException(
                        sourceName + " ligne " + lineNum + " : '" + field + "' doit être > 0.");
            }
            return val;
        } catch (NumberFormatException e) {
            throw new LevelFormatException(
                    sourceName + " ligne " + lineNum + " : entier invalide pour '" + field + "' : " + raw, e);
        }
    }
}
