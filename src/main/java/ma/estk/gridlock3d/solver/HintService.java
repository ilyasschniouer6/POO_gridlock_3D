package ma.estk.gridlock3d.solver;

import ma.estk.gridlock3d.model.Board;
import ma.estk.gridlock3d.model.Move;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Service asynchrone d'indices (touche H) exécutant le BFS dans un thread séparé
 * et renvoyant le résultat sur le thread principal via le dispatcher fourni
 * (typiquement {@code app::enqueue} côté jMonkeyEngine).
 */
public class HintService implements AutoCloseable {

    private final Solver solver;
    private final ExecutorService executor;

    public HintService() {
        this(new BfsSolver());
    }

    public HintService(Solver solver) {
        this.solver = Objects.requireNonNull(solver, "solver");
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "gridlock-bfs-hint");
            t.setDaemon(true);
            return t;
        });
    }

    /**
     * Calcule le prochain coup optimal en arrière-plan puis invoque {@code callback}
     * via {@code mainThreadDispatcher} (par exemple {@code app::enqueue}).
     */
    public void requestHint(Board board, Executor mainThreadDispatcher, Consumer<Optional<Move>> callback) {
        Board snapshot = board.copy();
        executor.submit(() -> {
            Optional<Move> hint = solver.solve(snapshot).flatMap(Solution::firstMove);
            mainThreadDispatcher.execute(() -> callback.accept(hint));
        });
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }
}
