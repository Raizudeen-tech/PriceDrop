# Add project specific ProGuard rules here.
# Keep Kotlin serialization & WebView JavascriptInterface methods if minification is enabled later.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
