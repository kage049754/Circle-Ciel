plugins {
    id("com.android.application") version "9.3.1" apply false
    // AGP 9 provides Kotlin through its built-in integration. Keep the matching KGP
    // plugin declared (but do not apply it to the Android module) to select 2.4.21.
    id("org.jetbrains.kotlin.android") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("com.google.devtools.ksp") version "2.3.16" apply false
    id("com.google.protobuf") version "0.10.1" apply false
}
