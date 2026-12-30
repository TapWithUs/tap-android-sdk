---
name: tap-android-standby
description: >-
  Handle Tap standby on Android with the framed BLE protocol. Use for standby,
  sleep, wake, double pinch, STANDBY_GESTURE_DETECTION, inactivity timeout, or
  host-controlled standby. Requires tap-android-getting-started order:
  getDefault, registerTapListener, resume and pause.
---

# Standby (Android)

Standby uses the framed protocol (`sdk.isV2Tap(id)`). Classic firmware has no standby API.

Standby gesture detection (`DeviceFeature.STANDBY_GESTURE_DETECTION`) controls autonomous standby transitions. It is on by default. When it is on, the device IMU detects a double pinch: a double pinch while the device is active puts it into standby, and a double pinch during standby wakes it. The device changes state on its own. There is no separate double-pinch event. The app receives the resulting state change through `onTapStandbyStateChanged`.

- In standby, the camera is off and Bluetooth stays connected. Raw IMU data keeps streaming if that feature is enabled.
- Double pinches are ignored while haptics are playing and for 500 ms after any standby transition.
- The app can get or set the standby state at any time.
- On wake, the device restores the IMU settings, the detectors, the feature flags (which are kept during standby), and the camera with the last operating mode and model set by the app. The app does not need to re-apply anything. An operating mode or model set during standby is applied on wake.
- Default settings return only after a reboot or a wake from hibernation.

Keep the feature name `STANDBY_GESTURE_DETECTION`. Do not use `TRIGGER_DETECTIONS` or `STREAM_ON_TRIGGER` for standby.

Callbacks may run off the main thread. Post UI work to the main thread.

## API

```java
sdk.setFeature(id, DeviceFeature.STANDBY_GESTURE_DETECTION, true);  // or false
sdk.getFeature(id, DeviceFeature.STANDBY_GESTURE_DETECTION, callback);
sdk.setStandbyState(id, true);   // or false to wake
sdk.getStandbyState(id, callback);
```

State callback: `onTapStandbyStateChanged(id, standby)`.

`get*` replies are async. The value is null on a 2 second timeout. Setters queue a write. They do not confirm that the device applied it.

Register the listener before connect. After connect or reconnect, read the current standby state.

## (a) Default: the device handles double pinch

Leave standby gesture detection on, or turn it back on if the app previously disabled it. Listen for `onTapStandbyStateChanged` to keep the UI in sync. Pause inactivity timing during standby. Ignore vision events until the device is active. Double pinch wakes the device.

Optionally, the app can also send the device to standby after 10–20 seconds of inactivity, or when it recognizes a dedicated vision gesture such as a fist hold. Reset the inactivity timer on meaningful gestures, not on continuous sensor data. The app implements the timer itself. Serialize calls to enter standby so a timeout and a vision gesture do not send the same transition twice.

```java
boolean standby = false;

void syncStandby(boolean isStandby) {
    standby = isStandby;
    showStandby(isStandby);
    if (isStandby) {
        stopInactivityTimer();
    } else {
        restartInactivityTimer(); // device restored its settings
    }
}

@Override
public void onTapStandbyStateChanged(@NonNull String tapIdentifier, boolean isStandby) {
    if (id.equals(tapIdentifier)) {
        runOnUiThread(() -> syncStandby(isStandby));
    }
}

void connect() {
    sdk.getStandbyState(id, (tapIdentifier, isStandby) -> {
        if (isStandby != null) {
            runOnUiThread(() -> syncStandby(isStandby));
        }
    });
}

void enterStandby() { // optional: timeout or fist hold
    if (!standby) {
        sdk.setStandbyState(id, true);
    }
}
```

After a host-initiated change, the app can read `getStandbyState` to confirm it. Stop the inactivity timer on disconnect.

## (b) Host-only: the app controls every transition

Turn standby gesture detection off. The device no longer enters or leaves standby on a double pinch. Only the app changes the standby state. The user then has no gesture to wake the device, so the app must provide its own wake path, such as a Wake button, before sending the device to standby. Keep using `onTapStandbyStateChanged`. Read the current state after connecting.

When switching to host-only control, read back the feature. Send the device to standby only after you confirm that standby gesture detection is off.

```java
void useHostOnly() {
    ensureWakeButton();
    sdk.setFeature(id, DeviceFeature.STANDBY_GESTURE_DETECTION, false);
    sdk.getFeature(id, DeviceFeature.STANDBY_GESTURE_DETECTION, (tapIdentifier, enabled) -> {
        if (Boolean.FALSE.equals(enabled)) {
            // host-only is active; a later enterStandby() is allowed
        }
    });
}

void onWakeButton() { // host-only wake path
    sdk.setStandbyState(id, false);
}
```

## See also

- Connection: `tap-android-getting-started`
- Air gestures: `tap-android-vision-models`
- Full apps: `tap-android-build-an-app`
- API: `tap-android-sdk` (`reference.md`)
