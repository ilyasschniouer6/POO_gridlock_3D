package ma.estk.gridlock3d.model;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Gère une partie en cours sur un niveau donné : plateau courant, compteur de coups,
 * chronomètre (démarré au premier clic sur un véhicule), historique d'annulation et victoire.
 */
public class GameSession {

    private final Level level;
    private final Clock clock;
    private final MoveHistory history = new MoveHistory();
    private final List<GameListener> listeners = new CopyOnWriteArrayList<>();

    private Board board;
    private int moveCount;
    private boolean timerStarted;
    private long startTimeMs;
    private long finalElapsedMs;
    private boolean won;
    private Character selectedVehicleId;

    public GameSession(Level level) {
        this(level, Clock.systemUTC());
    }

    public GameSession(Level level, Clock clock) {
        this.level = Objects.requireNonNull(level, "level");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.board = level.getInitialBoard();
    }

    public void addListener(GameListener listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    public void removeListener(GameListener listener) {
        listeners.remove(listener);
    }

    public Level getLevel() {
        return level;
    }

    public Board getBoard() {
        return board;
    }

    public int getMoveCount() {
        return moveCount;
    }

    public boolean isTimerStarted() {
        return timerStarted;
    }

    public boolean isWon() {
        return won;
    }

    public boolean canUndo() {
        return !won && history.canUndo();
    }

    public Vehicle getSelectedVehicle() {
        return selectedVehicleId == null ? null : board.getVehicleById(selectedVehicleId);
    }

    /**
     * Retourne le temps écoulé en millisecondes (0 tant que le joueur n'a pas cliqué sur un véhicule).
     */
    public long getElapsedMs() {
        if (won) {
            return finalElapsedMs;
        }
        if (!timerStarted) {
            return 0L;
        }
        return Math.max(0L, clock.millis() - startTimeMs);
    }

    /**
     * Sélectionne un véhicule. Au premier clic, démarre le chronomètre (règle R6).
     */
    public void selectVehicle(char vehicleId) {
        if (won) {
            return;
        }
        Vehicle v = board.getVehicleById(vehicleId);
        if (v == null) {
            return;
        }
        this.selectedVehicleId = v.getId();
        startTimerIfNeeded();
        for (GameListener l : listeners) {
            l.onVehicleSelected(v);
        }
    }

    public void clearSelection() {
        this.selectedVehicleId = null;
    }

    public void startTimer() {
        startTimerIfNeeded();
    }

    public boolean tryMove(Vehicle vehicle, Direction direction) {
        if (vehicle == null || direction == null) {
            return false;
        }
        return tryMove(vehicle.getId(), direction.deltaSign());
    }

    public boolean checkVictory() {
        return won || board.isSolved() || board.isExitPathClear();
    }

    /**
     * Tente d'appliquer un déplacement continu (= 1 coup).
     * Déclenche automatiquement la victoire dès que la voie devant la voiture cible est libre (R5).
     */
    public boolean tryMove(char vehicleId, int delta) {
        if (won || delta == 0) {
            return false;
        }
        Vehicle v = board.getVehicleById(vehicleId);
        if (v == null) {
            return false;
        }
        startTimerIfNeeded();
        if (!board.canMove(vehicleId, delta)) {
            for (GameListener l : listeners) {
                l.onBlockedBump(v);
            }
            return false;
        }
        Move move = new Move(v.getId(), delta);
        board.applyMove(move);
        history.push(move);
        moveCount++;
        for (GameListener l : listeners) {
            l.onMove();
            l.onMoveExecuted(move, moveCount);
        }

        if (board.isExitPathClear()) {
            won = true;
            finalElapsedMs = Math.max(0L, clock.millis() - startTimeMs);
            int stars = StarRating.computeStars(finalElapsedMs, level);
            for (GameListener l : listeners) {
                l.onVictory();
                l.onVictory(moveCount, finalElapsedMs, stars);
            }
        }
        return true;
    }

    public void notifyBlockedBump(char vehicleId) {
        Vehicle v = board.getVehicleById(vehicleId);
        if (v != null) {
            for (GameListener l : listeners) {
                l.onBlockedBump(v);
            }
        }
    }

    /**
     * Annule le dernier coup joué (Ctrl + Z).
     */
    public Optional<Move> undo() {
        if (won) {
            return Optional.empty();
        }
        Optional<Move> last = history.pop();
        if (last.isEmpty()) {
            return Optional.empty();
        }
        Move move = last.get();
        board.applyMove(move.inverted());
        moveCount = Math.max(0, moveCount - 1);
        for (GameListener l : listeners) {
            l.onMoveUndone(move, moveCount);
        }
        return last;
    }

    /**
     * Remet la partie à zéro (touche R).
     */
    public void reset() {
        this.board = level.getInitialBoard();
        this.history.clear();
        this.moveCount = 0;
        this.timerStarted = false;
        this.startTimeMs = 0L;
        this.finalElapsedMs = 0L;
        this.won = false;
        this.selectedVehicleId = null;
        for (GameListener l : listeners) {
            l.onSessionReset();
        }
    }

    private void startTimerIfNeeded() {
        if (!timerStarted) {
            timerStarted = true;
            startTimeMs = clock.millis();
            for (GameListener l : listeners) {
                l.onTimerStarted();
            }
        }
    }
}
