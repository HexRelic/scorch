# Scorch keeps no reflective entry points beyond the Android component classes,
# which AGP keeps automatically from the merged manifest.

# Kotlin coroutines internals referenced only from the service worker.
-dontwarn kotlinx.coroutines.**

# Keep our enum names: they are persisted by name into DataStore.
-keepclassmembers enum io.github.hexrelic.scorch.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Strip all log output from release builds.
-assumenosideeffects class android.util.Log {
    public static *** v(...);
    public static *** d(...);
    public static *** i(...);
    public static *** w(...);
    public static *** e(...);
}
