package ma.estk.gridlock3d.model;

import ma.estk.gridlock3d.util.Constants;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Plateau 6 × 6 du jeu Gridlock 3D.
 * Logique pure sans aucune dépendance graphique : gère l'occupation des cases,
 * les bornes de glissement, l'application des coups, la détection de victoire
 * et la sérialisation en chaîne de 36 caractères.
 */
public class Board {

    public static final int SIZE = Constants.BOARD_SIZE;
    public static final int EXIT_ROW = Constants.EXIT_ROW;

    private final List<Vehicle> vehicles;
    private final Vehicle[][] grid;

    public Board(List<Vehicle> initialVehicles) {
        this.vehicles = new ArrayList<>();
        this.grid = new Vehicle[SIZE][SIZE];
        if (initialVehicles != null) {
            for (Vehicle v : initialVehicles) {
                addVehicle(v);
            }
        }
    }

    /**
     * Retourne une copie profonde du plateau et de tous ses véhicules.
     */
    public Board copy() {
        List<Vehicle> copies = new ArrayList<>(vehicles.size());
        for (Vehicle v : vehicles) {
            copies.add(v.copy());
        }
        return new Board(copies);
    }

    public List<Vehicle> getVehicles() {
        return Collections.unmodifiableList(vehicles);
    }

    public Vehicle getVehicleById(char id) {
        char upper = Character.toUpperCase(id);
        for (Vehicle v : vehicles) {
            if (v.getId() == upper) {
                return v;
            }
        }
        return null;
    }

    public TargetCar getTargetCar() {
        for (Vehicle v : vehicles) {
            if (v instanceof TargetCar target) {
                return target;
            }
        }
        return null;
    }

    public boolean isInBounds(int row, int col) {
        return row >= 0 && row < SIZE && col >= 0 && col < SIZE;
    }

    public boolean isOccupied(int row, int col) {
        return isInBounds(row, col) && grid[row][col] != null;
    }

    public Vehicle getVehicleAt(int row, int col) {
        return isInBounds(row, col) ? grid[row][col] : null;
    }

    /**
     * Vérifie si un véhicule peut être posé sans sortir de la grille ni chevaucher un autre véhicule.
     */
    public boolean canPlace(Vehicle candidate) {
        if (candidate == null || getVehicleById(candidate.getId()) != null) {
            return false;
        }
        for (Position cell : candidate.getCells()) {
            if (!isInBounds(cell.row(), cell.col()) || grid[cell.row()][cell.col()] != null) {
                return false;
            }
        }
        return true;
    }

    public void addVehicle(Vehicle v) {
        Objects.requireNonNull(v, "vehicle");
        if (getVehicleById(v.getId()) != null) {
            throw new IllegalArgumentException("Identifiant de véhicule en double : " + v.getId());
        }
        for (Position cell : v.getCells()) {
            if (!isInBounds(cell.row(), cell.col())) {
                throw new IllegalArgumentException("Véhicule hors de la grille : " + v);
            }
            if (grid[cell.row()][cell.col()] != null) {
                throw new IllegalArgumentException(
                        "Chevauchement en (" + cell.row() + "," + cell.col() + ") pour " + v.getId());
            }
        }
        vehicles.add(v);
        placeOnGrid(v);
    }

    public boolean removeVehicle(char vehicleId) {
        Vehicle target = getVehicleById(vehicleId);
        if (target == null) {
            return false;
        }
        clearFromGrid(target);
        vehicles.remove(target);
        return true;
    }

    /**
     * Retourne le déplacement négatif maximal possible (ex. -2 signifie 2 cases vers la gauche/haut).
     */
    public int getMinDelta(Vehicle v) {
        int delta = 0;
        if (v.getOrientation() == Orientation.HORIZONTAL) {
            int c = v.getCol() - 1;
            while (c >= 0 && grid[v.getRow()][c] == null) {
                delta--;
                c--;
            }
        } else {
            int r = v.getRow() - 1;
            while (r >= 0 && grid[r][v.getCol()] == null) {
                delta--;
                r--;
            }
        }
        return delta;
    }

    /**
     * Retourne le déplacement positif maximal possible (ex. +3 signifie 3 cases vers la droite/bas).
     */
    public int getMaxDelta(Vehicle v) {
        int delta = 0;
        if (v.getOrientation() == Orientation.HORIZONTAL) {
            int c = v.getCol() + v.getLength();
            while (c < SIZE && grid[v.getRow()][c] == null) {
                delta++;
                c++;
            }
        } else {
            int r = v.getRow() + v.getLength();
            while (r < SIZE && grid[r][v.getCol()] == null) {
                delta++;
                r++;
            }
        }
        return delta;
    }

    public boolean canMove(char vehicleId, int delta) {
        if (delta == 0) {
            return false;
        }
        Vehicle v = getVehicleById(vehicleId);
        if (v == null) {
            return false;
        }
        return delta >= getMinDelta(v) && delta <= getMaxDelta(v);
    }

    public void applyMove(Move move) {
        Objects.requireNonNull(move, "move");
        Vehicle v = getVehicleById(move.vehicleId());
        if (v == null) {
            throw new IllegalArgumentException("Véhicule introuvable : " + move.vehicleId());
        }
        if (!canMove(move.vehicleId(), move.delta())) {
            throw new IllegalArgumentException("Coup illégal : " + move);
        }
        clearFromGrid(v);
        v.moveBy(move.delta());
        placeOnGrid(v);
    }

    public Board moved(Move move) {
        Board next = copy();
        next.applyMove(move);
        return next;
    }

