plugins {
    // Versions choisies pour leur compatibilité mutuelle connue :
    // Compose Multiplatform 1.7.x cible Kotlin 2.0.20/2.0.21 — même version de Kotlin
    // que zettelium-android (build.gradle.kts racine), pour limiter les surprises si du
    // code est copié-collé entre les deux projets.
    kotlin("jvm") version "2.0.20" apply false
    id("org.jetbrains.compose") version "1.7.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.20" apply false
}
