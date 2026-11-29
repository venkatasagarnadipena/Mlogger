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

# AndroidX Core & Compose rules are packaged in library consumer rules
