# SwaRaksha ProGuard Rules

# Keep TensorFlow Lite classes
-keep class org.tensorflow.lite.** { *; }
-keep class org.tensorflow.lite.support.** { *; }

# Keep app model classes
-keep class com.swaraksha.ml.** { *; }
-keep class com.swaraksha.audio.** { *; }
-keep class com.swaraksha.alert.** { *; }
-keep class com.swaraksha.location.** { *; }
-keep class com.swaraksha.service.** { *; }

# Keep Google Play Services Location
-keep class com.google.android.gms.location.** { *; }

# Keep SmsManager
-keep class android.telephony.SmsManager { *; }

# General Android rules
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes EnclosingMethod
-keepattributes InnerClasses
