# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.biofield.investplanner.**$$serializer { *; }
-keepclassmembers class com.biofield.investplanner.** { *** Companion; }
-keepclasseswithmembers class com.biofield.investplanner.** { kotlinx.serialization.KSerializer serializer(...); }

# Keep navigation route classes (type-safe navigation uses serialization + reflection on class names)
-keep class com.biofield.investplanner.ui.nav.** { *; }

# Strip logging in release
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
}
