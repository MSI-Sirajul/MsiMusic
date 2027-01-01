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
-keepattributes SourceFile,LineNumberTable,Signature,RuntimeVisibleAnnotations,AnnotationDefault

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

# Coil 3 ServiceLoader targets (keep zero-arg constructors without disabling shrinking/obfuscation elsewhere)
-keep class * implements coil3.util.DecoderServiceLoaderTarget {
    <init>();
}
-keep class * implements coil3.util.FetcherServiceLoaderTarget {
    <init>();
}

# Ktor / OkHttp (consumer rules from OkHttp, Ktor, and Kotlinx Serialization handle runtime keeps)
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.slf4j.impl.StaticLoggerBinder

# Jaudiotagger & JCodec: allow shrinking & obfuscation of ~600+ unused audio/tag classes,
# keeping only reflectively instantiated ID3v2 frame bodies, datatype copy constructors,
# and MP4 box constructors.
-dontwarn org.jaudiotagger.**
-dontwarn org.jcodec.**
-if class org.jaudiotagger.tag.id3.AbstractID3v2Frame
-keep class org.jaudiotagger.tag.id3.framebody.FrameBody** {
    public <init>(...);
}
-keepclassmembers,allowobfuscation,allowshrinking class * extends org.jaudiotagger.tag.datatype.AbstractDataType {
    public <init>(...);
}
-keepclassmembers,allowobfuscation,allowshrinking class * extends org.jcodec.containers.mp4.boxes.Box {
    public <init>(org.jcodec.containers.mp4.boxes.Header);
}

# Android & Jetpack components (allow shrinking & obfuscation where consumer rules or runtime allow)
-keepclassmembers,allowshrinking enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepnames class androidx.navigation.fragment.NavHostFragment
-keep,allowshrinking class * extends androidx.fragment.app.Fragment {
    public <init>();
}
-keepclassmembers,allowobfuscation,allowshrinking class * implements android.os.Parcelable {
    static final ** CREATOR;
}
-keep class * extends androidx.room.RoomDatabase {
    void <init>();
}

# Prevent R8 from merging Glance widget classes and mixing their state keys.
-keepnames class com.msi.music.core.appwidgets.widget.**

# Keep JNI native methods and descriptors (TagLib, Media3 FFmpeg, AndroidX).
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
