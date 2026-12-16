# Keep Joy Shield JavaScriptInterface bridge methods
-keepclassmembers class com.example.browser.JoyWebViewFactory$JoyShieldJsBridge {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep Room entities & DAOs
-keep class com.example.data.model.** { *; }
-keep class com.example.data.local.** { *; }

# Keep kotlinx.serialization @Serializable types
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keepclassmembers class com.example.data.model.** { *; }
-keep,includedescriptorclasses class com.example.**$$serializer { *; }
-keepclassmembers class com.example.** {
    *** Companion;
}

# Keep Firebase AI Logic, App Check, WebKit & OkHttp runtime classes
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
-keep class androidx.webkit.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

