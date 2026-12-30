# MS Masih Play — R8 / ProGuard Rules

# Preserve source line numbers for readable crash diagnostics while hiding file names
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve annotations, generics, and enclosing metadata used by Room, Compose, Coroutines, and Firebase
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Room Database & generated implementations
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.data.local.**_Impl {
    <init>(...);
}

# Media3 / ExoPlayer / Cast reflective entry points
-keep class androidx.media3.cast.DefaultCastOptionsProvider {
    public <init>();
}
-keep class * implements com.google.android.gms.cast.framework.OptionsProvider {
    public <init>();
}
-keep class androidx.media3.exoplayer.offline.DownloadService { *; }
-keep class com.example.data.downloads.MsMasihDownloadService { *; }

# Keep Android manifest components instantiated by the OS
-keep public class com.example.MainActivity { *; }
-keep public class com.example.data.notifications.ComingSoonReminderReceiver { *; }
-keep public class com.example.data.notifications.ContinueWatchingReminderReceiver { *; }
-keep public class com.example.data.notifications.BootReminderReceiver { *; }

# Keep Kotlin Coroutines debug/service loader classes safely
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# Preserve domain enums used via values()/valueOf() or string IDs
-keepclassmembers enum com.example.domain.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep BuildConfig fields referenced reflectively if any
-keepclassmembers class com.example.BuildConfig {
    public static final <fields>;
}

# Media3 optional extensions / legacy Cast modules ship references to optional dependencies
-dontwarn androidx.media3.exoplayer.rtsp.**
-dontwarn androidx.media3.exoplayer.smoothstreaming.**
