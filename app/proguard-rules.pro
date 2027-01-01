# Keep ViewModel classes and constructors used by lifecycle-viewmodel-compose reflection
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    <init>(android.app.Application);
}

# Keep enum names used with valueOf()/name persistence in SettingsStore
-keep enum com.wristcomic.** { *; }

# Compose UI 1.6.x + lifecycle-runtime-compose 2.8.x reflects on AndroidCompositionLocals_androidKt.getLocalLifecycleOwner()
-keep class androidx.compose.ui.platform.AndroidCompositionLocals_androidKt {
    public static androidx.compose.runtime.ProvidableCompositionLocal getLocalLifecycleOwner();
}
-keep class androidx.lifecycle.compose.LocalLifecycleOwnerKt { *; }

# Keep MainActivity and Wear OS TileService entry points
-keep class com.wristcomic.MainActivity { *; }
-keep class com.wristcomic.tile.WristComicTileService { *; }

# OkHttp optional platform integrations not bundled on Android
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
