# Most dependencies ship consumer rules (Hilt, Room, Firebase, kotlinx-serialization,
# WorkManager), so this file only carries what is specific to Nova.

# Navigation 3 and kotlinx-serialization resolve @Serializable NavKey routes reflectively by
# their generated companion serializers.
-keepclasseswithmembers class com.nova.app.navigation.** {
    public static ** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.nova.app.navigation.** {
    *** Companion;
}

# Domain enums are persisted by `name` in Room columns and in the JSON archive, so their
# names are load-bearing and must survive obfuscation.
-keepclassmembers enum com.nova.core.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    public static ** entries();
}
