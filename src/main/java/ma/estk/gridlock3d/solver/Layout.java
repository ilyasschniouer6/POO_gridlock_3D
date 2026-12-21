package ma.estk.gridlock3d.solver;

import ma.estk.gridlock3d.model.Board;
import ma.estk.gridlock3d.model.Orientation;
import ma.estk.gridlock3d.model.Vehicle;
import ma.estk.gridlock3d.util.Constants;

import java.util.List;

/**
 * Encodage compact de l'état d'un plateau dans un {@code long} (3 bits par véhicule).
 *
 * <p>Sur une grille 6 × 6, un véhicule a une longueur ≥ 2 et donc au plus 18 véhicules
 * peuvent exister simultanément ({@code 18 × 3 = 54 ≤ 64 bits}). La coordonnée mobile
 * de chaque véhicule vaut entre 0 et 4, ce qui tient exactement dans 3 bits.
 */
public final class Layout {

    private static final int BITS_PER_VEHICLE = 3;
    private static final long MASK = 0x7L;

    private final char[] ids;
    private final boolean[] horizontal;
    private final int[] fixedCoord;
    private final int[] lengths;
    private final int targetIndex;

    public Layout(Board board) {
        List<Vehicle> vehicles = board.getVehicles();
        if (vehicles.size() > 21) {
            throw new IllegalArgumentException("Trop de véhicules pour l'encodage 64 bits : " + vehicles.size());
        }
        int n = vehicles.size();
        this.ids = new char[n];
        this.horizontal = new boolean[n];
        this.fixedCoord = new int[n];
        this.lengths = new int[n];
        int foundTarget = -1;

        for (int i = 0; i < n; i++) {
            Vehicle v = vehicles.get(i);
            ids[i] = v.getId();
            horizontal[i] = (v.getOrientation() == Orientation.HORIZONTAL);
            fixedCoord[i] = horizontal[i] ? v.getRow() : v.getCol();
            lengths[i] = v.getLength();
            if (v.isTarget()) {
                foundTarget = i;
            }
        }
        if (foundTarget < 0) {
            throw new IllegalArgumentException("Le plateau ne contient pas la voiture cible 'R'.");
        }
        this.targetIndex = foundTarget;
    }

    public int vehicleCount() {
        return ids.length;
    }

    public char vehicleId(int index) {
        return ids[index];
    }

    public boolean isHorizontal(int index) {
        return horizontal[index];
    }

    public int fixedCoord(int index) {
        return fixedCoord[index];
    }

    public int length(int index) {
        return lengths[index];
    }

    public int targetIndex() {
        return targetIndex;
    }

    /**
     * Encode les positions courantes d'un plateau compatible dans un {@code long}.
     */
    public long encode(Board board) {
        long state = 0L;
        for (int i = 0; i < ids.length; i++) {
            Vehicle v = board.getVehicleById(ids[i]);
            if (v == null) {
                throw new IllegalArgumentException("Véhicule manquant lors de l'encodage : " + ids[i]);
            }
            long pos = v.getAxisPosition() & MASK;
            state |= (pos << (i * BITS_PER_VEHICLE));
        }
        return state;
    }

    public static int getAxisPos(long state, int vehicleIndex) {
        return (int) ((state >>> (vehicleIndex * BITS_PER_VEHICLE)) & MASK);
    }

    public static long withAxisPos(long state, int vehicleIndex, int newPos) {
        int shift = vehicleIndex * BITS_PER_VEHICLE;
        long cleared = state & ~(MASK << shift);
        return cleared | (((long) newPos & MASK) << shift);
    }

    public boolean isSolvedState(long state) {
        int targetCol = getAxisPos(state, targetIndex);
        return targetCol + lengths[targetIndex] == Board.SIZE;
    }
}
