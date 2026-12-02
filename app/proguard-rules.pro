# Keep Firebase Firestore model classes and Moshi JSON models for release AAB builds
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
}
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers @com.squareup.moshi.JsonClass class * { *; }
