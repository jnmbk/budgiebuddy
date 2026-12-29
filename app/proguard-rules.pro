# Keep classes referenced by Android manifest, WorkManager & services
-keep class com.muhabbetkusum.app.overlay.** { *; }
-keep class com.muhabbetkusum.app.wallpaper.** { *; }
-keep class com.muhabbetkusum.app.widget.** { *; }
-keep class com.muhabbetkusum.app.worker.** { *; }

# Keep persisted model enums serialized via name/valueOf in SharedPreferences
-keep enum com.muhabbetkusum.app.model.** { *; }
