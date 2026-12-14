package net.smartlogic.unitconverter.measure.common;

/** Pure angle and slope maths shared by the sensor tools. Angles are degrees. */
public final class MeasureMath {
    /** Slopes at or above this have no meaningful percentage. */
    public static final double VERTICAL_LIMIT = 89.9;

    private MeasureMath() {
    }

    /** Lateral tilt; positive when the right edge is raised. */
    public static double tiltX(double ax, double ay, double az) {
        return Math.toDegrees(Math.atan2(ax, Math.hypot(ay, az)));
    }

    /** Longitudinal tilt; positive when the top edge is raised. */
    public static double tiltY(double ax, double ay, double az) {
        return Math.toDegrees(Math.atan2(ay, Math.hypot(ax, az)));
    }

    /** Angle between the screen and the horizontal plane, 0..90. */
    public static double screenTilt(double ax, double ay, double az) {
        double g = Math.sqrt(ax * ax + ay * ay + az * az);
        return g == 0 ? 0 : Math.toDegrees(Math.acos(Math.min(1, Math.abs(az) / g)));
    }

    /** Total tilt from level for two independent axis tilts, 0..90. */
    public static double combinedTilt(double x, double y) {
        double sx = Math.sin(Math.toRadians(x)), sy = Math.sin(Math.toRadians(y));
        return Math.toDegrees(Math.asin(Math.min(1, Math.hypot(sx, sy))));
    }

    /** Rotation of an upright phone in its own plane, clockwise positive, -180..180. */
    public static double planeAngle(double ax, double ay) {
        return Math.toDegrees(Math.atan2(-ax, ay));
    }

    public static double wrap180(double degrees) {
        double d = degrees % 360;
        if (d > 180) d -= 360;
        if (d <= -180) d += 360;
        return d;
    }

    public static double wrap360(double degrees) {
        double d = degrees % 360;
        return d < 0 ? d + 360 : d;
    }

    /** Signed deviation of the nearest phone edge from horizontal or vertical, -45..45. */
    public static double edgeAngle(double planeAngle) {
        return planeAngle - 90 * Math.rint(planeAngle / 90);
    }

    public static double percent(double slope) {
        return slope >= VERTICAL_LIMIT ? Double.POSITIVE_INFINITY : Math.tan(Math.toRadians(slope)) * 100;
    }

    /** Horizontal run for a rise of 1; infinite when level. */
    public static double run(double slope) {
        return slope <= 0 ? Double.POSITIVE_INFINITY
                : slope >= VERTICAL_LIMIT ? 0 : 1 / Math.tan(Math.toRadians(slope));
    }

    /** Roof pitch as rise per 12 units of run. */
    public static double pitchPer12(double slope) {
        return slope >= VERTICAL_LIMIT ? Double.POSITIVE_INFINITY : 12 * Math.tan(Math.toRadians(slope));
    }

    /** Flip test: readings 180° apart see the surface with opposite sign, so their mean is the sensor offset. */
    public static double flipOffset(double first, double second) {
        return (first + second) / 2;
    }

    /** Index into N, NE, E, SE, S, SW, W, NW. */
    public static int cardinal(double heading) {
        return (int) Math.floor((wrap360(heading) + 22.5) / 45) % 8;
    }
}
