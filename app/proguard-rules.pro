# DuskWall R8 / ProGuard keep rules

# Preserve line numbers for readable stack traces
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlinx Serialization & Unsplash DTO models
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.duskwall.app.**$$serializer { *; }
-keepclassmembers class com.duskwall.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.duskwall.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.duskwall.app.data.remote.** { *; }

# Retrofit & Gson-compatible reflection safety
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn javax.annotation.**
-dontwarn kotlin.Unit
-dontwarn retrofit2.KotlinExtensions
-dontwarn retrofit2.KotlinExtensions$*
-if interface * { @retrofit2.http.* <methods>; }
-keep,allowobfuscation interface <1>
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# OkHttp
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Room Database, Entities, and DAOs
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class * extends androidx.room.RoomDatabase$Migration { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.duskwall.app.data.local.db.** { *; }
-dontwarn androidx.room.paging.**

# Jetpack DataStore (Preferences + Tink / Wire protobuf)
-keep class androidx.datastore.** { *; }
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
-dontwarn androidx.datastore.**

# WorkManager
-keep class * extends androidx.work.Worker
-keep class * extends androidx.work.CoroutineWorker
-keep class * extends androidx.work.InputMerger
-keepclassmembers class * extends androidx.work.Worker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keepclassmembers class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Android Services, TileService, Receivers & Glance AppWidgets
-keep class com.duskwall.app.DuskWallApplication { *; }
-keep class com.duskwall.app.MainActivity { *; }
-keep class com.duskwall.app.service.DuskWallLiveService { *; }
-keep class com.duskwall.app.service.DuskWallLiveService$* { *; }
-keep class com.duskwall.app.service.DuskWallTileService { *; }
-keep class com.duskwall.app.service.BootReceiver { *; }
-keep class com.duskwall.app.widget.** { *; }
-keep class androidx.glance.** { *; }
-dontwarn androidx.glance.**

# Coil 3
-keep class coil3.** { *; }
-dontwarn coil3.**

# Media3 / ExoPlayer & GL Renderer
-keep class androidx.media3.** { *; }
-keep class com.duskwall.app.service.VideoSurfaceGlRenderer { *; }
-dontwarn androidx.media3.**

# Preserve Domain Enum constants used with .name / valueOf() in DataStore & SavedStateHandle
-keepclassmembers enum com.duskwall.app.domain.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep enum com.duskwall.app.domain.model.** { *; }
