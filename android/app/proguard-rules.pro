# KubeNexus Proguard / R8 Configuration

# Go Mobile JNI Bridge
-keep class go.** { *; }
-keep class client.** { *; }
-keep class argocd.** { *; }
# Registered by name in ghostty_bridge.c, which fails to load if one is missing.
-keep class dev.hridaya.kubenexus.core.terminal.GhosttyBridge {
    native <methods>;
}

# Strip verbose and debug logging from release builds. Those calls carry cluster names,
# contexts and server addresses, which have no place in a shipped build's logcat (the
# in-app log viewer can export it). Warnings and errors, already sanitized, are kept.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}

# Glance creates these by reflection, but its own rule keeps the class without the constructor.
-keepclassmembers class * extends androidx.glance.appwidget.action.ActionCallback {
    <init>();
}

# Glance tells widgets apart by class and remembers the names, so they may not be merged or renamed.
-keep class * extends androidx.glance.appwidget.GlanceAppWidget
