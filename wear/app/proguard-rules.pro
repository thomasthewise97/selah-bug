# Selah Bug Wear OS release keep rules.
# JSON state is read/written with org.json keys, not reflective serializers.

-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations

# App entry points referenced from the manifest / tile host.
-keep class com.selahbug.wear.MainActivity { *; }
-keep class com.selahbug.wear.tile.SelahTileService { *; }
-keep class com.selahbug.wear.BuildConfig { *; }

# Shared sync + prediction models used across the watch UI and tile.
-keep class com.selahbug.shared.** { *; }

# org.json is provided by the Android platform and also bundled for tests.
-keep class org.json.** { *; }
-dontwarn org.json.**

# Wear OS Tiles / ProtoLayout are loaded by the system tile host.
-keep class androidx.wear.tiles.** { *; }
-keep class androidx.wear.protolayout.** { *; }
-keep class androidx.wear.protolayout.expression.** { *; }
-dontwarn androidx.wear.tiles.**
-dontwarn androidx.wear.protolayout.**

# Guava ListenableFuture is part of the TileService API surface.
-keep class com.google.common.util.concurrent.ListenableFuture { *; }
-dontwarn com.google.common.**
-dontwarn com.google.common.util.concurrent.**
-dontwarn javax.annotation.**
-dontwarn sun.misc.**

# Kotlin / coroutines metadata used by Compose and lifecycle.
-keep class kotlin.Metadata { *; }
-dontwarn kotlinx.coroutines.**
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }

# Compose runtime
-dontwarn androidx.compose.**
-keep class androidx.compose.runtime.** { *; }
