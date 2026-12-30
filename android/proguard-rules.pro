# Readable stack traces in crash reports.
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,*Annotation*
-renamesourcefileattribute SourceFile

# NewPipe Extractor parses YouTube with reflection-heavy libraries (Rhino for the
# signature/n-parameter deobfuscation, protobuf for some requests). Keep them whole.
-keep class org.schabi.newpipe.extractor.** { *; }
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-keep class com.google.protobuf.** { *; }
-keep class org.ocpsoft.prettytime.i18n.** { *; }
-dontwarn org.mozilla.javascript.**
-dontwarn org.mozilla.classfile.**
-dontwarn javax.script.**
-dontwarn java.beans.**
-dontwarn jdk.dynalink.**
-dontwarn com.google.re2j.**
-dontwarn org.jspecify.**
-dontwarn javax.annotation.**
-dontwarn edu.umd.cs.findbugs.annotations.**

# jsoup / nanojson are used through normal calls; nothing extra to keep.
-dontwarn org.jsoup.**

# kotlinx.serialization: keep generated serializers of the app's @Serializable classes.
-keepclassmembers class app.bbmplay.** {
    *** Companion;
}
-keepclasseswithmembers class app.bbmplay.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.bbmplay.**$$serializer { *; }

# yt-dlp for Android: Jackson fills its classes by name, and commons-compress finds its formats that way.
-keep class com.yausername.** { *; }
-keep class org.apache.commons.compress.archivers.zip.** { *; }
-dontwarn org.apache.commons.compress.**
-dontwarn com.fasterxml.jackson.**
-dontwarn org.tukaani.xz.**
-dontwarn org.brotli.dec.**
-dontwarn com.github.luben.zstd.**
-dontwarn org.objectweb.asm.**

-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
