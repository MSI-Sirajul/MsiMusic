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
-optimizationpasses 5
-repackageclasses 'o'

-dontwarn java.lang.invoke.*
-dontwarn **$$Lambda$*
-dontwarn javax.annotation.**
-dontwarn org.commonmark.ext.gfm.strikethrough.**

-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# With R8 full mode generic signatures are stripped for classes that are not
# kept. Suspend functions are wrapped in continuations where the type argument
# is used.
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

-keep class * extends coil3.util.DecoderServiceLoaderTarget { *; }
-keep class * extends coil3.util.FetcherServiceLoaderTarget { *; }

# OkHttp
-keepattributes Signature
-keepattributes *Annotation*
-keep interface com.squareup.okhttp3.** { *; }
-dontwarn com.squareup.okhttp3.**

# Ktor (workaround for AGP 8.8.0)
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.slf4j.impl.StaticLoggerBinder

#-dontwarn
#-ignorewarnings

#Jaudiotagger
-dontwarn org.jaudiotagger.**
-dontwarn org.jcodec.**
-keep class org.jaudiotagger.** { *; }
-keep class org.jcodec.** { *; }

-keepclassmembers enum * { *; }
-keepattributes *Annotation*, Signature, Exception, InnerClasses
-keepnames class androidx.navigation.fragment.NavHostFragment
-keep class * extends androidx.fragment.app.Fragment{}
-keepnames class * extends android.os.Parcelable
-keepnames class * extends java.io.Serializable
-keep class com.google.android.material.bottomsheet.** { *; }
-keep class com.google.android.material.transition.** { *; }

-keep class com.msi.music.ui.component.base.** { *; }
-keep class com.msi.music.ui.screen.player.styles.** { *; }

-keep class com.msi.music.core.model.** { *; }
-keep class com.msi.music.data.local.room.LyricsEntity { *; }
-keep class com.msi.music.data.local.backup.** { *; }
-keep class com.msi.music.data.remote.deezer.model.** { *; }
-keep class com.msi.music.data.remote.lastfm.model.** { *; }
-keep class com.msi.music.data.remote.listenbrainz.model.** { *; }
-keep class com.msi.music.data.remote.lyrics.model.** { *; }
-keep class com.msi.music.data.local.search.** { *; }
-keep class com.msi.music.data.model.search.** { *; }
-keep class com.msi.music.data.model.replaygain.** { *; }

# Hide an annoying compilation warning
# http://stackoverflow.com/questions/3308010/what-is-the-ignoring-innerclasses-attribute-warning-output-during-compilation
-keepattributes EnclosingMethod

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
