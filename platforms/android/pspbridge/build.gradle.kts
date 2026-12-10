// The PDA's bridge for the PSP versions: a small native library loaded in PPSSPP's process (":psp") that reads the
// emulated PSP's memory through the symbols PPSSPP exports, and writes the PDA's files. PPSSPP's source is untouched.
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.armsx2.pspbridge"
    compileSdk = 36
    ndkVersion = "29.0.14206865"
    defaultConfig {
        minSdk = 26
        externalNativeBuild { cmake { arguments += listOf("-DANDROID_STL=c++_static") } }
        ndk { abiFilters += "arm64-v8a" }
    }
    externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt") } }
}
