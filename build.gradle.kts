// Used for tests and lint only. The APK for the phone comes from build.sh.
plugins { id("com.android.application") version "9.5.3" }
android {
    namespace = "com.miui.voiceassist"
    compileSdk = 36
    defaultConfig { minSdk = 34; targetSdk = 36 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    sourceSets {
        getByName("main") { manifest.srcFile("AndroidManifest.xml"); java.directories.clear(); java.directories.add("src"); res.directories.clear(); res.directories.add("res") }
        getByName("test") { java.directories.clear(); java.directories.add("test") }
    }
    testOptions { unitTests { isIncludeAndroidResources = true; all { it.maxHeapSize = "1g"; it.testLogging { events("failed", "passed", "skipped"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL } } } }
    lint { abortOnError = false; textReport = true }
}
dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16.1")
}
