-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# ViewModel / AndroidViewModel reflection constructors
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    <init>(...);
}

# Room Database
-keep class com.devson.scandev.data.local.** { *; }
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# DataStore Preferences
-keep class androidx.datastore.** { *; }

# ML Kit & Barhopper native JNI
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.libraries.barhopper.** { *; }
-keep class com.google.photos.vision.barhopper.** { *; }
-keep class com.google.barhopper.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.libraries.barhopper.**

# CameraX
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**
