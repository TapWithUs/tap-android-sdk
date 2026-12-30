---
name: tap-android-vision-models
description: >-
  Switch a Tap vision model on Android between TAPPING and AIR_GESTURE, decode
  raw UnifiedAirGesture (swipes, pinches, holds, fist), and handle processed
  XRAirGesture (click, drag, drop, fist, swipe). Use for air gestures, pinch,
  swipe, fist, model switching, or classic AirMousePacket gestures. Requires
  tap-android-getting-started order: getDefault, registerTapListener, resume
  and pause.
---

# Vision models and air gestures

Current TapXR developer firmware reports the **full gesture set** (the same set TapBand uses): taps, thumb swipes up/down/left/right, thumb-to-finger pinches with hold, and fist with hold. TapBand uses the same BLE API as TapXR and is coming soon: https://www.tapwithus.com/tapband-waitlist/

Vision-model switching needs the framed protocol (`sdk.isV2Tap(id)`). Classic-protocol air gestures are at the end.

The device runs one vision model at a time.

| `VisionSensorModel` | Output | Callback |
|---------------------|--------|----------|
| `TAPPING` | finger taps | `onTapInputReceived(id, data, repeatData)` |
| `AIR_GESTURE` | swipes, pinches, holds, fist | raw `onAirMouseInputReceived` (codes 100–114) and processed `onXRAirGestureReceived` |

| `VisionSensorOpMode` | Meaning | Use with |
|----------------------|---------|----------|
| `TRIGGER` | Run the model when a tap-like trigger occurs | `TAPPING` |
| `STREAM` | Run the model all the time | `AIR_GESTURE` |
| `STREAM_ON_TRIGGER` | Start streaming after a trigger | experiments |

## Enable and switch

Prefer the XR-state helpers. They map onto the vision sensor on the framed protocol:

```java
sdk.startXRTappingState(id);    // TAPPING + TRIGGER
sdk.startXRAirMouseState(id);   // AIR_GESTURE + STREAM
sdk.startXRUserControlState(id); // user switches on the device
```

Direct control (framed protocol only; on classic firmware `onError` fires with `TapSdk.ERR_V2_NOT_SUPPORTED` = 103):

```java
sdk.setFeature(id, DeviceFeature.MODEL_DETECTION, true);
sdk.setVisionSensorModel(id, VisionSensorModel.AIR_GESTURE);
sdk.setVisionSensorOpMode(id, VisionSensorOpMode.STREAM);
```

Call these after `onTapConnected`. You can switch at runtime. Reads are async and null on a 2 second timeout:

```java
sdk.getVisionSensorModel(id, (identifier, model) -> { /* model may be null */ });
sdk.getVisionSensorOpMode(id, (identifier, opMode) -> { });
```

Controller mode on connect enables `MODEL_DETECTION` but leaves the vision model unset (`TapXRState.none()` is the default). If taps never arrive on framed firmware, call `startXRTappingState`.

## Raw detections

The Android SDK delivers **raw** gesture detections from the sensor on `onAirMouseInputReceived`. Decode with `UnifiedAirGesture.fromCode(data.gesture.getInt())`. **Gate on `sdk.isV2Tap(id)` first** — codes 100–102 also exist on classic TapXR packets (`XR_AIR_GESTURE_NONE` / `THUMB_INDEX` / `THUMB_MIDDLE`) and must not be read as `UnifiedAirGesture`.

Letters: A = thumb, B = index, C = middle, D = ring, E = pinky. "AB" = thumb touches index (pinch).

| Code | Name | Meaning |
|------|------|---------|
| 100 | `NONE` | No gesture / hand relaxed. Use it as "release" after a hold. |
| 101 | `LEFT` | Thumb swipe left |
| 102 | `RIGHT` | Thumb swipe right |
| 103 | `UP` | Thumb swipe up |
| 104 | `DOWN` | Thumb swipe down |
| 105–108 | `AB` / `AC` / `AD` / `AE` | Short pinch: thumb + index / middle / ring / pinky |
| 109 | `FIST` | Fist |
| 110–113 | `AB_HOLD` … `AE_HOLD` | Pinch held |
| 114 | `FIST_HOLD` | Fist held |

```java
@Override
public void onAirMouseInputReceived(String id, AirMousePacket data) {
    if (!sdk.isV2Tap(id)) {
        return;
    }
    UnifiedAirGesture gesture = UnifiedAirGesture.fromCode(data.gesture.getInt());
    if (gesture == UnifiedAirGesture.LEFT) {
        goBack();
    }
}
```

Kotlin:

```kotlin
override fun onAirMouseInputReceived(id: String, data: AirMousePacket) {
    if (!sdk.isV2Tap(id)) return
    when (UnifiedAirGesture.fromCode(data.gesture.getInt())) {
        UnifiedAirGesture.LEFT -> goBack()
        else -> {}
    }
}
```

In `STREAM` mode the same code repeats many times per second. Act when the code **changes**, or ignore repeats within about 40 ms. Holds repeat until the hand relaxes and `NONE` (100) arrives. Wait for a few `NONE` packets in a row before you treat a hold as released (see `tap-android-dpad`).

## Processed layer (Android)

