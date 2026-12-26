# Telefy Photos ProGuard / R8 Rules
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile

# Room Database & Entities
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.data.local.** { *; }
-keep class com.example.data.backup.** { *; }

# WorkManager Workers
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.example.data.worker.** { *; }

# OkHttp & Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Coil
-dontwarn coil.**

# Biometric
-keep class androidx.biometric.** { *; }

# Coroutines
-dontwarn kotlinx.coroutines.debug.**

# Media3 & ML Kit Face Detection
-dontwarn com.google.mlkit.**
-dontwarn androidx.media3.**
-keep class com.example.media.** { *; }
-keep class com.example.data.crypto.** { *; }
-keep class com.example.data.telegram.** { *; }
-keep class com.example.data.preferences.** { *; }
-keep class androidx.fragment.** { *; }

# TDLib (Telegram Account / Saved Messages MTProto)
-keep class org.drinkless.tdlib.** { *; }
-keepclassmembers class org.drinkless.tdlib.** { *; }
-dontwarn org.drinkless.tdlib.**
