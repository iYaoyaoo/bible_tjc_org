# Keep source file/line information for crash diagnosis.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep the small JS theme bridge used for status-bar contrast.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class io.github.iyaoyaoo.erhema.MainActivity$ThemeBridge { *; }
-keep class io.github.iyaoyaoo.erhema.MainActivity$ScrollBridge { *; }
