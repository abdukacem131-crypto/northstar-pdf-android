# PdfBox-Android uses reflection for some PDF color spaces and font classes.
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**

# Kotlinx serialization keeps generated serializers on annotation classes.
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class com.northstar.pdfstudio.**$$serializer { *; }
-keepclassmembers class com.northstar.pdfstudio.** {
    *** Companion;
}
-keepclasseswithmembers class com.northstar.pdfstudio.** {
    kotlinx.serialization.KSerializer serializer(...);
}
