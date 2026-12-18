# CaptionKit Mobile — Notes & Roadmap

## Goal

A "Live Transcribe for GrapheneOS": an offline, network-free captioning app
with no Google dependencies, built on a streaming speech engine.

## Decisions so far

- **Engine: sherpa-onnx streaming transducers**, not Whisper. Desktop
  CaptionKit showed that chunked Whisper garbles words at chunk boundaries
  and hallucinates on silence. Streaming models avoid both.
- **No `INTERNET` permission.** Models ship inside the APK for now. CI fails
  any build whose APK requests network access.
- **Two flavors (nemotron, zipformer)** to compare accuracy vs. speed on
  real hardware before committing to one.
- **Apache-2.0** for this folder, matching sherpa-onnx and avoiding GPLv3,
  which GrapheneOS won't integrate.
- **Target: Pixel 9 / 10 series, English only** for now.
- **Lives in the CaptionKit repo** (`mobile/`), built by its own workflow.

## Phases

1. **Proof of life** ← current. Mic → streaming model → captions on screen.
   Answers the main question: is accuracy and lag good enough on a Pixel?
2. **Live Transcribe basics.** Polish the caption view; save/copy transcript;
   haptic or visual cue when speech starts.
3. **Real-world use.** Foreground service so captions continue with the
   screen off; USB and Bluetooth microphone selection; transcripts saved
   locally in the same format as desktop CaptionKit and shareable.
4. **Release.** Stable release signing, GitHub releases, Accrescent and/or
   F-Droid, and a post on the GrapheneOS forum.

## First on-device test checklist

- [ ] Both builds install and load their model (note load time in Diagnostics)
- [ ] Real-time factor stays below 1.0 while talking (Diagnostics)
- [ ] Accuracy: read a paragraph aloud; have a normal conversation; try a noisy room
- [ ] Lag between speaking and text appearing feels acceptable
- [ ] Lines end at natural pauses (not too early, not too late)
- [ ] Battery drain over 30 minutes of captioning
- [ ] Corrections apply to finished lines and the live line
- [ ] No crash entries in Diagnostics

## Known limitations / to do

- **Pin download checksums.** The first CI run prints each download's
  SHA-256 as a warning. Copy those lines into `scripts/checksums.sha256`,
  then add `--require-pinned` to the fetch step in `.github/workflows/mobile.yml`.
- **Debug signing.** CI builds are signed with a throwaway debug key, so
  updates may need an uninstall first. Phase 4: a release key stored as a
  GitHub Actions secret.
- **APK size.** The Nemotron APK is ~650 MB because the model is bundled.
  Before store release, consider separate model packages (as GrapheneOS plans
  for its own speech services) or a user-imported model file.
- **Captions stop when the app is in the background.** Android blocks
  background mic access without a foreground service (phase 3).
- **Hotwords.** Transducer models support boosting specific words (similar to
  Whisper's `initial_prompt`). Could be driven by the corrections list.
- **CodeQL for Kotlin.** Check that the repo's CodeQL default setup picks up
  the Kotlin code; switch to an advanced setup if it doesn't.
- **ABIs.** Only arm64-v8a is packaged (all supported Pixels).
