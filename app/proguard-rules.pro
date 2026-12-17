# NEXORA Play Store & GitHub Release ProGuard / R8 Rules

# Preserve Kotlin metadata, annotations & Firestore/Moshi POJOs
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
-keep class kotlin.Metadata { *; }
-keep class com.example.NexoraApplication { *; }
-keep class com.example.data.model.** { *; }
-keepclassmembers class com.example.data.model.** { *; }
-keep class com.example.ai.** { *; }
-keep class com.example.util.** { *; }
-keep class com.example.widget.** { *; }
-keep class com.example.ui.viewmodel.** { *; }
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}

# Keep Room Database, DAOs & Entities
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class com.example.data.local.** { *; }
-dontwarn androidx.room.**

# Keep AndroidManifest components (Services, Receivers, Providers, Activities, Tiles, Widgets)
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Application
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.appwidget.AppWidgetProvider
-keep public class * extends android.service.quicksettings.TileService

# Keep Kotlin Coroutines, Serialization & Ktor (used by Firebase AI Logic)
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class io.ktor.** { *; }
-dontwarn io.ktor.**

# Google Play Services / Credential Manager / Firebase / App Check / reCAPTCHA
-keep class com.google.firebase.** { *; }
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
-keep class com.google.android.recaptcha.** { *; }
-keep class com.google.android.gms.** { *; }
-keep class com.google.android.gms.internal.recaptchabase.** { *; }
-keep class androidx.credentials.** { *; }
-keep class * implements androidx.credentials.CredentialProvider { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn com.google.android.gms.internal.recaptchabase.**
-dontwarn com.google.android.gms.internal.location.**

# Moshi / OkHttp / Retrofit
-keep @com.squareup.moshi.JsonClass class * { *; }
-keepclassmembers class *JsonAdapter {
    public <init>(com.squareup.moshi.Moshi);
}
-keep class com.squareup.moshi.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**

# ML Kit, Health Connect & Play Core
-dontwarn com.google.mlkit.**
-dontwarn androidx.health.connect.**
-keep class androidx.health.connect.** { *; }
-keep class com.google.android.play.core.** { *; }
-dontwarn com.google.android.play.core.**
