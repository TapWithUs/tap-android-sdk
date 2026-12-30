package com.tapwithus.sdk.xr;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class GesturePostprocessorTest {

    private static final int NONE = 100;
    private static final int LEFT = 101;
    private static final int RIGHT = 102;
    private static final int AB_HOLD = 110;

    @Test
    public void shortDropoutKeepsHoldLatched() throws InterruptedException {
        GesturePostprocessor post = new GesturePostprocessor(true, false);
        assertEquals(list(XRAirGesture.DRAG_INDEX), post.toXRAirGestures(AB_HOLD));

        assertTrue(post.toXRAirGestures(NONE).isEmpty());
        Thread.sleep(40);
        assertTrue(post.toXRAirGestures(NONE).isEmpty());
        assertTrue(post.toXRAirGestures(AB_HOLD).isEmpty());
        assertTrue(post.toXRAirGestures(AB_HOLD).isEmpty());
    }

    @Test
    public void idleOfHoldReleaseMsReleasesHold() throws InterruptedException {
        GesturePostprocessor post = new GesturePostprocessor(true, false);
        assertEquals(list(XRAirGesture.DRAG_INDEX), post.toXRAirGestures(AB_HOLD));

        assertTrue(post.toXRAirGestures(NONE).isEmpty());
        Thread.sleep(GesturePostprocessor.HOLD_RELEASE_MS + 20);
        assertEquals(list(XRAirGesture.DROP), post.toXRAirGestures(NONE));
    }

    @Test
    public void slowSwipeRepeatsCollapseToOne() throws InterruptedException {
        GesturePostprocessor post = new GesturePostprocessor(true, false);
        assertEquals(list(XRAirGesture.SWIPE_LEFT), post.toXRAirGestures(LEFT));
        assertTrue(post.toXRAirGestures(LEFT).isEmpty());
        assertTrue(post.toXRAirGestures(NONE).isEmpty());
        Thread.sleep(GesturePostprocessor.COOLDOWN_MS + 20);
        assertTrue(post.toXRAirGestures(LEFT).isEmpty());
        Thread.sleep(40);
        assertTrue(post.toXRAirGestures(RIGHT).isEmpty());
    }

    @Test
    public void twoSwipesMoreThanLockoutApartBothFire() throws InterruptedException {
        GesturePostprocessor post = new GesturePostprocessor(true, false);
        assertEquals(list(XRAirGesture.SWIPE_LEFT), post.toXRAirGestures(LEFT));
        Thread.sleep(GesturePostprocessor.SWIPE_LOCKOUT_MS + 20);
        assertEquals(list(XRAirGesture.SWIPE_RIGHT), post.toXRAirGestures(RIGHT));
    }

    private static List<XRAirGesture> list(XRAirGesture gesture) {
        List<XRAirGesture> events = new ArrayList<XRAirGesture>();
        events.add(gesture);
        return events;
    }
}
