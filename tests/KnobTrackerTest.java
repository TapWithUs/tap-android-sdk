package com.tapwithus.tapsdk.sample;

/**
 * Self-check for the knob skill template. No JUnit and no Android SDK.
 *
 *   javac -d /tmp/knob-test \
 *     plugins/tap-android-sdk/skills/tap-android-knob/java/KnobTracker.java \
 *     tests/KnobTrackerTest.java
 *   java -cp /tmp/knob-test com.tapwithus.tapsdk.sample.KnobTrackerTest
 */
public final class KnobTrackerTest {

    public static void main(String[] args) {
        defaultsAreTwoDegreesAndClockwiseIncreases();
        clockwiseNegativeRollIncreasesValue();
        counterclockwisePositiveRollDecreasesValue();
        reverseWhenClockwiseDoesNotIncrease();
        wrapAcross180KeepsDirection();
        idleRollReturnsZero();
        System.out.println("KnobTrackerTest passed.");
    }

    private static void defaultsAreTwoDegreesAndClockwiseIncreases() {
        KnobTracker knob = new KnobTracker();
        check(knob.clockwiseIncreases, "default clockwiseIncreases is true");
        grab(knob);
        knob.onRoll(0);
        check(knob.onRoll(-1.9) == 0, "less than 2 degrees is not a step");
        check(knob.onRoll(-2.0) == 1, "default step is 2 degrees");
    }

    private static void clockwiseNegativeRollIncreasesValue() {
        KnobTracker knob = new KnobTracker(2.0, 4);
        grab(knob);
        knob.onRoll(10);
        int steps = knob.onRoll(6); // clockwise: roll decreased by 4
        check(steps == 2, "clockwise returns positive steps by default, got " + steps);
        int value = 50 + steps;
        check(value == 52, "clockwise increases the value");
    }

    private static void counterclockwisePositiveRollDecreasesValue() {
        KnobTracker knob = new KnobTracker(2.0, 4, true);
        grab(knob);
        knob.onRoll(10);
        int steps = knob.onRoll(14); // counterclockwise: roll increased by 4
        check(steps == -2, "counterclockwise returns negative steps by default, got " + steps);
        int value = 50 + steps;
        check(value == 48, "counterclockwise decreases the value");
    }

    private static void reverseWhenClockwiseDoesNotIncrease() {
        KnobTracker knob = new KnobTracker(2.0, 4, false);
        grab(knob);
        knob.onRoll(10);
        int steps = knob.onRoll(6);
        check(steps == -2, "clockwiseIncreases false keeps raw negative steps, got " + steps);
    }

    private static void wrapAcross180KeepsDirection() {
        KnobTracker knob = new KnobTracker(2.0, 4, true);
        grab(knob);
        knob.onRoll(-179);
        int steps = knob.onRoll(179); // 2 degrees clockwise across the wrap
        check(steps == 1, "wrap across 180 still counts clockwise as increase, got " + steps);
    }

    private static void idleRollReturnsZero() {
        KnobTracker knob = new KnobTracker();
        check(knob.onRoll(12) == 0, "roll while idle returns 0");
    }

    private static void grab(KnobTracker knob) {
        String event = knob.onGesture(110);
        check("start".equals(event), "AB_HOLD starts the knob");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
