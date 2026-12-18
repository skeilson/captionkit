# sherpa-onnx's native code looks up these Kotlin classes and fields by name
# through JNI, so they must never be renamed or removed.
-keep class com.k2fsa.sherpa.onnx.** { *; }
