package ma.estk.gridlock3d;

import ma.estk.gridlock3d.io.LevelFormatException;
import ma.estk.gridlock3d.io.LevelValidator;
import ma.estk.gridlock3d.model.Board;
import ma.estk.gridlock3d.model.Car;
import ma.estk.gridlock3d.model.Move;
import ma.estk.gridlock3d.model.Orientation;
import ma.estk.gridlock3d.model.TargetCar;
import ma.estk.gridlock3d.model.Truck;
import ma.estk.gridlock3d.solver.BfsSolver;
import ma.estk.gridlock3d.solver.HintService;
import ma.estk.gridlock3d.solver.Layout;
import ma.estk.gridlock3d.solver.Solution;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class BfsSolverTest {

    private final BfsSolver solver = new BfsSolver();

    @Test
    void referenceLevelSolvesInExactlyFourOptimalMoves() {
        Board ref = Board.fromGridString(""
                + "AAA..."
                + "...BCC"
                + "DRRB.E"
                + "D..B.E"
                + "F.GG.E"
                + "FHH...");

        Solution sol = solver.solve(ref).orElseThrow();
        assertEquals(4, sol.optimalMoves());

        // Rejouer la solution et vérifier que la grille est résolue
        Board replay = ref.copy();
        for (Move m : sol.moves()) {
            replay.applyMove(m);
        }
        assertTrue(replay.isSolved());
    }

    @Test
    void alreadySolvedBoardReturnsZeroMoves() {
        Board solved = new Board(List.of(new TargetCar(2, 4)));
        Solution sol = solver.solve(solved).orElseThrow();
        assertEquals(0, sol.optimalMoves());
        assertTrue(sol.firstMove().isEmpty());
    }

    @Test
    void impossibleBoardReturnsEmptyAndFailsValidation() {
        // Un véhicule horizontal bloquant devant R sans pouvoir bouger hors de la ligne 2
        Board impossible = new Board(List.of(
                new TargetCar(2, 0),
                new Truck('A', 2, 2, Orientation.HORIZONTAL),
                new Car('B', 0, 5, Orientation.VERTICAL),
                new Car('C', 2, 5, Orientation.VERTICAL),
                new Car('D', 4, 5, Orientation.VERTICAL)
        ));
        // Remarque : A est sur la ligne 2, il ne peut qu'aller à droite jusqu'en col 4 mais C bloque col 5 ->
        // en fait R ne peut jamais dépasser A sur la ligne 2 !
        assertTrue(solver.solve(impossible).isEmpty());
        assertThrows(LevelFormatException.class, () -> LevelValidator.validateSolvable(impossible));
    }

    @Test
    void layoutEncodesPositionsInThreeBitsPerVehicle() {
        Board b = Board.fromGridString(""
                + "AAA..."
                + "...BCC"
                + "DRRB.E"
                + "D..B.E"
                + "F.GG.E"
                + "FHH...");
        Layout layout = new Layout(b);
        long packed = layout.encode(b);

        for (int i = 0; i < layout.vehicleCount(); i++) {
            int expected = b.getVehicleById(layout.vehicleId(i)).getAxisPosition();
            assertEquals(expected, Layout.getAxisPos(packed, i));
        }
    }

    @Test
    void hintServiceComputesNextMoveAsynchronously() throws InterruptedException {
        Board b = new Board(List.of(
                new TargetCar(2, 1),
                new Truck('A', 1, 3, Orientation.VERTICAL)
        ));
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Optional<Move>> resultRef = new AtomicReference<>();

        try (HintService hints = new HintService()) {
            hints.requestHint(b, Runnable::run, opt -> {
                resultRef.set(opt);
                latch.countDown();
            });
            assertTrue(latch.await(5, TimeUnit.SECONDS));
        }

        Move first = resultRef.get().orElseThrow();
        assertEquals('A', first.vehicleId());
        assertEquals(2, first.delta());
    }
}
