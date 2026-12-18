#!/usr/bin/env bash
#
# Downloads what CaptionKit Mobile needs at build time but doesn't keep in git:
#
#   1. sherpa-onnx's prebuilt native libraries (arm64-v8a) -> app/src/main/jniLibs/
#   2. the speech model for each build flavor              -> app/src/<flavor>/assets/model/
#
# Usage:
#   scripts/fetch-native-deps.sh            # libraries + every model
#   scripts/fetch-native-deps.sh nemotron   # libraries + one model
#   scripts/fetch-native-deps.sh zipformer
#
# Downloads are cached in .deps-cache/ and checked against the SHA-256 sums in
# scripts/checksums.sha256. A file with no pinned sum prints its sum so it can
# be added; pass --require-pinned to make that an error instead.

set -euo pipefail

# Must match the tag the files in app/src/main/java/com/k2fsa/sherpa/onnx/ came from.
SHERPA_ONNX_VERSION="v2.0.4"
RELEASES="https://github.com/k2-fsa/sherpa-onnx/releases/download"

MOBILE_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APP_DIR="$MOBILE_DIR/app"
CACHE_DIR="${CAPTIONKIT_CACHE_DIR:-$MOBILE_DIR/.deps-cache}"
CHECKSUMS="$MOBILE_DIR/scripts/checksums.sha256"
REQUIRE_PINNED=false

log() { printf '%s\n' "$*" >&2; }

sha256_of() {
    if command -v sha256sum >/dev/null 2>&1; then
        sha256sum "$1" | cut -d' ' -f1
    else
        shasum -a 256 "$1" | cut -d' ' -f1   # macOS
    fi
}

verify() {
    local file="$1" name actual expected
    name="$(basename "$file")"
    actual="$(sha256_of "$file")"
    expected="$(awk -v n="$name" '$2 == n { print $1 }' "$CHECKSUMS")"

    if [ -z "$expected" ]; then
        if [ "$REQUIRE_PINNED" = true ]; then
            log "ERROR: $name has no pinned checksum in scripts/checksums.sha256"
            exit 1
        fi
        log "WARNING: $name has no pinned checksum. To pin it, add this line to"
        log "scripts/checksums.sha256:"
        log "$actual  $name"
        if [ -n "${GITHUB_ACTIONS:-}" ]; then
            echo "::warning title=Unpinned download::$actual  $name"
        fi
    elif [ "$expected" != "$actual" ]; then
        log "ERROR: checksum mismatch for $name"
        log "  expected $expected"
        log "  got      $actual"
        rm -f "$file"
        exit 1
    else
        log "Checksum OK: $name"
    fi
}

# Downloads a URL into the cache (once) and sets DOWNLOADED to the local path.
# (A variable rather than printing the path, so that warnings printed while
# verifying can't end up mixed into it.)
DOWNLOADED=""
download() {
    local url="$1" name dest
    name="$(basename "$url")"
    dest="$CACHE_DIR/$name"
    if [ ! -f "$dest" ]; then
        log "Downloading $name"
        curl --fail --location --retry 3 --silent --show-error --output "$dest.part" "$url"
        mv "$dest.part" "$dest"
    fi
    verify "$dest"
    DOWNLOADED="$dest"
}

fetch_libs() {
    local out="$APP_DIR/src/main/jniLibs/arm64-v8a"
    local archive marker tmp libdir
    marker="$out/.source"
    archive="sherpa-onnx-$SHERPA_ONNX_VERSION-android.tar.bz2"

    if [ -f "$marker" ] && [ "$(cat "$marker")" = "$archive" ]; then
        log "Native libraries already in place ($SHERPA_ONNX_VERSION)"
        return
    fi

    download "$RELEASES/$SHERPA_ONNX_VERSION/$archive"
    local path="$DOWNLOADED"
    tmp="$(mktemp -d)"
    tar -xjf "$path" -C "$tmp"
    libdir="$(find "$tmp" -type d -name arm64-v8a | head -n 1)"
    if [ -z "$libdir" ]; then
        log "ERROR: no arm64-v8a folder found in $archive"
        exit 1
    fi
    rm -rf "$out"
    mkdir -p "$out"
    # The JNI library needs only ONNX Runtime; the archive's C and C++ API
    # libraries aren't used by the app, so they're left out to save space.
    cp "$libdir/libsherpa-onnx-jni.so" "$libdir/libonnxruntime.so" "$out/"
    echo "$archive" > "$marker"
    rm -rf "$tmp"
    log "Native libraries installed:"
    ls -lh "$out" >&2
}

# fetch_model FLAVOR ARCHIVE_DIR ENCODER DECODER JOINER
# Copies the model's files into app/src/FLAVOR/assets/model/ under fixed
# names (encoder.onnx, decoder.onnx, joiner.onnx, tokens.txt) so the app
# code doesn't depend on which model a build uses.
fetch_model() {
    local flavor="$1" dir="$2" encoder="$3" decoder="$4" joiner="$5"
    local out="$APP_DIR/src/$flavor/assets/model"
    local archive="$dir.tar.bz2"
    local marker="$out/.source"

    if [ -f "$marker" ] && [ "$(cat "$marker")" = "$archive" ]; then
        log "Model for '$flavor' already in place ($dir)"
        return
    fi

    local tmp
    download "$RELEASES/asr-models/$archive"
    local path="$DOWNLOADED"
    tmp="$(mktemp -d)"
    tar -xjf "$path" -C "$tmp" \
        "$dir/$encoder" "$dir/$decoder" "$dir/$joiner" "$dir/tokens.txt"

    rm -rf "$out"
    mkdir -p "$out"
    mv "$tmp/$dir/$encoder" "$out/encoder.onnx"
    mv "$tmp/$dir/$decoder" "$out/decoder.onnx"
    mv "$tmp/$dir/$joiner" "$out/joiner.onnx"
    mv "$tmp/$dir/tokens.txt" "$out/tokens.txt"
    echo "$archive" > "$marker"
    rm -rf "$tmp"
    log "Model for '$flavor' installed:"
    ls -lh "$out" >&2
}

fetch_nemotron() {
    fetch_model nemotron \
        "sherpa-onnx-nemotron-speech-streaming-en-0.6b-560ms-int8-2026-04-25" \
        encoder.int8.onnx decoder.int8.onnx joiner.int8.onnx
}

fetch_zipformer() {
    fetch_model zipformer \
        "sherpa-onnx-streaming-zipformer-en-2023-06-26" \
        encoder-epoch-99-avg-1-chunk-16-left-128.int8.onnx \
        decoder-epoch-99-avg-1-chunk-16-left-128.onnx \
        joiner-epoch-99-avg-1-chunk-16-left-128.onnx
}

main() {
    local target="all"
    for arg in "$@"; do
        case "$arg" in
            --require-pinned) REQUIRE_PINNED=true ;;
            all|nemotron|zipformer) target="$arg" ;;
            *) log "Unknown argument: $arg"; exit 2 ;;
        esac
    done

    mkdir -p "$CACHE_DIR"
    fetch_libs
    case "$target" in
        nemotron) fetch_nemotron ;;
        zipformer) fetch_zipformer ;;
        all) fetch_nemotron; fetch_zipformer ;;
    esac
    log "Done."
}

main "$@"
