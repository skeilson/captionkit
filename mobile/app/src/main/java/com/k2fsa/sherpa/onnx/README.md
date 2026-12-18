# Vendored sherpa-onnx Kotlin API

These files are copied unmodified from
[k2-fsa/sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) at tag **v2.0.4**
(`sherpa-onnx/kotlin-api/`), licensed under the Apache License 2.0.

They are the Kotlin side of sherpa-onnx's JNI bridge. The native library
(`libsherpa-onnx-jni.so`) looks these classes up by their exact package and
field names, so:

- the package must stay `com.k2fsa.sherpa.onnx`
- the files must come from the **same tag** as the native libraries that
  `scripts/fetch-native-deps.sh` downloads (`SHERPA_ONNX_VERSION`)

To upgrade sherpa-onnx, bump `SHERPA_ONNX_VERSION` in the fetch script and
replace these files with the ones from the new tag in the same commit.
