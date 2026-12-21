package ma.estk.gridlock3d.solver;

import ma.estk.gridlock3d.model.Board;
import ma.estk.gridlock3d.model.Move;
import ma.estk.gridlock3d.util.Constants;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Queue;

/**
 * Solveur optimal par parcours en largeur (BFS) utilisant un encodage {@code long} 3 bits/véhicule.
 * Garantit de trouver le plus court chemin en nombre de coups (un glissement de 1 à n cases = 1 coup).
 */
public class BfsSolver implements Solver {

    private record ParentEdge(long parentState, int vehicleIndex, int delta) {}

    @Override
    public Optional<Solution> solve(Board initialBoard) {
        Objects.requireNonNull(initialBoard, "initialBoard");
        if (initialBoard.getTargetCar() == null) {
            return Optional.empty();
        }
        if (initialBoard.isSolved()) {
            return Optional.of(new Solution(List.of()));
        }

        Layout layout = new Layout(initialBoard);
        long startState = layout.encode(initialBoard);

        Queue<Long> queue = new ArrayDeque<>();
        Map<Long, ParentEdge> visited = new HashMap<>(4096);
        queue.add(startState);
        visited.put(startState, null);

        int n = layout.vehicleCount();
        int[] grid = new int[Board.SIZE * Board.SIZE];

        while (!queue.isEmpty()) {
            long state = queue.poll();

            if (layout.isSolvedState(state)) {
                return Optional.of(reconstruct(state, visited, layout));
            }

            // Reconstruire la grille d'occupation 6x6 à partir de l'état 64 bits
            Arrays.fill(grid, -1);
            for (int i = 0; i < n; i++) {
                int pos = Layout.getAxisPos(state, i);
                int len = layout.length(i);
                int fixed = layout.fixedCoord(i);
                if (layout.isHorizontal(i)) {
                    int base = fixed * Board.SIZE;
                    for (int k = 0; k < len; k++) {
                        grid[base + pos + k] = i;
                    }
                } else {
                    for (int k = 0; k < len; k++) {
                        grid[(pos + k) * Board.SIZE + fixed] = i;
                    }
                }
            }

            // Générer tous les déplacements continus possibles (1..n cases = 1 coup)
            for (int i = 0; i < n; i++) {
                int pos = Layout.getAxisPos(state, i);
                int len = layout.length(i);
                int fixed = layout.fixedCoord(i);
                boolean horiz = layout.isHorizontal(i);

                // Glissements négatifs (gauche ou haut)
                for (int d = -1; pos + d >= 0; d--) {
                    int checkCell = horiz
                            ? fixed * Board.SIZE + (pos + d)
                            : (pos + d) * Board.SIZE + fixed;
                    if (grid[checkCell] != -1) {
                        break;
                    }
                    long nextState = Layout.withAxisPos(state, i, pos + d);
                    if (!visited.containsKey(nextState)) {
                        visited.put(nextState, new ParentEdge(state, i, d));
                        if (layout.isSolvedState(nextState)) {
                            return Optional.of(reconstruct(nextState, visited, layout));
                        }
                        queue.add(nextState);
                    }
                }

                // Glissements positifs (droite ou bas)
                for (int d = 1; pos + len - 1 + d < Board.SIZE; d++) {
                    int checkCell = horiz
                            ? fixed * Board.SIZE + (pos + len - 1 + d)
                            : (pos + len - 1 + d) * Board.SIZE + fixed;
                    if (grid[checkCell] != -1) {
                        break;
                    }
                    long nextState = Layout.withAxisPos(state, i, pos + d);
                    if (!visited.containsKey(nextState)) {
                        visited.put(nextState, new ParentEdge(state, i, d));
                        if (layout.isSolvedState(nextState)) {
                            return Optional.of(reconstruct(nextState, visited, layout));
                        }
                        queue.add(nextState);
                    }
                }
            }
        }

        return Optional.empty();
    }

    private Solution reconstruct(long goalState, Map<Long, ParentEdge> visited, Layout layout) {
        List<Move> moves = new ArrayList<>();
        long curr = goalState;
        ParentEdge edge = visited.get(curr);
        while (edge != null) {
            moves.add(new Move(layout.vehicleId(edge.vehicleIndex()), edge.delta()));
            curr = edge.parentState();
            edge = visited.get(curr);
        }
        Collections.reverse(moves);
        return new Solution(moves);
    }
}