    /**
     * Génère tous les coups légaux depuis l'état courant (un glissement de 1 à n cases = 1 coup).
     */
    public List<Move> legalMoves() {
        List<Move> moves = new ArrayList<>();
        for (Vehicle v : vehicles) {
            int minD = getMinDelta(v);
            int maxD = getMaxDelta(v);
            for (int d = minD; d < 0; d++) {
                moves.add(new Move(v.getId(), d));
            }
            for (int d = 1; d <= maxD; d++) {
                moves.add(new Move(v.getId(), d));
            }
        }
        return moves;
    }

    /**
     * Condition d'arrêt du BFS : la voiture cible a atteint la colonne de sortie (col + length == SIZE).
     */
    public boolean isSolved() {
        TargetCar target = getTargetCar();
        return target != null
                && target.getRow() == EXIT_ROW
                && target.getCol() + target.getLength() == SIZE;
    }

    /**
     * Règle R5 : vérifie si la voie devant la voiture cible jusqu'à la sortie est totalement libre.
     */
    public boolean isExitPathClear() {
        TargetCar target = getTargetCar();
        if (target == null || target.getRow() != EXIT_ROW) {
            return false;
        }
        for (int c = target.getCol() + target.getLength(); c < SIZE; c++) {
            if (grid[EXIT_ROW][c] != null) {
                return false;
            }
        }
        return true;
    }

    /**
     * Sérialise la grille en une chaîne de 36 caractères (ligne par ligne).
     */
    public String toGridString() {
        StringBuilder sb = new StringBuilder(SIZE * SIZE);
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                Vehicle v = grid[r][c];
                sb.append(v == null ? Constants.EMPTY_CELL : v.getId());
            }
        }
        return sb.toString();
    }

    /**
     * Reconstruit un plateau depuis une chaîne de 36 caractères.
     * Valide la contiguïté, l'alignement et les longueurs (2 ou 3) de chaque véhicule.
     */
    public static Board fromGridString(String grid36) {
        if (grid36 == null || grid36.length() != SIZE * SIZE) {
            throw new IllegalArgumentException("La grille doit contenir exactement 36 caractères.");
        }
        Map<Character, List<Position>> cellsById = new LinkedHashMap<>();
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                char ch = grid36.charAt(r * SIZE + c);
                if (ch == Constants.EMPTY_CELL) {
                    continue;
                }
                if (!Character.isLetter(ch)) {
                    throw new IllegalArgumentException("Caractère invalide dans la grille : '" + ch + "'");
                }
                char id = Character.toUpperCase(ch);
                cellsById.computeIfAbsent(id, k -> new ArrayList<>()).add(new Position(r, c));
            }
        }

        List<Vehicle> parsed = new ArrayList<>();
        for (Map.Entry<Character, List<Position>> entry : cellsById.entrySet()) {
            char id = entry.getKey();
            List<Position> cells = entry.getValue();
            int len = cells.size();
            if (len != Constants.CAR_LENGTH && len != Constants.TRUCK_LENGTH) {
                throw new IllegalArgumentException(
                        "Le véhicule '" + id + "' doit occuper 2 ou 3 cases (trouvé : " + len + ").");
            }
            boolean sameRow = cells.stream().allMatch(p -> p.row() == cells.get(0).row());
            boolean sameCol = cells.stream().allMatch(p -> p.col() == cells.get(0).col());
            if (!sameRow && !sameCol) {
                throw new IllegalArgumentException("Le véhicule '" + id + "' n'est pas aligné.");
            }
            Orientation orientation = sameRow ? Orientation.HORIZONTAL : Orientation.VERTICAL;
            for (int i = 1; i < len; i++) {
                Position prev = cells.get(i - 1);
                Position curr = cells.get(i);
                int step = sameRow ? (curr.col() - prev.col()) : (curr.row() - prev.row());
                if (step != 1) {
                    throw new IllegalArgumentException("Les cases du véhicule '" + id + "' ne sont pas contiguës.");
                }
            }
            Position start = cells.get(0);
            Vehicle v;
            if (id == Constants.TARGET_ID) {
                if (orientation != Orientation.HORIZONTAL || start.row() != EXIT_ROW || len != Constants.CAR_LENGTH) {
                    throw new IllegalArgumentException(
                            "La voiture cible 'R' doit être horizontale (2 cases) sur la ligne " + EXIT_ROW + ".");
                }
                v = new TargetCar(start.row(), start.col());
            } else if (len == Constants.CAR_LENGTH) {
                v = new Car(id, start.row(), start.col(), orientation);
            } else {
                v = new Truck(id, start.row(), start.col(), orientation);
            }
            parsed.add(v);
        }

        Board board = new Board(parsed);
        if (board.getTargetCar() == null) {
            throw new IllegalArgumentException("La grille doit contenir la voiture cible 'R'.");
        }
        return board;
    }

    private void placeOnGrid(Vehicle v) {
        for (Position cell : v.getCells()) {
            grid[cell.row()][cell.col()] = v;
        }
    }

    private void clearFromGrid(Vehicle v) {
        for (Position cell : v.getCells()) {
            grid[cell.row()][cell.col()] = null;
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Board other)) return false;
        return toGridString().equals(other.toGridString());
    }

    @Override
    public int hashCode() {
        return toGridString().hashCode();
    }

    @Override
    public String toString() {
        String raw = toGridString();
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < SIZE; r++) {
            if (r > 0) sb.append('\n');
            sb.append(raw, r * SIZE, (r + 1) * SIZE);
        }
        return sb.toString();
    }
}
