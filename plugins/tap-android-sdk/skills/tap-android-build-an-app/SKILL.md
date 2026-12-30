---
name: tap-android-build-an-app
description: >-
  Build a complete Android app or interactive experience controlled by a Tap —
  games, presentations, media control, or creative tools. Use when the user
  asks to build, make, or create something with their Tap on Android. Start
  with tap-android-getting-started: TapSdkFactory.getDefault, registerTapListener,
  resume and pause. getDefault() alone delivers no taps.
---

# Build an Android app with a Tap

The user may not be an Android developer. Keep the project small, say how to run it (Android Studio, Run 'app'), and test with the real device.

TapBand uses the same BLE API as TapXR. TapBand is coming soon (not for sale): https://www.tapwithus.com/tapband-waitlist/. Current TapXR developer firmware reports the full gesture set.

## Workflow

1. **Ask** (only what is missing): device (Tap Strap / Tap Strap 2 / TapXR / TapBand / TapWB / TapClip), Android version, and what the app should do. If they name TapBand, TapWB, or TapClip, write the same framed-protocol code as TapXR.
2. **Connect first.** Follow `tap-android-getting-started` and confirm taps arrive before building anything else. Order: `TapSdkFactory.getDefault(context)`, `registerTapListener`, `resume()` / `pause()`.
3. **Pick the input** (load the matching skill):
   - finger taps and combos: `tap-android-tapping`
   - swipes, pinches, fist (processed path preferred): `tap-android-vision-models`
   - pointer, tilt, rotation: `tap-android-imu-motion`
   - twist-to-adjust value: `tap-android-knob` (framed protocol)
   - directions + select + drag/rotate: `tap-android-dpad` (framed protocol)
   - data recording: `tap-android-raw-sensors`
   - standby and wake: `tap-android-standby` (framed protocol)
4. **Build one interaction, test it with the user, then add the next.**
5. **Give feedback**: on-screen state, and haptics only after the human approves a haptics plan (see **Haptics** below).
6. **Deliver**: one Android Studio module, the Maven dependency, and the permission block from `tap-android-getting-started`.

## Core pattern

SDK callbacks are not the main thread. Copy the event and update the UI on the main looper. Do not draw in the callback.

```java
private final Handler main = new Handler(Looper.getMainLooper());

@Override
public void onTapInputReceived(String id, int data, int repeatData) {
    main.post(() -> {
        status.setText("Connected");
        applyTap(data);
    });
}
```

Show connection status on screen: "Waiting for Tap…", then the device name from `sdk.getCachedTap(id)` inside `onTapConnected` / `onTapChanged`, and "Disconnected" from `onTapDisconnected`. Show reconnects on screen. Do not vibrate on reconnect.

Add a keyboard or button fallback (volume keys, on-screen buttons) so the screen can be tried in the emulator with no Tap. The emulator will not connect to a real Tap.

## Air gestures

The SDK filters air-gesture packets automatically. Prefer `onXRAirGestureReceived` for click, drag, drop, fist, and swipe UI. A latched hold is released only after 100 ms of consecutive idle. Processed swipes are at least 300 ms apart. Load `tap-android-vision-models` for the full mapping.

```java
@Override
public void onXRAirGestureReceived(String id, XRAirGesture gesture) {
    switch (gesture) {
        case SWIPE_LEFT: previousItem(); break;
        case CLICK_INDEX: selectItem(); break;
        case DRAG_INDEX: beginGrab(); break;
        case DROP: endGrab(); break;
        default: break;
    }
}
```

The raw `onAirMouseInputReceived` callback still fires for the same packets. Use one callback or the other for a given action. Use the raw callback when the app needs the original codes (knob and D-Pad templates do this). Do not filter `onXRAirGestureReceived` a second time.

## Haptics

Use haptics to tell the user that a gesture has been registered, without overwhelming them.

- **Agree on a plan first.** Before wiring in any haptic, follow the verification instruction in this section: propose which events buzz, with which pattern and duration, and wait for the human's approval.
- **One haptic per registered gesture.** Vibrate once when an actionable gesture is detected. Do not vibrate on repeated packets, every knob step, continuous dragging or cursor movement. If one gesture produces several events, choose one of them.
- **Send the vibration** with `sdk.vibrate(tapIdentifier, durations)`. Pass alternating on and off durations in milliseconds, starting with on, in 10 ms steps. A sequence can contain up to 18 values. The minimums in this guidance are stricter than the values the SDK technically accepts.

