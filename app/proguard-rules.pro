# Wave Radio R8 / ProGuard optimization rules

# Preserve @Keep annotated models (e.g. CloudUserData for Firestore)
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Firebase Firestore & Auth models
-keep class com.example.firebase.CloudUserData { *; }
-keepclassmembers class com.example.firebase.** {
    public <init>(...);
}

# Room Database entities, DAOs, and generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
-keep class com.example.data.WaveCastDatabase_Impl { *; }

# Media3 / ExoPlayer services & session callbacks
-keep class com.example.playback.PlaybackService { *; }
-keep class com.example.playback.WebPlaybackService { *; }
-keep class androidx.media3.** { *; }

# Kotlin Coroutines & Metadata
-keepattributes Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# Strip verbose debug and info logs in release builds while preserving warnings/errors
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
    public static int i(...);
}
