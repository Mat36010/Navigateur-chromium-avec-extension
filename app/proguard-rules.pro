# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in proguard-android-optimize.txt.

# --- WebView JS bridges (classes exposees a JavaScript) ---
-keepattributes JavascriptInterface
-keep class com.vibechrome.app.extensions.ExtensionBridge { *; }
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# --- JNI natif (libtrackerfilter.so) : les noms ne doivent pas etre renames ---
-keepclasseswithmembernames class com.vibechrome.app.browser.NativeTrackerFilter {
    native <methods>;
}

# --- Annotations / generiques requis par Room, DataStore, Compose ---
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*
