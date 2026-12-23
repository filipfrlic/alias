# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.filipfrlic.alias.**$$serializer { *; }
-keepclassmembers class com.filipfrlic.alias.** { *** Companion; }
-keepclasseswithmembers class com.filipfrlic.alias.** { kotlinx.serialization.KSerializer serializer(...); }

# play:review-ktx references an annotation from play-services-basement that it does not ship;
# it is annotation-only, so nothing is missing at runtime.
-dontwarn com.google.android.gms.common.annotation.NoNullnessRewrite
