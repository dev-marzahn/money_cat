# kotlinx-serialization: keep the generated serializers of the app's @Serializable classes (Navigation 3 keys, DTOs).
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-if @kotlinx.serialization.Serializable class dev.marzahn.money_cat.**
-keepclassmembers class dev.marzahn.money_cat.<1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class dev.marzahn.money_cat.** {
    static **$* *;
}
-keepclassmembers class dev.marzahn.money_cat.<2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class dev.marzahn.money_cat.** {
    public static ** INSTANCE;
}
-keepclassmembers class dev.marzahn.money_cat.<1> {
    public static <1> INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
# Room, Tink, WorkManager and Koin ship their own rules. Ktor needs none: the engine is passed explicitly.
-dontwarn org.slf4j.**
