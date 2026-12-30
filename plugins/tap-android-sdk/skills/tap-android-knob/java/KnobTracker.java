package com.tapwithus.tapsdk.sample;

/**
 * Pinch-hold + wrist roll → knob steps. No Android or Tap SDK imports.
 * Drop this class into the app. Feed UnifiedAirGesture codes and ImuMotionPacket.roll.
 *
 * Clockwise rotation is a negative change in roll. Counterclockwise rotation is a
 * positive change in roll. This applies to both left and right hands.
 * By default, clockwise increases the value (clockwiseIncreases = true).
 *
 * onGesture(code) → "start", "release", or null
 * onRoll(roll)    → signed steps (0 when idle). Add the returned steps to the value.
 * active          → knob index 0–3 while a pinch is held, else null
 */
public final class KnobTracker {

    private static final int NONE_CODE = 100;

    private final double stepDeg;
    private final int releaseAfter;
    /** When true (default), clockwise increases the value. */
    public final boolean clockwiseIncreases;

    /** Knob index 0–3 (AB, AC, AD, AE), or null when idle. */
    public Integer active;

    private Double anchor;
    private int noneCount;

    public KnobTracker(double stepDeg, int releaseAfter, boolean clockwiseIncreases) {
        this.stepDeg = stepDeg;
        this.releaseAfter = releaseAfter;
        this.clockwiseIncreases = clockwiseIncreases;
    }

    public KnobTracker(double stepDeg, int releaseAfter) {
        this(stepDeg, releaseAfter, true);
    }

    public KnobTracker() {
        this(2.0, 4, true);
    }

    /** Shortest signed angle, so crossing +/-180 does not jump. */
    public static double wrapDegrees(double delta) {
        double wrapped = (delta + 180.0) % 360.0;
        if (wrapped < 0) {
            wrapped += 360.0;
        }
        return wrapped - 180.0;
    }

    public String onGesture(int code) {
        if (code == NONE_CODE) {
            if (active == null) {
                return null;
            }
            noneCount++;
            if (noneCount >= releaseAfter) {
                active = null;
                anchor = null;
                return "release";
            }
            return null;
        }
        noneCount = 0;
        Integer knob = holdIndex(code);
        if (knob == null || knob.equals(active)) {
            return null;
        }
        active = knob;
        anchor = null;
        return "start";
    }

    /**
     * Signed steps from the grab-time roll. The anchor follows the raw roll
     * change. When clockwiseIncreases is true, the returned steps are negated
     * so a clockwise (negative) roll delta increases the value.
     */
    public int onRoll(double roll) {
        if (active == null) {
            return 0;
        }
        if (anchor == null) {
            anchor = roll;
            return 0;
        }
        int steps = (int) (wrapDegrees(roll - anchor) / stepDeg);
        if (steps != 0) {
            anchor = wrapDegrees(anchor + steps * stepDeg);
        }
        return clockwiseIncreases ? -steps : steps;
    }

    /** AB_HOLD..AE_HOLD (110–113) → 0–3. */
    private static Integer holdIndex(int code) {
        if (code >= 110 && code <= 113) {
            return code - 110;
        }
        return null;
    }
}
