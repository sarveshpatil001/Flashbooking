# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Keep Firestore / serialization domain models and annotations
-keep @androidx.annotation.Keep class com.example.domain.model.** { *; }
-keepclassmembers class com.example.domain.model.** { *; }
-keepattributes Signature,RuntimeVisibleAnnotations,*Annotation*

# Retrofit / Moshi / OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-keepattributes *Annotation*,InnerClasses,EnclosingMethod

# Credential Manager & Google Identity
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Strip debug/verbose Logcat calls in release builds when minification is enabled
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
