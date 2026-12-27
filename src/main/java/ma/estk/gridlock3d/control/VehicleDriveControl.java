package ma.estk.gridlock3d.control;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.control.AbstractControl;
import ma.estk.gridlock3d.audio.SoundManager;
import ma.estk.gridlock3d.model.Board;
import ma.estk.gridlock3d.model.Direction;
import ma.estk.gridlock3d.model.Orientation;
import ma.estk.gridlock3d.model.Vehicle;
import ma.estk.gridlock3d.scene.BoardNode;
import ma.estk.gridlock3d.scene.VehicleNode;
import ma.estk.gridlock3d.util.Constants;

/**
 * Contrôle attaché au {@link VehicleNode} sélectionné pour gérer sa conduite continue sur son axe,
 * bornée par {@link Board}, avec aimantation à la case et validation en un seul coup au relâchement.
 * Couche : contrôleur 3D (aucune règle métier : les bornes sont interrogées sur {@link Board}).
 * Concepts POO : héritage ({@code extends AbstractControl}) et patron État ({@link DriveState}).
 */
public class VehicleDriveControl extends AbstractControl {

    // POO : patron État — comportement distinct entre attente, conduite et aimantation
    public enum DriveState {
        IDLE,
        DRIVING,
        SNAPPING
    }

    /** Callback appelé exactement une fois à la fin d'un déplacement (appui → relâchement). */
    public interface MoveCommitListener {
        void onMoveCommitted(Vehicle vehicle, Direction direction, int steps);
    }

    private static final float SHAKE_DURATION = 0.22f;
    private static final float SHAKE_AMPLITUDE = 0.14f;

    private final VehicleNode vehicleNode;
    private final Vehicle vehicle;
    private final Board board;
    private final MoveCommitListener commitListener;
    private SoundManager soundManager;

    private DriveState state = DriveState.IDLE;
    private Direction activeDirection;
    private float currentStepOffset = 0f;
    private float maxForwardSteps = 0f;
    private int snapTargetSteps = 0;
    private float shakeRemaining = 0f;

    /**
     * Initialise le contrôleur de conduite pour un véhicule donné.
     *
     * @param vehicleNode    nœud 3D piloté
     * @param vehicle        entité logique correspondante
     * @param board          plateau logique fournissant les bornes légales
     * @param commitListener callback invoqué au relâchement quand un coup est validable
     */
    public VehicleDriveControl(VehicleNode vehicleNode, Vehicle vehicle,
                               Board board, MoveCommitListener commitListener) {
        this.vehicleNode = vehicleNode;
        this.vehicle = vehicle;
        this.board = board;
        this.commitListener = commitListener;
    }

    /**
     * Associe optionnellement le gestionnaire audio pour jouer les sons de choc et freinage.
     *
     * @param soundManager gestionnaire audio (peut être {@code null})
     */
    public void setSoundManager(SoundManager soundManager) {
        this.soundManager = soundManager;
    }

    /**
     * Démarre la conduite dans une direction si l'axe correspond à celui du véhicule (R3),
     * sinon déclenche un tremblement visuel de refus.
     *
     * @param direction direction souhaitée sur la grille
     */
    public void startDrive(Direction direction) {
        if (state != DriveState.IDLE) {
            return;
        }
        if (!matchesVehicleAxis(direction)) {
            shakeRemaining = SHAKE_DURATION;
            if (soundManager != null) {
                soundManager.playBump();
            }
            return;
        }
        this.activeDirection = direction;
        this.currentStepOffset = 0f;
        this.maxForwardSteps = computeFreeStepsFromBoard(direction);
        if (this.maxForwardSteps <= 0f) {
            shakeRemaining = SHAKE_DURATION;
            if (soundManager != null) {
                soundManager.playBump();
            }
            return;
        }
        vehicleNode.setBraking(false);
        this.state = DriveState.DRIVING;
    }

    /**
     * Arrête l'avance et passe en phase d'aimantation vers la case la plus proche (R4).
     */
    public void stopDrive() {
        if (state != DriveState.DRIVING) {
            return;
        }
        this.snapTargetSteps = Math.max(0, Math.min(Math.round(currentStepOffset), (int) maxForwardSteps));
        this.state = DriveState.SNAPPING;
        vehicleNode.setBraking(true);
        if (soundManager != null) {
            soundManager.playBrake();
        }
    }

