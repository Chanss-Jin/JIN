# WebView 자바스크립트 인터페이스가 난독화/제거되지 않도록 유지
-keepclassmembers class com.chanssjin.apptechstamp.AndroidBridge {
    @android.webkit.JavascriptInterface <methods>;
}
