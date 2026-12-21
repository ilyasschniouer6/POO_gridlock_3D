package ma.estk.gridlock3d.io;

import ma.estk.gridlock3d.model.Board;
import ma.estk.gridlock3d.model.Level;
import ma.estk.gridlock3d.util.Constants;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Sérialise un niveau {@link Level} vers le format lisible {@code .lvl}.
 */
public final class LevelWriter {

    private LevelWriter() {}

    public static String toLvlString(Level level) {
        StringBuilder sb = new StringBuilder();
        sb.append("# gridlock level v1\n");
        sb.append(String.format("id: %02d%n", level.getId()));
        sb.append("name: ").append(level.getName()).append('\n');
        sb.append("world: ").append(level.getWorld().name()).append('\n');
        sb.append("star3: ").append(level.getStar3Sec()).append('\n');
        sb.append("star2: ").append(level.getStar2Sec()).append('\n');
        sb.append("grid:\n");
        String grid36 = level.getInitialBoard().toGridString();
        for (int r = 0; r < Board.SIZE; r++) {
            sb.append(grid36, r * Board.SIZE, (r + 1) * Board.SIZE).append('\n');
        }
        return sb.toString();
    }

    public static void write(Level level, Path destination) throws IOException {
        if (destination.getParent() != null) {
            Files.createDirectories(destination.getParent());
        }
        Files.writeString(destination, toLvlString(level), StandardCharsets.UTF_8);
    }

    public static void writeCustom(String name, Board board, Path destination) throws IOException {
        Level temp = new Level(1, name, ma.estk.gridlock3d.model.World.GARDEN, 30, 60, board, -1, destination.toString());
        write(temp, destination);
    }
}
