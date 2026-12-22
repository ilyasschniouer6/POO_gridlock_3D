package ma.estk.gridlock3d.model;

import java.util.Objects;

/**
 * Définition immuable d'un niveau de jeu (métadonnées + plateau initial).
 */
public final class Level {

    public final int id;
    private final String name;
    public final World world;
    private final int star3Sec;
    private final int star2Sec;
    public final Board board;
    private final int optimalMoves;
    private final String sourcePath;

    public Level(int id, String name, World world, int star3Sec, int star2Sec,
                 Board initialBoard, int optimalMoves, String sourcePath) {
        if (star3Sec <= 0 || star2Sec < star3Sec) {
            throw new IllegalArgumentException(
                    "Seuils d'étoiles invalides : star3=" + star3Sec + ", star2=" + star2Sec);
        }
        this.id = id;
        this.name = Objects.requireNonNull(name, "name").trim();
        this.world = Objects.requireNonNull(world, "world");
        this.star3Sec = star3Sec;
        this.star2Sec = star2Sec;
        this.board = Objects.requireNonNull(initialBoard, "initialBoard").copy();
        this.optimalMoves = optimalMoves;
        this.sourcePath = sourcePath == null ? "" : sourcePath;
    }

    public Level withOptimalMoves(int newOptimalMoves) {
        return new Level(id, name, world, star3Sec, star2Sec, board, newOptimalMoves, sourcePath);
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public World getWorld() {
        return world;
    }

    public int getStar3Sec() {
        return star3Sec;
    }

    public int getStar2Sec() {
        return star2Sec;
    }

    public Board getInitialBoard() {
        return board.copy();
    }

    public int getOptimalMoves() {
        return optimalMoves;
    }

    public String getSourcePath() {
        return sourcePath;
    }
}
