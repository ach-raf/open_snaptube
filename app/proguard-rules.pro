# kotlinx.serialization: keep generated serializers for DTOs and nav routes.
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-keepclassmembers @kotlinx.serialization.Serializable class com.open.snaptube.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.open.snaptube.**$$serializer { *; }

# commons-compress/commons-io: reflective static registries (zip encodings etc.) blow up under
# R8 with "class X is not a concrete class" during ZipFile.<init> — keep them whole and concrete.
# Release smoke test 2026-11-08: engine init died in commons-compress <clinit> without these.
-keep class org.apache.commons.compress.** { *; }
-keep class org.apache.commons.io.** { *; }
-dontwarn org.apache.commons.compress.**
-dontwarn org.apache.commons.io.**
