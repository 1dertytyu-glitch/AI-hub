# Keep JavascriptInterface methods so R8 does not strip catalog & blob bridge
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep public class com.aihub.app.bridge.** { *; }
