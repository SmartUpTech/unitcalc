package net.smartlogic.unitconverter.measure.common;

import android.content.Context;
import android.hardware.GeomagneticField;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

/** Shared, lifecycle-driven wrapper around the motion sensors. Callbacks arrive on the main thread. */
public final class MotionSensorSource implements SensorEventListener {
    public interface Listener {
        /** Low-passed gravity in device axes (m/s²); steady is false while the phone is moving. */
        default void onGravity(float x, float y, float z, boolean steady) { }

        /** Magnetic heading of the top edge in degrees 0..360. */
        default void onHeading(float degrees) { }

        /** Field strength in µT and SensorManager accuracy status. */
        default void onField(float microTesla, int accuracy) { }
    }

    private static final float SMOOTHING = 0.15f;
    /** Deviation from 1 g (m/s²) above which the phone counts as moving. */
    private static final float MOTION_LIMIT = 0.6f;

    private final SensorManager manager;
    private final Listener listener;
    private final boolean heading;
    private final float[] gravity = new float[3];
    private final float[] rotation = new float[9];
    private final float[] orientation = new float[3];
    private boolean primed;
    private float motion;
    private float headingX, headingY;
    private boolean headingPrimed;
    private float[] magnetic;
    private int magneticAccuracy = SensorManager.SENSOR_STATUS_UNRELIABLE;

    public MotionSensorSource(Context context, boolean heading, Listener listener) {
        manager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        this.heading = heading;
        this.listener = listener;
    }

    public boolean hasAccelerometer() {
        return sensor(Sensor.TYPE_ACCELEROMETER) != null;
    }

    public boolean hasGyroscope() {
        return sensor(Sensor.TYPE_GYROSCOPE) != null;
    }

    public boolean hasCompass() {
        return sensor(Sensor.TYPE_MAGNETIC_FIELD) != null && hasAccelerometer();
    }

    private Sensor sensor(int type) {
        return manager == null ? null : manager.getDefaultSensor(type);
    }

    public void start() {
        primed = false;
        headingPrimed = false;
        magnetic = null;
        register(Sensor.TYPE_ACCELEROMETER);
        // The platform gravity sensor already fuses the gyroscope; the accelerometer then only gauges motion.
        if (hasGyroscope()) register(Sensor.TYPE_GRAVITY);
        if (heading) {
            register(Sensor.TYPE_MAGNETIC_FIELD);
            register(Sensor.TYPE_ROTATION_VECTOR);
        }
    }

    private void register(int type) {
        Sensor sensor = sensor(type);
        if (sensor != null) manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
    }

    public void stop() {
        if (manager != null) manager.unregisterListener(this);
    }

    @Override public void onSensorChanged(SensorEvent event) {
        float[] v = event.values;
        switch (event.sensor.getType()) {
            case Sensor.TYPE_ACCELEROMETER -> {
                float magnitude = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
                motion += SMOOTHING * (Math.abs(magnitude - SensorManager.GRAVITY_EARTH) - motion);
                if (!hasGyroscope() || sensor(Sensor.TYPE_GRAVITY) == null) emitGravity(v);
            }
            case Sensor.TYPE_GRAVITY -> emitGravity(v);
            case Sensor.TYPE_MAGNETIC_FIELD -> {
                magnetic = v.clone();
                listener.onField((float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]), magneticAccuracy);
                // Devices without a fused rotation vector derive the heading here.
                if (sensor(Sensor.TYPE_ROTATION_VECTOR) == null && primed
                        && SensorManager.getRotationMatrix(rotation, null, gravity, magnetic)) emitHeading();
            }
            case Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotation, v);
                emitHeading();
            }
            default -> { }
        }
    }

    private void emitGravity(float[] v) {
        for (int i = 0; i < 3; i++) gravity[i] = primed ? gravity[i] + SMOOTHING * (v[i] - gravity[i]) : v[i];
        primed = true;
        listener.onGravity(gravity[0], gravity[1], gravity[2], motion < MOTION_LIMIT);
    }

    private void emitHeading() {
        SensorManager.getOrientation(rotation, orientation);
        float x = (float) Math.cos(orientation[0]), y = (float) Math.sin(orientation[0]);
        // Smooth the unit vector so the 359°/0° seam cannot spin the needle.
        headingX = headingPrimed ? headingX + SMOOTHING * (x - headingX) : x;
        headingY = headingPrimed ? headingY + SMOOTHING * (y - headingY) : y;
        headingPrimed = true;
        float degrees = (float) Math.toDegrees(Math.atan2(headingY, headingX));
        listener.onHeading((degrees + 360f) % 360f);
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {
        if (sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) magneticAccuracy = accuracy;
    }

    /** East-positive declination in degrees at a location. */
    public static float declination(double latitude, double longitude, double altitude, long time) {
        return new GeomagneticField((float) latitude, (float) longitude, (float) altitude, time).getDeclination();
    }
}
