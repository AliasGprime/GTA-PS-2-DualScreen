// PPSSPP (GPL v2 or later), built into GTA - PS 2 DualScreen for the PSP versions of Liberty City Stories and Vice City
// Stories. Its source stays upstream's, unmodified (see ppssppDir below).
// It runs in its own process (":psp") with its own data folder, apart from ARMSX2 and from any PPSSPP app installed.
plugins {
    alias(libs.plugins.android.library)
}

// PPSSPP's source: the 3rdparty/ppsspp submodule (upstream's, unmodified, at v1.20.4), or another checkout given by
// the ppsspp.dir property
val ppssppDir = providers.gradleProperty("ppsspp.dir").map { file(it) }.orElse(rootProject.layout.projectDirectory.dir("../../3rdparty/ppsspp").asFile).get()

// PPSSPP's crash report reads Android's tombstone protobuf. The protobuf Gradle plugin does not work with AGP 9, so
// protoc (the version PPSSPP uses) runs here directly and its Java goes into the sources.
val protoc: Configuration by configurations.creating
val protoOut = layout.buildDirectory.dir("generated/source/proto/main/java")
val protoClassifier = run {
    val os = System.getProperty("os.name").lowercase()
    val arch = if (System.getProperty("os.arch").contains("aarch64")) "aarch_64" else "x86_64"
    when {
        os.contains("win") -> "windows-x86_64"
        os.contains("mac") -> "osx-$arch"
        else -> "linux-$arch"
    }
}
dependencies { protoc("com.google.protobuf:protoc:3.25.3:$protoClassifier@exe") }
val generateProto by tasks.registering(Exec::class) {
    val protoDir = file("$ppssppDir/android/src/main/proto")
    inputs.dir(protoDir)
    outputs.dir(protoOut)
    doFirst {
        val exe = protoc.singleFile
        exe.setExecutable(true)
        protoOut.get().asFile.mkdirs()
        commandLine(exe.absolutePath, "--proto_path=${protoDir.absolutePath}", "--java_out=lite:${protoOut.get().asFile.absolutePath}",
            *protoDir.listFiles { f -> f.extension == "proto" }!!.map { it.absolutePath }.toTypedArray())
    }
}
tasks.named("preBuild") { dependsOn(generateProto) }

android {
    namespace = "org.ppsspp.ppsspp"
    compileSdk = 36
    ndkVersion = "29.0.14206865"

    defaultConfig {
        minSdk = 26
        externalNativeBuild {
            cmake {
                arguments += listOf(
                    "-DANDROID=true",
                    "-DANDROID_PLATFORM=android-26",
                    "-DANDROID_TOOLCHAIN=clang",
                    "-DANDROID_CPP_FEATURES=",
                    "-DANDROID_STL=c++_shared",
                )
                targets += "ppsspp_jni"
            }
        }
        ndk { abiFilters += "arm64-v8a" }
        // PPSSPP's Java reads its build flavor (the "normal" one: not VR, not legacy, not Gold)
        buildConfigField("String", "FLAVOR", "\"normal\"")
    }
    buildTypes {
        getByName("debug") { isJniDebuggable = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    externalNativeBuild {
        cmake {
            path = file("$ppssppDir/CMakeLists.txt")
            buildStagingDirectory = file("build/cxx-staging")
        }
    }
    sourceSets {
        getByName("main") {
            manifest.srcFile("AndroidManifest.xml")
            java.directories.add("$ppssppDir/android/src")
            aidl.directories.add("$ppssppDir/android/src")
            res.directories.add("$ppssppDir/android/res")
            res.directories.add("$ppssppDir/android/normal/res")
            res.directories.add("$ppssppDir/android/src/main/res")
            assets.directories.add("$ppssppDir/assets")
            java.directories.add(protoOut.get().asFile.absolutePath)
        }
    }
    buildFeatures {
        aidl = true
        buildConfig = true
    }
    lint { abortOnError = false }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.documentfile:documentfile:1.1.0")
    implementation("com.google.protobuf:protobuf-javalite:4.33.5")
}

