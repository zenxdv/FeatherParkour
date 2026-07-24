package dev.featherparkour.course;

/** Immutable precise position used for safe return and hologram locations. */
public record Position(double x, double y, double z, float yaw, float pitch) {
    public Position {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Position coordinates must be finite");
        }
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch)) {
            throw new IllegalArgumentException("Position rotation must be finite");
        }
        if (pitch < -90.0F || pitch > 90.0F) {
            throw new IllegalArgumentException("pitch must be between -90 and 90");
        }
    }
}
