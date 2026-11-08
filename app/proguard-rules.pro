# kotlinx.serialization: keep generated serializers for DTOs and nav routes.
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-keepclassmembers @kotlinx.serialization.Serializable class com.open.snaptube.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.open.snaptube.**$$serializer { *; }
