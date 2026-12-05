# T22 Release R8 / ProGuard Hardening & Shrinking Rules — MyQuizApp

# Hide internal source filenames in stack traces while keeping mapping.txt usable.
-keepattributes LineNumberTable
-renamesourcefileattribute SourceFile

# Strip verbose/debug/info logging calls and their constant strings from Release DEX.
-assumenosideeffects class timber.log.Timber {
    public static void v(...);
    public static void d(...);
    public static void i(...);
}
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Kotlinx Serialization (API DTOs & type-safe Navigation Compose Routes).
-keepattributes *Annotation*, InnerClasses, EnclosingMethod, Signature
-keep,includedescriptorclasses class android.kma.myquizzapp.**$$serializer { *; }
-keepclassmembers class android.kma.myquizzapp.** {
    *** Companion;
}
-keepclasseswithmembers class android.kma.myquizzapp.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class android.kma.myquizzapp.** { *; }

# Retrofit API interfaces & generic return types (including custom Result<T> CallAdapter).
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep,allowobfuscation,allowshrinking interface android.kma.myquizzapp.core.common.result.Result

# Socket.IO / Engine.IO reflection & event emitters.
-dontwarn io.socket.**
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class io.socket.** { *; }
-keep class org.json.** { *; }
