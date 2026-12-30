---
name: tap-android-knob
description: >-
  Build a virtual knob on Android with a Tap — hold a pinch and twist the
  wrist to turn a value up or down (volume, brightness, zoom, scroll). Use for
  knob, dial, twist, rotate-to-adjust, or continuous value control. Needs the
  framed BLE protocol (current TapXR developer firmware; TapBand uses the same
  API). Requires tap-android-getting-started order: getDefault,
  registerTapListener, resume and pause.
---

# Knob (pinch-hold + twist)

Needs the framed protocol (`sdk.isV2Tap(id)`): air-gesture holds and IMU roll. Classic mouse packets have no roll. This is the same interaction as the Knob in the TAP_EV sandbox (https://tapwithus.github.io/TAP_EV/).

TapBand uses the same BLE API as TapXR and is coming soon: https://www.tapwithus.com/tapband-waitlist/. Current TapXR developer firmware includes pinch-with-hold in the full gesture set.

You can drive the tracker from raw `UnifiedAirGesture` codes on `onAirMouseInputReceived` or from processed `XRAirGesture` (`DRAG_*` / `DROP`). The template below takes raw codes. The raw callback still fires for the same packets as `onXRAirGestureReceived`.

## How it works

1. The user holds a pinch: `AB_HOLD`..`AE_HOLD` (codes 110–113). That **grabs** a knob. Each pinch is a separate knob, so one hand controls 4 values.
2. While the pinch is held, wrist **roll** from `onImuMotionInputReceived` turns the knob. The roll at grab time is the reference. Every `stepDeg` of roll away from it is one step. Clockwise rotation is a negative change in the roll angle. Counterclockwise rotation is a positive change in the roll angle. This applies to both left and right hands. By default, clockwise increases the value and counterclockwise decreases it, as with volume or brightness.
3. The user relaxes the hand. After `releaseAfter` consecutive `NONE` (100) packets, the knob is **released**. Waiting for several packets stops one noisy packet from dropping the grab.

## Use the template

Copy [java/KnobTracker.java](java/KnobTracker.java) into the app (package `com.tapwithus.tapsdk.sample`; change it if your app uses another package). It has no Android or SDK imports.

- `onGesture(code)` returns `"start"`, `"release"`, or null.
- `onRoll(roll)` returns signed int steps (0 when idle). Add the returned steps to the value. With the default `clockwiseIncreases = true`, clockwise returns positive steps.
- `active` is the knob index 0–3 (AB, AC, AD, AE), or null.
- `clockwiseIncreases` defaults to true. Set it to false so that clockwise decreases the value and counterclockwise increases it.

Required device setup, from `onTapConnected` when `sdk.isV2Tap(id)`:

```java
sdk.setFeature(id, DeviceFeature.MODEL_DETECTION, true);
sdk.setVisionSensorModel(id, VisionSensorModel.AIR_GESTURE);
sdk.setVisionSensorOpMode(id, VisionSensorOpMode.STREAM);
sdk.setFeature(id, DeviceFeature.IMU_MOTION_DATA, true);
```

`startXRAirMouseState(id)` covers the vision model and STREAM op-mode. Controller mode already enables `IMU_MOTION_DATA`. Calling both is safe.

Wiring (callbacks may be off the main thread; update Views on the main thread):

```java
KnobTracker knob = new KnobTracker(2.0, 4); // clockwiseIncreases defaults to true
int[] values = {50, 50, 50, 50};

void onAir(AirMousePacket data) {
    UnifiedAirGesture gesture = UnifiedAirGesture.fromCode(data.gesture.getInt());
    if (gesture == null) return;
    String event = knob.onGesture(gesture.getCode());
    if ("start".equals(event)) {
        sdk.vibrate(id, new int[]{100});
    }
}

void onMotion(ImuMotionPacket packet) {
    int steps = knob.onRoll(packet.roll);
    if (steps != 0 && knob.active != null) {
        int i = knob.active;
        values[i] = Math.max(0, Math.min(100, values[i] + steps));
    }
}
```

Read the Haptics section in `tap-android-build-an-app`, and get the human's approval for the haptics plan before wiring it in. The snippet shows one 100 ms vibration on grab. Do not wire that vibration until the human approves the plan.

If `isV2Tap` is false, the connected device is on classic firmware (no IMU roll on this callback). Use tap combos (`tap-android-tapping`) or ask the user to update TapXR firmware in Tap Manager. Do not fake roll from classic `MousePacket` dx/dy.

## Tuning

| Setting | Default | Effect |
|---------|---------|--------|
| `stepDeg` | 2 | Degrees of roll per step. Larger = slower. 1–2 for fine values, 5–10 for menu items. |
| `releaseAfter` | 4 | `NONE` packets before release. Raise it if the knob drops while still pinching. |
| `clockwiseIncreases` | true | Clockwise increases the value. Set false to reverse. |

- Clockwise rotation is a negative change in the roll angle. Counterclockwise rotation is a positive change in the roll angle. This applies to both left and right hands. By default, clockwise increases the value and counterclockwise decreases it, as with volume or brightness. To reverse this, set the knob so that clockwise decreases the value and counterclockwise increases it (`clockwiseIncreases = false`).
- One 100 ms vibration on grab. No ticks on turns or steps.
- Clamp values.
- Roll wraps at ±180. `KnobTracker.wrapDegrees` handles the crossing.

## Ideas

- Four properties of one object: AB = size, AC = brightness, AD = opacity, AE = roundness.
- Scroll a list: one step = one item, with `stepDeg = 8`.

See also `tap-android-dpad`, `tap-android-vision-models`, and `tap-android-standby`.
