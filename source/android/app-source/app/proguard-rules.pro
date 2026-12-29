# The shrinker (R8) removes and renames code. These classes are looked up by name from native code, which R8 can't see.
-keep class ai.onnxruntime.** { *; }
-keep class org.opencv.core.** { *; }
