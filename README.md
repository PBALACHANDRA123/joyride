# Joyride PB 0.1.27-pb1

Personal Android fork of [Joyride v0.1.27](https://github.com/fundotinc/joyride/tree/v0.1.27) at e82b9444f984588687801605d6afc2551daadbb4. The separate package inc.fun.joyride.pb can coexist with upstream. Requires ARM Android 13+ and a ChatGPT account with Skydive access. Account limits and server availability still apply. This is an experimental client.

## Setup and controls

1. Open Joyride PB, sign in, and enable Joyride Controls (PB) in Accessibility. This service can read and act on screen content. Avoid sharing sensitive screens.
2. Before starting, open the three-dot menu. Session length offers 10, 30 (default), 60 or 120 minutes including connection time. Require unlock to start uses the system biometric or device credential prompt for new sessions. Stop remains available without authentication.
3. Start a voice session and approve microphone and screen sharing, or choose Run a typed task to submit one instruction without microphone access. Stay present while the app acts. Tap Stop to end the session.
4. During a session, the menu has Volume +, Volume − and Lock phone. Voice sessions also have microphone mute. The WebRTC client enables incoming voice playback when provided by the server. The app allows 30 seconds for setup and 12 seconds for temporary WebRTC disconnections. A closed channel, server termination or usage limit can end a session sooner.
5. Voice while locked is off by default. If enabled, allow notifications. After connection, locking ends video and input. Unless muted, the microphone continues streaming to ChatGPT until the call ends. Tap the notification to stop. To share again after unlocking, stop and start a fresh session. Locking ends typed tasks. Some devices or servers may terminate voice on projection loss.

## Device checks before relying on the build

- Confirm cancellation of biometric or screen consent never starts sharing. Test widget and Quick Settings starts too.
- Test a short voice call with headphones and speaker, then a session longer than ten minutes if allowance permits. Check volume, mute, temporary network loss and Stop.
- Lock with the voice option off and on. Confirm screen control ends, notification stops voice, and unlocking never automatically reopens sharing.
- Try a harmless typed task with microphone permission denied. Check that Android shows screen sharing and no microphone use.
- Cellular and other apps’ calls can compete for audio. This build does not capture another call or provide desktop feature parity.

## Develop

Use JDK 21, Android SDK 37, Build Tools 37.0.0 or 36.0.0, and Node 24+. Set `JAVA_HOME` and `ANDROID_HOME`.

For a debug build, run `./gradlew assembleDebug` and install `app/build/outputs/apk/debug/app-debug.apk`.
Look for **Joyride PB** and **Joyride Controls (PB)** when testing alongside the release app.

```sh
./gradlew testDebugUnitTest lintRelease
node --test tests/*.test.mjs
./gradlew connectedDebugAndroidTest  # Set ANDROID_SERIAL first
```

The [device benchmark](docs/benchmark.md) runs locally without a ChatGPT account.

## Release

Use a private signing keystore with alias skydroid. Set SKYDROID_STORE to the absolute path and SKYDROID_PASSWORD to its password locally. Run ./gradlew assembleRelease and verify the APK with apksigner. Signing credentials are excluded from source. An APK signed with a different key requires uninstalling the old PB build first, which clears its data.

Upstream code is distributed under the [MIT License](LICENSE). This fork is unaffiliated with OpenAI and the upstream team.