| Device | Motors | Single haptic | Bursts |
|--------|--------|---------------|--------|
| TapXR, Tap Strap, Tap Strap 2 | TapXR: ERM, more prominent vibration | At least 100 ms | At least 50 ms per pulse |
| TapBand | LRA, subtler vibration | 100 ms | 40 ms per pulse |
| TapWB, TapClip | LRA, subtler vibration | 100 ms | 40 ms per pulse |

- **Never go below these minimums.** On TapXR, Tap Strap and Tap Strap 2, a single haptic is at least 100 ms. 50 ms pulses are only for bursts, for example 50 ms on, 100 ms off, 50 ms on. On TapBand, TapWB and TapClip, use 100 ms for a single haptic and 40 ms per pulse in bursts. Limit bursts to 3 pulses, with at least a 100 ms pause between pulses.
- **Several or unknown devices.** If the app supports several device models, use the longest values: those for TapXR, Tap Strap and Tap Strap 2. If the device is unknown, ask the developer which device the app targets, and use the same longer values until then.
- **Reserve bursts** for less frequent events, such as an error or the end of a mode, so they remain distinct from ordinary confirmations.
- **Follow the approved plan.** Wire in exactly the haptics the human approved. Do not add separate settings to turn individual haptics on or off.

**Verify the haptics plan with the human.** Before adding or changing any vibration code, show the human a haptics plan. For each device the app supports, list every event that will vibrate, why it needs feedback, and the pattern: each vibration and pause in milliseconds, plus the total duration. Also list the main events that will stay silent. Check that every vibration meets the minimum for that device and that a single gesture does not trigger several vibrations. Combine the recommendations from all skills used in the app into one plan. Do not wire in haptics until the human explicitly approves the plan, even when copying a template that already contains vibrations. If the human requests changes, show the revised plan and wait again. Ask again if a later change adds a haptic event or changes a pattern. Wire in only the approved plan, without adding settings to enable or disable individual haptics.

## Standby

Framed-protocol standby is in `tap-android-standby`. By default the device handles double pinch. Listen for `onTapStandbyStateChanged`. On wake, the device restores its settings.

## Lifecycle

```java
@Override protected void onResume() { super.onResume(); sdk.resume(); }
@Override protected void onPause()  { super.onPause();  sdk.pause(); }
```

`pause()` returns the Tap to Text mode so it works as a keyboard in other apps. That is the right default.

If the app must keep receiving taps while stopped, call `sdk.disablePauseResumeHandling()` and tell the user the Tap will not return to keyboard mode by itself. Do this only when they asked for background input.

Unregister the listener in `onDestroy`. Call `sdk.close()` only when the process is done with Bluetooth (it releases the shared manager from `TapSdkFactory`).

## Output

| Output | How |
|--------|-----|
| On-screen UI | Views or Jetpack Compose. Post callback results to the main thread. |
| Sound | `SoundPool` or `ToneGenerator` from the main thread. |
| Another Activity in the same app | Start it from the main-thread handler. |
| The system back / home action | An `AccessibilityService` the user turns on in Settings. Prefer in-app controls. Do not ship an accessibility service for an app that only needs its own UI. |

Do not add libraries to the SDK module. App dependencies belong in the app `build.gradle`.

## Rules

- Dependency: `implementation 'io.github.tapwithus:tap-android-sdk:0.3.6'` with `mavenCentral()`.
- Handle classic and framed protocols unless the user named the device. `sdk.isV2Tap(id)` is the framed-protocol check, not "SDK v2".
- One `TapSdk` can see several paired Taps. Key state by `tapIdentifier`.
- `minSdk` of the SDK is 23. Runtime Bluetooth permission is required on API 31+.
- Prefer `onXRAirGestureReceived` for click / drag / drop / swipe UI. The SDK applies this filtering automatically. Keep `onAirMouseInputReceived` when you need the raw codes.
- Read the Haptics section in this skill, and get the human's approval for the haptics plan before wiring it in.
- Standby: `tap-android-standby`.
- If the device does not connect, use the troubleshooting table in `tap-android-getting-started`.
- There is no simulator. Ask the user what they see on the device.