The SDK filters air gestures automatically. It runs the raw stream through `GesturePostprocessor` (framed protocol) or `XRGesturesMain` (classic protocol, and some framed-protocol devices). The result is `onXRAirGestureReceived(id, XRAirGesture)`. There is no extra app-side filter to turn on.

Prefer this callback for UI: it debounce-filters the stream and latches holds. Do not filter these events a second time.

On the framed protocol, `GesturePostprocessor` uses wall-clock time:

- A latched hold stays latched through a short idle dropout. The hold is released only after consecutive `NONE` / idle frames have lasted at least 100 ms. Any non-idle frame in that window cancels the release. The processor keeps emitting the held state while it waits. The 200 ms cooldown starts after the confirmed release.
- No two processed swipes, of any direction, are emitted within 300 ms of the previously emitted swipe. Swipes inside that window are suppressed. A swipe does not need an idle frame before it.

The legacy processor `XRGesturesMain` feeds the same callback. It uses the same 100 ms hold-release rule for pinch and fist. It does not emit processed swipe events.

To receive the original codes, use `onAirMouseInputReceived`. That raw callback still fires for the same packets. Use one callback or the other for a given action.

| `XRAirGesture` | Meaning |
|----------------|---------|
| `CLICK_INDEX` / `CLICK_MIDDLE` / `CLICK_RING` / `CLICK_PINKY` | Short pinch, one event |
| `DRAG_INDEX` / `DRAG_MIDDLE` / `DRAG_RING` / `DRAG_PINKY` | Hold latched (pinch held) |
| `DROP` | Hold released after a drag |
| `FIST_BEGIN` / `FIST_END` | Fist hold start / end |
| `SWIPE_LEFT` / `SWIPE_RIGHT` / `SWIPE_UP` / `SWIPE_DOWN` | Thumb swipe, one event |
| `POTENTIAL_DRAG_OR_CLICK_*` | Ambiguous press on the classic processor only |
| `NONE` | Idle |

```java
@Override
public void onXRAirGestureReceived(String id, XRAirGesture gesture) {
    switch (gesture) {
        case CLICK_INDEX: select(); break;
        case DRAG_INDEX: grab(); break;
        case DROP: drop(); break;
        case FIST_BEGIN: hideMenu(); break;
        case FIST_END: showMenu(); break;
        case SWIPE_LEFT: goBack(); break;
        default: break;
    }
}
```

```kotlin
override fun onXRAirGestureReceived(id: String, gesture: XRAirGesture) {
    when (gesture) {
        XRAirGesture.CLICK_INDEX -> select()
        XRAirGesture.DRAG_INDEX -> grab()
        XRAirGesture.DROP -> drop()
        XRAirGesture.FIST_BEGIN -> hideMenu()
        XRAirGesture.SWIPE_LEFT -> goBack()
        else -> {}
    }
}
```

`onXRAirGestureReceived` is a default method on `TapListener`. You can override it without touching the other callbacks. Raw `onAirMouseInputReceived` still fires for the same packets.

Read the Haptics section in `tap-android-build-an-app`, and get the human's approval for the haptics plan before wiring it in. Propose one 100 ms vibration when a swipe, fist, or mode switch is registered, unless another skill already gives that event a haptic. Propose haptics for entering or leaving standby only if the app needs it.

## Switch models from a gesture

Fist-hold switches to tapping. All-five-finger tap (31) switches back. Do the mode write off the hot path if you also update UI; `setVisionSensorModel` itself only queues a BLE write.

```java
if (gesture == UnifiedAirGesture.FIST_HOLD) {
    sdk.startXRTappingState(id);
}
// in onTapInputReceived, when data == 31:
sdk.startXRAirMouseState(id);
```

## Standby

Standby is in `tap-android-standby`. Keep the feature name `DeviceFeature.STANDBY_GESTURE_DETECTION`. On wake, the device restores the last operating mode and model.

## Classic-protocol air gestures

Classic firmware has no vision-model API. In Controller mode, `onAirMouseInputReceived` uses `AirMousePacket` constants:

`AIR_MOUSE_GESTURE_NONE` (0), `GENERAL` (1), `UP` / `DOWN` / `LEFT` / `RIGHT` and the `_TWO_FINGERS` variants, `INDEX_TO_THUMB_TOUCH` (10), `MIDDLE_TO_THUMB_TOUCH` (11).

Older TapXR continuous hand states (several times a second; take the majority of the last 3): `XR_AIR_GESTURE_NONE` (100), `XR_AIR_GESTURE_THUMB_INDEX` (101), `XR_AIR_GESTURE_THUMB_MIDDLE` (102). These overlap numerically with framed `UnifiedAirGesture` codes. Gate on `sdk.isV2Tap(id)` before `UnifiedAirGesture.fromCode`.

`onTapChangedState(id, state)` fires when an air-mouse packet has gesture 20. `state` is the device byte (`AirMousePacket.state`). The SDK treats `1` as air-mouse and then drops tap callbacks. That value is not `TapXRState.AIR_MOUSE` (4).

Force the modality with `startXRTappingState`, `startXRAirMouseState`, or `startXRUserControlState`. There is no separate `setInputType` method.
