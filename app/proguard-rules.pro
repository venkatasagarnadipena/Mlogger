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

# Google ML Kit Text Recognition & Component Discovery Rules
# (AAR consumer rules already keep @UsedBy*, zbuf protos, and native <methods>)
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    <init>();
}
-keep class com.google.mlkit.vision.text.TextRecognition { *; }
-keep class com.google.mlkit.vision.text.latin.TextRecognizerOptions { *; }

-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
-dontwarn org.tensorflow.**
