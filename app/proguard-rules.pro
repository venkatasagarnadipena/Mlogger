# MLogger ProGuard / R8 Optimization Rules

# Keep data models and enums used for manual JSON serialization and SharedPreferences
-keepclassmembers enum com.example.mlogger.data.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    *;
}

-keep class com.example.mlogger.data.** {
    <fields>;
}

# Google ML Kit Text Recognition & Native JNI Rules
-keep class com.google.mlkit.** { *; }
-keep interface com.google.mlkit.** { *; }
-keep class com.google.android.gms.tasks.** { *; }
-keep class com.google.android.gms.vision.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text_common.** { *; }
-keep class com.google.android.libraries.vision.** { *; }
-keep class org.tensorflow.** { *; }
-keep class com.google.android.odml.** { *; }

# Keep native methods and C++ bindings
-keepclasseswithmembernames class * {
    native <methods>;
}

# Keep attributes required for reflection and ML Kit pipeline
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes InnerClasses
-keepattributes EnclosingMethod

-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
-dontwarn org.tensorflow.**
