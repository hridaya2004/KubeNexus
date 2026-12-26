# KubeNexus Proguard / R8 Configuration

# Go Mobile JNI Bridge
-keep class go.** { *; }
-keep class client.** { *; }
-keep class argocd.** { *; }
# Registered by name in ghostty_bridge.c, which fails to load if one is missing.
-keep class dev.hridaya.kubenexus.core.terminal.GhosttyBridge {
    native <methods>;
}

# Generics, inner classes and runtime annotations that reflection-based code reads. The
# libraries bundled here (coroutines, Room, Hilt) ship their own consumer rules.
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,AnnotationDefault

# kotlinx.serialization
# The library ships consumer rules, but the generated serializers are reached
# reflectively via a companion, so the DTOs are kept explicitly. Without this a
# minified release build fails to decode cluster responses at runtime while debug
# builds work, which is an expensive class of bug to discover on device.
-keepclassmembers class dev.hridaya.kubenexus.data.source.remote.dto.** {
    *** Companion;
}
-keepclasseswithmembers class dev.hridaya.kubenexus.data.source.remote.dto.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}

# Strip verbose and debug logging from release builds. Those calls carry cluster names,
# contexts and server addresses, which have no place in a shipped build's logcat (the
# in-app log viewer can export it). Warnings and errors, already sanitized, are kept.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
