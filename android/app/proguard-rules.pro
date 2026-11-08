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

# Sealed @Serializable hierarchies (Weekly Story cards, stored as JSON): keep their names (release_smoke).
-keepnames interface app.kalil.core.story.StoryCard

# Enums: names are literals (safe under renaming); kept whole for simplicity of debugging stored values.
-keepclassmembers enum app.kalil.** { *; }

# Glance stores the widget provider by class name: keep it across updates (review L1).
-keepnames class * extends androidx.glance.appwidget.GlanceAppWidget

# Tink (secrets) references annotations that aren't on the runtime classpath.
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
