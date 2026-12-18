# CaptionKit Mobile

Live captions on your phone, built for [GrapheneOS](https://grapheneos.org).
Set the phone on the table and read what people around you are saying, with
speech recognized entirely on the device.

CaptionKit Mobile is the Android companion to [desktop CaptionKit](../README.md),
which captions a whole room from several USB microphones. This app covers the
one-to-one and small-group case, filling the gap left by Google's Live
Transcribe, which depends on Google services.

> **Status: phase 1, proof of life.** The app builds in CI but hasn't been
> tested on a phone yet. The goal of this phase is to find out whether
> on-device streaming recognition is accurate and fast enough on a Pixel 9 or 10.

> **Accessibility note.** Like desktop CaptionKit, this is an assistive tool,
> not a replacement for CART captioning or sign language interpreting.

## How it's different

- **No network access at all.** The app doesn't request Android's `INTERNET`
  permission, so audio and captions physically can't leave the phone. CI
  checks every APK for this and fails the build if the permission appears.
- **No Google dependencies.** No Play Services or Firebase; nothing to sandbox.
- **Streaming recognition.** It uses [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx)
  models built for live audio. Words appear while you speak (grey), then settle
  into finished lines (white). This avoids the chunk-boundary errors desktop
  CaptionKit gets from Whisper.
- **One permission:** the microphone.

## Features (phase 1)

- Live captions from the phone's microphone, newest text at the bottom
- Large, adjustable text on a black background; the screen stays on while captioning
- Input level meter, so you can see the mic is hearing the room
- Corrections list for mis-heard words, in the same format as desktop
  CaptionKit's `config.yaml`, so you can paste a list from one to the other
- Diagnostics screen: input level, real-time factor, raw model output, crash log
- English only

## Two builds to compare

Each build bundles a different speech model. They install side by side, so you
can compare them on the same conversation, the way desktop CaptionKit lets you
switch between Whisper and Moonshine.

| Build | Model | APK size (approx.) | Expect |
|---|---|---|---|
| `nemotron` | NVIDIA Nemotron Speech Streaming 0.6B, int8, 560 ms chunks | ~650 MB | Best accuracy, with punctuation and capitalization. Heavier on CPU and battery. |
| `zipformer` ("lite") | k2-fsa streaming Zipformer, English, 2023 | ~100 MB | Fast and light. Expected to be less accurate on conversational speech; no punctuation. |

## Install

1. Open the repo's **Actions** tab, pick the latest **Mobile build** run, and
   download `captionkit-mobile-nemotron-debug` (and/or `-zipformer-debug`)
   from **Artifacts**.
2. Unzip it to get the `.apk`.
3. Install it, either:
   - **On the phone:** open the APK from Files. GrapheneOS asks you to allow
     installs from that app the first time.
   - **From your Mac with adb** (see below): `adb install -r app-nemotron-debug.apk`
4. Open **CaptionKit**, tap **Start**, and allow microphone access.

These are debug builds signed with a temporary key, so a newer build may
refuse to install over an older one. If that happens, uninstall the old one
first. (Stable release signing is on the roadmap.)

## Debugging without Android Studio

**Diagnostics screen.** Settings → Diagnostics shows the input level, how fast
the model keeps up (real-time factor), the raw model output, and any saved
crash log, which you can share from the phone.

**Live logs with adb.** Install Android's command-line tools on your Mac:

```bash
brew install android-platform-tools
```

On the phone, turn on **Developer options** (tap Settings → About phone →
Build number seven times), then **USB debugging** or **Wireless debugging**.
Connect, accept the prompt on the phone, and run:

```bash
adb devices                       # the phone should be listed
adb install -r app-nemotron-debug.apk
adb logcat --pid="$(adb shell pidof -s io.github.skeilson.captionkit.mobile)"
```

Turn USB debugging off again when you're done testing; it widens the phone's
attack surface.

**If the app crashes as soon as the model loads,** try Settings → Apps →
CaptionKit → **Exploit protection compatibility mode** as a test. If that
fixes it, the native speech engine is clashing with GrapheneOS's hardened
memory allocator; please report it rather than leaving the mode on.

## Building it yourself (optional)

CI builds every push, so you don't need to. To build locally you need JDK 17
and the Android SDK (`ANDROID_HOME` set), then from this folder:

```bash
./scripts/fetch-native-deps.sh nemotron      # or: zipformer, or no argument for both
./gradlew testNemotronDebugUnitTest lintNemotronDebug assembleNemotronDebug
```

The APK lands in `app/build/outputs/apk/nemotron/debug/`.

`fetch-native-deps.sh` downloads sherpa-onnx's prebuilt native libraries and
the speech models from sherpa-onnx's GitHub releases. They're too large for
git, so they're fetched at build time and checked against the SHA-256 sums in
`scripts/checksums.sha256`.

## Project layout

```
mobile/
├── app/src/main/java/io/github/skeilson/captionkit/mobile/
│   ├── engine/SpeechEngine.kt     loads the sherpa-onnx streaming model
│   ├── engine/CaptionSession.kt   microphone capture and recognition loop
│   ├── text/Corrections.kt        find/replace fixes (desktop config format)
│   ├── text/TextFormat.kt         tidies raw model output
│   ├── CaptionViewModel.kt        app state
│   ├── CrashLog.kt                on-device crash log
│   └── ui/                        caption, settings and diagnostics screens
├── app/src/main/java/com/k2fsa/sherpa/onnx/   vendored sherpa-onnx Kotlin API
├── app/src/test/                  unit tests
├── scripts/fetch-native-deps.sh   downloads native libraries and models
└── gradle/libs.versions.toml      dependency versions (tracked by Dependabot)
```

## Roadmap

See [NOTES.md](NOTES.md).

## License

CaptionKit Mobile is licensed under the [Apache License 2.0](LICENSE).
Third-party components and model licenses are listed in [NOTICE](NOTICE).
Desktop CaptionKit, in the parent folder, is MIT-licensed.
