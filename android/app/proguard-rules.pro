# Nexly keep rules — prevent R8 from stripping important code

# Keep all Nexly classes
-keep class app.nexly.client.** { *; }
-keepclassmembers class app.nexly.client.** { *; }

# GraphQL / data models
-keep class app.nexly.client.data.** { *; }

# UI composables and Labs
-keep class app.nexly.client.ui.** { *; }

# ViewModel
-keep class app.nexly.client.NexlyViewModel { *; }

# OkHttp / JSON
-dontwarn okhttp3.**
-dontwarn org.json.**

# Coil
-dontwarn coil.**

# Preserve Compose and animation
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**

# Media / VideoView
-keep class android.widget.VideoView { *; }
-keep class android.media.** { *; }

# Prevent stripping of feature flags and query IDs
-keepclassmembers class app.nexly.client.data.GraphQL { *; }
