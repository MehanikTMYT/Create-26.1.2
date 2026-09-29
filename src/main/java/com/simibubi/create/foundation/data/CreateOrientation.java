package com.simibubi.create.foundation.data;

import com.mojang.math.Quadrant;

import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;

/**
 * How Create turns a block model for a given state.
 *
 * <p>These tables were the substance of Create's old blockstate generators, expressed there as
 * {@code .rotationX(...)/.rotationY(...)} on a builder that no longer exists. The builder was the accident; the
 * tables are the meaning, and they are the part that a migration can silently get wrong - a model at the wrong
 * angle compiles, generates and ships, and is only visible in the world.
 *
 * <p>So they live here on their own, as plain arithmetic over {@link Direction} and {@link Axis}, with no
 * dependency on any generator API at all. That is what makes them testable against the frozen resources Create
 * itself produced, which is the only trustworthy check that the numbers survived the move.
 *
 * <p>26.1.2 states rotation as {@link Quadrant} rather than as degrees. The tables below stay in degrees, because
 * that is how the original expressed them and how the generated JSON reads; {@link #quadrant(int)} converts, and
 * refuses anything that is not a right angle rather than rounding it.
 */
public final class CreateOrientation {

    /** A model rotation, in degrees, exactly as the generated blockstate writes it. */
    public record Rotation(int x, int y) {
        public static final Rotation NONE = new Rotation(0, 0);

        public Quadrant xQuadrant() {
            return quadrant(x);
        }

        public Quadrant yQuadrant() {
            return quadrant(y);
        }

        public boolean isNone() {
            return x == 0 && y == 0;
        }
    }

    private CreateOrientation() {
    }

    /**
     * A pillar-like block turned by its axis.
     * <p>
     * The Y axis is the model's own orientation and needs no rotation; X and Z tip it over and then turn it.
     */
    public static Rotation forAxis(Axis axis) {
        return new Rotation(axis == Axis.Y ? 0 : 90, axis == Axis.X ? 90 : axis == Axis.Z ? 180 : 0);
    }

    /** A block that only ever lies along a horizontal axis: no tipping, one quarter turn for X. */
    public static Rotation forHorizontalAxis(Axis axis) {
        return new Rotation(0, axis == Axis.X ? 90 : 0);
    }

    /**
     * A fully directional block.
     * <p>
     * The {@code +180} on the yaw is not decoration: Minecraft's {@code toYRot()} measures where a player is
     * looking, and a block model faces the opposite way.
     */
    public static Rotation forFacing(Direction facing) {
        int x = facing == Direction.DOWN ? 180
                : facing.getAxis().isHorizontal() ? 90 : 0;
        int y = facing.getAxis().isVertical() ? 0 : ((int) facing.toYRot() + 180) % 360;
        return new Rotation(x, y);
    }

    /** A horizontally placed block. Same yaw convention as {@link #forFacing}, never tipped. */
    public static Rotation forHorizontalFacing(Direction facing) {
        return new Rotation(0, ((int) facing.toYRot() + 180) % 360);
    }

    /** A wheel lying flat: always tipped a quarter turn, then turned to face. */
    public static Rotation forHorizontalWheel(Direction facing) {
        return new Rotation(90, ((int) facing.toYRot() + 180) % 360);
    }

    /**
     * A directional block whose shaft may run along either of the two axes perpendicular to its facing - the
     * deployer, the mechanical piston and their relatives.
     * <p>
     * Note that the yaw here is <em>not</em> offset by 180. That asymmetry with {@link #forFacing} is in the
     * original and is preserved deliberately: these models are authored facing the other way.
     */
    public static Rotation forDirectionalAxis(Direction facing, boolean axisAlongFirstCoordinate) {
        int x = facing == Direction.DOWN ? 270 : facing == Direction.UP ? 90 : 0;
        int y = facing.getAxis().isVertical()
                ? (axisAlongFirstCoordinate ? 0 : 90)
                : (int) facing.toYRot();
        return new Rotation(x, y);
    }

    /**
     * Whether such a block uses its vertical model.
     * <p>
     * The shaft runs vertically exactly when the block faces sideways and the chosen axis is the one that is not
     * its facing axis - which is what this comparison says, compactly and confusingly, in the original too.
     */
    public static boolean directionalAxisUsesVerticalModel(Direction facing, boolean axisAlongFirstCoordinate) {
        return facing.getAxis().isHorizontal() && (facing.getAxis() == Axis.X) == axisAlongFirstCoordinate;
    }

    /** Degrees to quadrant. Anything that is not a right angle is a mistake, not a value to round. */
    public static Quadrant quadrant(int degrees) {
        return switch (Math.floorMod(degrees, 360)) {
            case 0 -> Quadrant.R0;
            case 90 -> Quadrant.R90;
            case 180 -> Quadrant.R180;
            case 270 -> Quadrant.R270;
            default -> throw new IllegalArgumentException("Model rotation must be a right angle, got " + degrees);
        };
    }
}
