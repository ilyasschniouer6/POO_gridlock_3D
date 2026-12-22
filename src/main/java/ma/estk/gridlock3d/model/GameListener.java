package ma.estk.gridlock3d.model;

/**
 * Observateur des événements d'une session de jeu (patron Observateur).
 */
public interface GameListener {

    default void onVehicleSelected(Vehicle vehicle) {}

    default void onTimerStarted() {}

    default void onMove() {}

    default void onMoveExecuted(Move move, int moveCount) {}

    default void onMoveUndone(Move undoneMove, int moveCount) {}

    default void onBlockedBump(Vehicle vehicle) {}

    default void onVictory() {}

    default void onVictory(int moveCount, long elapsedMs, int stars) {}

    default void onSessionReset() {}
}
