# Kalil release rules (T092). Libraries ship their own consumer rules (Room, Hilt, Compose,
# WorkManager, Glance, OkHttp, ML Kit, Health Connect); only what reflection needs is listed here.

# kotlinx.serialization: keep generated serializers of our @Serializable classes (backup format,
# data-repo files, Gemini DTOs). The library's rules cover companions; these cover our models.
-keepattributes *Annotation*, InnerClasses, Signature
-keep,includedescriptorclasses class app.kalil.**$$serializer { *; }
-keepclassmembers class app.kalil.** {
    *** Companion;
}
-keepclasseswithmembers class app.kalil.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Enums stored by name in Room and the backup (valueOf by name).
-keepclassmembers enum app.kalil.** { *; }

# Tink (secrets) references annotations that aren't on the runtime classpath.
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
