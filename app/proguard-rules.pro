# R8 Full Mode optimization rules for Tv secondscreen
# AAPT2 automatically generates keep rules for AndroidManifest components
# (MainActivity, SecondScreenApplication, SecondScreenService), and AndroidX /
# Jetpack Compose / Kotlin Coroutines / OkHttp ship their own consumer keep rules.
#
# Do NOT add broad `-keep class com.samsungsecondscreen.** { *; }` wildcards —
# leaving this minimal lets R8 Full Mode shrink, inline, strip @Preview code,
# and obfuscate the entire app cleanly.

# Strip verbose debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
