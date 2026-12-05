# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.filipfrlic.alias.**$$serializer { *; }
-keepclassmembers class com.filipfrlic.alias.** { *** Companion; }
-keepclasseswithmembers class com.filipfrlic.alias.** { kotlinx.serialization.KSerializer serializer(...); }
