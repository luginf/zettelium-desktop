import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    // JDK 17 n'est pas installé dans cet environnement (seuls 11/21 le sont) — 21 est
    // disponible sans provisioning réseau supplémentaire, compatible Kotlin 2.0.20/Compose
    // 1.7.1. À revalider sur le poste réel de l'utilisateur (peut être ramené à 17 si
    // souhaité, aucune API spécifique à 21 utilisée ici).
    jvmToolchain(21)
}

// Bibliothèques de la version Windows (voir build-windows.sh) : mêmes dépendances, Skiko Windows.
val windowsRuntime: Configuration by configurations.creating {
    extendsFrom(configurations.implementation.get())
    isCanBeConsumed = false
    val source = configurations.runtimeClasspath.get().attributes
    attributes {
        source.keySet().forEach { key ->
            @Suppress("UNCHECKED_CAST")
            attribute(key as Attribute<Any>, source.getAttribute(key) as Any)
        }
    }
}

tasks.register<Sync>("windowsLibs") {
    from(windowsRuntime) { exclude("*linux-x64*") }
    from(tasks.named("jar"))
    into(layout.buildDirectory.dir("windows/Zettelium/app"))
}

// Jars de l'AppImage (voir build-appimage.sh).
tasks.register<Sync>("linuxLibs") {
    from(configurations.runtimeClasspath)
    from(tasks.named("jar"))
    into(layout.buildDirectory.dir("appimage/libs"))
}

// Version affichée dans l'aide : mettre à jour les deux à chaque publication.
val appVersion = "1.7.0"
val appReleaseDate = "2026-12-30"

tasks.processResources {
    inputs.property("appVersion", appVersion)
    inputs.property("appReleaseDate", appReleaseDate)
    filesMatching("version.properties") { expand("version" to appVersion, "date" to appReleaseDate) }
}

dependencies {
    windowsRuntime(compose.desktop.windows_x64)
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.graalvm.polyglot:polyglot:24.1.1")
    implementation("org.graalvm.polyglot:js:24.1.1")

    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
    // Dump de l'arbre de sémantique Compose (`SemanticsNode`) pour un inventaire d'UI
    // comparable entre Android/desktop/web — voir `EditorScreenSemanticsTest`. Tourne dans
    // `:app:test` (JVM), PAS un test instrumenté : ce rule Compose Desktop compose/mesure/
    // calcule la sémantique sans jamais avoir besoin d'un vrai contexte GL — vérifié
    // fonctionner dans cet environnement malgré la limite Skiko/Xvfb qui bloque l'appli
    // elle-même (voir CLAUDE.md).
    testImplementation(compose.desktop.uiTestJUnit4)
}

tasks.test {
    useJUnit()
}

compose.desktop {
    application {
        mainClass = "com.zettelium.app.MainKt"

        // Démarrage à froid signalé lent par l'utilisateur (~12s, mesuré avec le binaire natif
        // `createDistributable`, PAS `:app:run`). `TieredStopAtLevel=1` : n'utilise que le
        // compilateur JIT C1 (jamais C2) — réduit le travail de compilation pendant les toutes
        // premières secondes, ce qui domine le démarrage d'une appli GUI sans boucle assez
        // chaude/longue pour justifier C2. Contrepartie assumée : un peu moins de débit sur un
        // calcul CPU intensif prolongé (`MathExprEval`, réparation de liens sur un très gros
        // dépôt) — à retirer si ça se ressent négativement à l'usage, pas seulement au lancement.
        jvmArgs("-XX:TieredStopAtLevel=1")
        // Un crash natif (ex. SIGBUS à l'arrêt de session) n'écrit pas de core dump (parfois sur
        // le Bureau). Le rapport hs_err suit le dossier courant ici (le .cfg n'expanse pas $HOME) ;
        // l'AppImage, elle, l'écrit sur le Bureau (voir build-appimage.sh).
        jvmArgs("-XX:-CreateCoredumpOnCrash")

        nativeDistributions {
            targetFormats(TargetFormat.Deb, TargetFormat.AppImage)
            packageName = "zettelium-desktop"
            packageVersion = appVersion
            // Le runtime jlink allégé n'inclut pas `jdk.unsupported` (`sun.misc.Unsafe`) : GraalJS/
            // Truffle (greffons) plantait avec NoClassDefFoundError. Les autres sont requis par Truffle.
            modules("jdk.unsupported", "java.logging", "java.management", "jdk.management", "jdk.crypto.ec")
            linux { iconFile.set(project.file("../linux/zettelium-desktop.png")) }
        }
    }
}