    @Override
    protected void controlUpdate(float tpf) {
        updateWrongAxisShake(tpf);
        if (state == DriveState.DRIVING) {
            float speedCells = Constants.DRIVE_SPEED / Constants.CELL;
            currentStepOffset = Math.min(maxForwardSteps, currentStepOffset + speedCells * tpf);
            applyVisualTranslation(currentStepOffset);
        } else if (state == DriveState.SNAPPING) {
            float alpha = FastMath.clamp(tpf * Constants.SNAP_SPEED, 0f, 1f);
            currentStepOffset = FastMath.interpolateLinear(alpha, currentStepOffset, snapTargetSteps);
            applyVisualTranslation(currentStepOffset);
            if (Math.abs(currentStepOffset - snapTargetSteps) < 0.01f) {
                finishSnap();
            }
        }
    }

    private void finishSnap() {
        int committedSteps = snapTargetSteps;
        Direction committedDir = activeDirection;
        currentStepOffset = committedSteps;
        applyVisualTranslation(currentStepOffset);
        state = DriveState.IDLE;
        vehicleNode.setBraking(false);
        currentStepOffset = 0f;
        snapTargetSteps = 0;

        if (committedSteps > 0 && commitListener != null) {
            commitListener.onMoveCommitted(getLiveVehicle(), committedDir, committedSteps);
        }
    }

    private void updateWrongAxisShake(float tpf) {
        if (shakeRemaining <= 0f) {
            return;
        }
        shakeRemaining = Math.max(0f, shakeRemaining - tpf);
        float offset = (shakeRemaining > 0f)
                ? FastMath.sin(shakeRemaining * 55f) * SHAKE_AMPLITUDE
                : 0f;
        vehicleNode.getModelRoot().setLocalTranslation(offset, 0f, 0f);
    }

    private void applyVisualTranslation(float stepsAlongDirection) {
        Vehicle live = getLiveVehicle();
        boolean horiz = live.getOrientation() == Orientation.HORIZONTAL;
        Vector3f origin = BoardNode.vehicleCenter(live.getRow(), live.getCol(), live.getLength(), horiz);
        float dx = directionDeltaCol(activeDirection) * stepsAlongDirection * Constants.CELL;
        float dz = directionDeltaRow(activeDirection) * stepsAlongDirection * Constants.CELL;
        vehicleNode.setLocalTranslation(origin.x + dx, origin.y, origin.z + dz);
    }

    private Vehicle getLiveVehicle() {
        Vehicle live = board.getVehicleById(vehicle.getId());
        return (live != null) ? live : vehicle;
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) {
            this.state = DriveState.IDLE;
            this.shakeRemaining = 0f;
            this.currentStepOffset = 0f;
            this.snapTargetSteps = 0;
            vehicleNode.getModelRoot().setLocalTranslation(Vector3f.ZERO);
        }
    }

    private float computeFreeStepsFromBoard(Direction dir) {
        // Règle n°2 : on interroge exclusivement une copie de Board pour connaître les bornes légales
        Board probe = board.copy();
        Vehicle probeVehicle = probe.getVehicleById(vehicle.getId());
        if (probeVehicle == null) {
            return 0f;
        }
        return switch (dir) {
            case LEFT, UP -> Math.max(0, -probe.getMinDelta(probeVehicle));
            case RIGHT, DOWN -> Math.max(0, probe.getMaxDelta(probeVehicle));
        };
    }

    private boolean matchesVehicleAxis(Direction dir) {
        if (vehicle.getOrientation() == Orientation.HORIZONTAL) {
            return dir == Direction.LEFT || dir == Direction.RIGHT;
        }
        return dir == Direction.UP || dir == Direction.DOWN;
    }

    private int directionDeltaCol(Direction dir) {
        return switch (dir) {
            case RIGHT -> 1;
            case LEFT -> -1;
            default -> 0;
        };
    }

    private int directionDeltaRow(Direction dir) {
        return switch (dir) {
            case DOWN -> 1;
            case UP -> -1;
            default -> 0;
        };
    }

    /** @return état courant de la machine à états de conduite */
    public DriveState getState() {
        return state;
    }

    @Override
    protected void controlRender(RenderManager rm, ViewPort vp) {
        // Aucun rendu personnalisé requis
    }
}
