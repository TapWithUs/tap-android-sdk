---
name: tap-android-dpad
description: >-
  Build a D-Pad style controller on Android with a Tap — swipes for
  directions, short pinches to select, pinch-hold that locks into rotate
  (twist) or drag (move), fist-hold to hide. Use for D-Pad, menu navigation,
  drag and drop, or game controls. Needs the framed BLE protocol (current
  TapXR developer firmware; TapBand uses the same API). Requires
  tap-android-getting-started order: getDefault, registerTapListener, resume
  and pause.
---

# D-Pad (swipe, pinch, hold to rotate or drag)

Needs the framed protocol (`sdk.isV2Tap(id)`): air gestures and IMU motion. This is the same interaction as the D-Pad page in the TAP_EV sandbox (https://tapwithus.github.io/TAP_EV/).

TapBand uses the same BLE API as TapXR and is coming soon: https://www.tapwithus.com/tapband-waitlist/. Current TapXR developer firmware includes swipes, pinches with hold, and fist with hold.

The template consumes **raw** `UnifiedAirGesture` codes from `onAirMouseInputReceived`. You can also listen to processed `onXRAirGestureReceived` (`SWIPE_*`, `CLICK_*`, `DRAG_*`, `DROP`, `FIST_BEGIN` / `FIST_END`) for UI that does not need the 1 s rotate-vs-drag lock. The raw callback still fires for the same packets.

## Interaction

| User does | Codes | Event |
|-----------|-------|-------|
| Swipe left / right / up / down | 101–104 | `direction` + `left` / `right` / `up` / `down` |
| Short pinch thumb + index / middle / ring / pinky | 105–108 (AB–AE) | `pinch` index 0–3 (only when nothing is held) |
| Hold a pinch | 110–113 | `hold`, mode `pending` |
| …and twist 25° or more within 1 s | IMU roll | mode `rotate`, then `rotate` degrees |
| …and do not twist | — | after 1 s mode `drag`, then `drag` dx, dy |
| Relax the hand | 4 × 100 (`NONE`) | `release` |
| Hold a fist | 114 | `hide`; then 2 × `NONE` gives `show` |

Repeats of the same code within 40 ms are ignored. Gesture packets stream continuously.

## Use the template

Copy [java/DpadStateMachine.java](java/DpadStateMachine.java) (package `com.tapwithus.tapsdk.sample`). It has no Android or SDK imports.

- `onGesture(code, nowNanos)` feeds air-gesture codes.
- `onMotion(dx, dy, roll, nowNanos)` feeds IMU motion.
- `tick(nowNanos)` locks drag mode on time if motion packets stop. Call it from a frame loop if you want the 1 s timeout even when the hand is still.
- `held`, `mode`, `hidden` are the current state for drawing.

`nowNanos` is `System.nanoTime()`.

Required device setup after `onTapConnected` when `sdk.isV2Tap(id)`:

```java
sdk.startXRAirMouseState(id); // AIR_GESTURE + STREAM
sdk.setFeature(id, DeviceFeature.IMU_MOTION_DATA, true);
sdk.setFeature(id, DeviceFeature.MODEL_DETECTION, true);
```

Wiring:

```java
DpadStateMachine dpad = new DpadStateMachine();

void onAir(String id, AirMousePacket data) {
    UnifiedAirGesture gesture = UnifiedAirGesture.fromCode(data.gesture.getInt());
    if (gesture == null) return;
    for (DpadStateMachine.Event event : dpad.onGesture(gesture.getCode(), System.nanoTime())) {
        if ("hold".equals(event.kind) || "pinch".equals(event.kind)) {
            sdk.vibrate(id, new int[]{100});
        }
        apply(event);
    }
}

void onMotion(ImuMotionPacket packet) {
    for (DpadStateMachine.Event event : dpad.onMotion(packet.dx, packet.dy, packet.roll, System.nanoTime())) {
        apply(event);
    }
}
```

Read the Haptics section in `tap-android-build-an-app`, and get the human's approval for the haptics plan before wiring it in. Propose one 100 ms vibration when a pinch or hold is registered. Do not vibrate a second time on mode lock, and do not vibrate during dragging or rotating. Also propose swipes if the user needs feedback for navigation. Do not wire the snippet vibration until the human approves the plan.

If `isV2Tap` is false, the connected device is on classic firmware. Offer tap combos (`tap-android-tapping`) instead of this recipe.

## Tuning

| Argument | Default | Effect |
|----------|---------|--------|
| `rotateLockDeg` | 25 | Roll travel needed to choose rotate. Raise it if drag is chosen too rarely. |
| `lockWindowNs` | 1 second | Time to decide between rotate and drag. |
| `releaseAfter` | 4 | `NONE` packets before release. |
| `showAfter` | 2 | `NONE` packets after a fist before showing again. |
| `debounceNs` | 40 ms | Ignore repeats of the same code in this window. |

- `drag` deltas are raw device units. Multiply by a gain and clamp to the screen.
- `rotate` degrees are relative to the start of the hold.
- If a drag should not stay after release, snap the item back on `release`.

## Ideas

- In-app grid: swipes move focus, pinch AB = OK, pinch AC = back, fist = close.
- Photo viewer: swipes = next / previous, hold + twist = rotate, hold + drag = pan.

See also `tap-android-knob`, `tap-android-vision-models`, and `tap-android-standby`.
