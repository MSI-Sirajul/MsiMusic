# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in /Users/hemanths/Library/Android/sdk/tools/proguard/proguard-android.txt
# You can edit the include path and order by changing the proguardFiles
# directive in build.gradle.kts.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Add any project specific keep options here:

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Preserve the line number information for
# debugging stack traces.
-keepattributes SourceFile,LineNumberTable

# Hide original source file names while keeping line numbers for deobfuscation.
-renamesourcefileattribute SourceFile

# Aggressive optimization and obfuscation.
-allowaccessmodification
-repackageclasses 'o'

-dontwarn java.lang.invoke.*
-dontwarn **$$Lambda$*
-dontwarn javax.annotation.**
-dontwarn org.commonmark.ext.gfm.strikethrough.**
-dontwarn android.os.SystemProperties
-dontwarn miui.os.**
-dontwarn java.time.zone.ZoneRulesProvider

# With R8 full mode generic signatures are stripped for classes that are not
# kept. Suspend functions are wrapped in continuations where the type argument
# is used.
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

-keep class * extends coil3.util.DecoderServiceLoaderTarget { *; }
-keep class * extends coil3.util.FetcherServiceLoaderTarget { *; }

# OkHttp
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,AnnotationDefault
-keep interface com.squareup.okhttp3.** { *; }
-dontwarn com.squareup.okhttp3.**

# Ktor
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.slf4j.impl.StaticLoggerBinder

# Jaudiotagger (keep only audio readers/writers and tag handlers; allow stripping tests/unused utils)
-dontwarn org.jaudiotagger.**
-keep class org.jaudiotagger.audio.** { *; }
-keep class org.jaudiotagger.tag.** { *; }

# Kotlinx Serialization (surgical keeps so R8 can shrink unused helper methods inside models)
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep,includedescriptorclasses class **$$serializer { *; }
-keepclassmembers class * {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers,allowobfuscation,allowshrinking class * {
    @kotlinx.serialization.SerialName <fields>;
}

# Android & Jetpack components
-keepclassmembers enum * { *; }
-keepnames class androidx.navigation.fragment.NavHostFragment
-keep class * extends androidx.fragment.app.Fragment {
    public <init>();
}
-keep class * extends androidx.navigation.NavArgs { *; }
-keep class * extends android.os.Parcelable {
    static final android.os.Parcelable$Creator CREATOR;
}
-keepnames class * extends java.io.Serializable
-keep class * extends androidx.room.RoomDatabase

# Prevent R8 from merging widget classes and mixing their IDs.
-keepnames class com.msi.music.core.appwidgets.widget.**

# Native security bridge (class and native methods are looked up from JNI_OnLoad).
-keep class com.msi.music.core.security.NativeGuard { *; }
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# Strip debug/verbose logging from release builds.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}
