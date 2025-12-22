# Firebase / Google Play services
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**

-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**

# Tasks API is used heavily by Firebase
-keep class com.google.android.gms.tasks.** { *; }
-dontwarn com.google.android.gms.tasks.**

# Keep annotations and Kotlin metadata (safe for reflection)
-keepattributes *Annotation*
-keepattributes Signature,InnerClasses,EnclosingMethod
-keep class kotlin.Metadata { *; }

-keep class **Dto { *; }
-keepclassmembers class **Dto { *; }