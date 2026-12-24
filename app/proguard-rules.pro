-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep class androidx.room.** { *; }
-keep class com.github.mikephil.charting.** { *; }
-dontwarn io.realm.**
-dontwarn org.bouncycastle.**
-dontwarn javax.annotation.**
-dontwarn org.lsposed.hiddenapibypass.**
