# Joyride PB 0.1.27-pb3

Personal Android fork of [Joyride v0.1.27](https://github.com/fundotinc/joyride/tree/v0.1.27) at e82b9444f984588687801605d6afc2551daadbb4. The separate package inc.fun.joyride.pb can coexist with upstream. Requires ARM Android 13+ and a ChatGPT account with Skydive access. Account limits and server availability still apply. This is an experimental client.

## PB3 voice controls

1. Start a voice session, select **Until Stop** and approve notifications, audio and screen sharing. This removes the local timer and enables locked voice and the separate Hey Bro listener. The option is remembered. You can change these settings in the menu.
2. Wait until connected. Say **Hey Bro**, pause for the beep and say **Lock my phone** or **Unlock my phone**. The first needs Joyride Controls (PB). The second asks Android to open its unlock screen. If the phone blocks the prompt, tap the unlock notification. Android decides whether to ask for a credential. A voice command cannot satisfy that check.
3. Locking ends screen capture and remote input. If the server continues the call, the unmuted microphone stays connected to ChatGPT. The listener processes the same microphone audio locally for short commands. Muting the call also pauses these commands. If the call ends on its own, Hey Bro can continue locally. This includes after a muted call ends. Press **Stop** in the notification to end both services.
4. To share the screen again after unlocking, stop and start a new sharing session. Network loss, quota, force stop, device policy or system power management can interrupt service. This does not grant unrestricted device access.

## Hey Bro

Open the three-dot menu when no session is running. Choose **Hey Bro · Memory & tasks → Enable Hey Bro**, grant microphone and notification access, and wait for “Listening locally”. Say **Hey Bro**, pause for the tone, then give one English command. Re-enable after reboot, force stop or sign-out. This is a foreground microphone service with a visible Stop action. It may drain the battery. It pauses for ordinary phone calls and typed screen sessions. Android and device power management may interrupt it.

- Try “What time is it”, “Battery level”, “Volume up”, “Volume down”, “Cancel” or “Lock my phone”. Wake words do not verify the speaker. Anyone nearby may trigger these commands, including while locked.
- With your phone unlocked, say “Remember I study Japanese” or “Remind me in five minutes to study”. Spoken times support one to fifteen minutes. Other recognized speech becomes a local draft for review. Voice recognition uses the included English Vosk model. Audio is processed in memory. Recognition can be inaccurate.
- In Memory & tasks, save notes or choose a date and time for a reminder. Schedule media volume down runs one local step automatically. It skips calls and delays over ten minutes. Android can delay alerts. Tap the alert, select the item and review the text before Run. A new screen session needs consent. Choose Delete to remove an item and its alarm. Notes and task drafts persist on this device across sign-outs until deleted or app storage is cleared. Avoid storing secrets. Use Require unlock to start to protect access to the list.
- Initial DNS or connection failures have up to three retries. Microphone retries back off to 30 seconds. Server limits, declined permissions and previously dispatched tasks are never automatically retried.

The Gradle build verifies the SHA-256 of the Vosk English 0.15 ZIP. If missing, the build downloads the model from Alpha Cephei. The APK works offline for the local commands. Skydive requires network access and eligibility. See app/src/main/assets/licenses for speech attribution.

## Setup and controls

1. Open Joyride PB, sign in, and enable Joyride Controls (PB) in Accessibility. This service can read and act on screen content. Avoid sharing sensitive screens.
2. Before starting, open the three-dot menu. Session length offers Until Stop, 10, 30, 60 or 120 minutes including connection time. Require unlock to start uses the system biometric or device credential prompt for new sessions. Stop remains available without authentication.
3. Start a voice session and approve microphone and screen sharing, or choose Run a typed task to submit one instruction without microphone access. Stay present while the app acts. Tap Stop to end the session.
4. During a session, the menu has Volume +, Volume − and Lock phone. Voice sessions also have microphone mute. The WebRTC client enables incoming voice playback when provided by the server. The app allows 30 seconds for setup and 12 seconds for temporary WebRTC disconnections. A closed channel, server termination or usage limit can end a session sooner.
5. Until Stop enables Voice while locked. If enabled, allow notifications. After connection, locking ends video and input. Unless muted, the microphone continues streaming to ChatGPT until the call ends. Tap the notification to stop. To share again after unlocking, stop and start a fresh session. Locking ends typed tasks. Some devices or servers may terminate voice on projection loss.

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
