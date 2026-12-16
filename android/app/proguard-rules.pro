# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.gua.app.core.protocol.**$$serializer { *; }
-keepclassmembers class com.gua.app.core.protocol.** {
    *** Companion;
}

# Alibaba Cloud ARTC & AliPlayer
-keep class com.alivc.** { *; }
-keep class com.aliyun.** { *; }
-keep class org.webrtc.** { *; }
