import java.time.Duration
import java.util.Properties

plugins {
    java
    id("gg.essential.loom") version "1.15.50"
    id("dev.architectury.architectury-pack200") version "0.1.3"
}

val metadata = Properties().apply { file("../../gradle.properties").inputStream().use { load(it) } }
group = metadata.getProperty("maven_group")
version = metadata.getProperty("mod_version")
val modid = metadata.getProperty("mod_id")
val mcVersion = "1.8.9"
base.archivesName.set("$modid-forge-$mcVersion")
java.toolchain.languageVersion.set(JavaLanguageVersion.of(8))
sourceSets.main {
    java.srcDirs("../common/src/main/java", "../../common/src/main/java/io/github/brainage04/brainagehud/shared")
    resources.srcDir("../common/src/main/resources")
}
sourceSets.test { java.srcDir("../common/src/test/java") }

repositories {
    // Essential Loom's Forge Maven lookup can miss the access-transformer libraries on a fresh CI home;
    // NeoForged mirrors the legacy Forge Maven artifacts. It must come first to supply their metadata too.
    val forgeMirror = maven("https://maven.neoforged.net/releases/") {
        metadataSources {
            mavenPom()
            artifact()
            ignoreGradleMetadataRedirection()
        }
        content {
            includeModule("net.minecraftforge", "accesstransformers")
            includeModule("cpw.mods", "modlauncher")
            includeModule("cpw.mods", "grossjava9hacks")
        }
    }
    remove(forgeMirror)
    addFirst(forgeMirror)
    mavenCentral()
}
dependencies {
    minecraft("com.mojang:minecraft:$mcVersion")
    mappings("de.oceanlabs.mcp:mcp_stable:22-1.8.9")
    forge("net.minecraftforge:forge:1.8.9-11.15.1.2318-1.8.9")
    testImplementation("junit:junit:4.13.2")
}
tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }
tasks.processResources {
    inputs.property("version", project.version)
    inputs.property("mcversion", mcVersion)
    inputs.property("modid", modid)
    from("../../common/src/main/resources") { include("assets/brainagehud/icon.png") }
    filesMatching(listOf("mcmod.info", "version.properties")) { expand(inputs.properties) }
    into("META-INF") { from("../../LICENSE") }
}
tasks.assemble { dependsOn(tasks.remapJar) }

// Forge predates GameTest. A separate development mod exercises the real client.
val clientChecks by sourceSets.creating {
    java.srcDir("../common/src/checks/java")
    compileClasspath += sourceSets.main.get().output + configurations.compileClasspath.get()
    runtimeClasspath += sourceSets.main.get().output + configurations.runtimeClasspath.get()
}
val clientChecksJar by tasks.registering(Jar::class) {
    archiveClassifier.set("client-checks")
    destinationDirectory.set(layout.buildDirectory.dir("client-check-mod"))
    from(clientChecks.output)
}
val checks = layout.buildDirectory.dir("client-checks").get().asFile
loom {
    runs {
        create("clientChecks") {
            client()
            runDir("build/client-checks")
            programArgs("--mods", clientChecksJar.get().archiveFile.get().asFile.relativeTo(checks).path)
            programArgs("--width", "1920", "--height", "1080")
            vmArgs("-Xmx2G", "-Duser.language=en", "-Duser.country=US")
        }
    }
    forge { pack200Provider.set(dev.architectury.pack200.java.Pack200Adapter()) }
}
// Essential Loom's internal Xvfb wrapper drops the Java classpath.
tasks.withType<net.fabricmc.loom.task.AbstractRunTask>().configureEach { useXvfb.set(false) }
tasks.named("runClientChecks") {
    dependsOn(clientChecksJar)
    timeout.set(Duration.ofMinutes(5))
    val target = providers.environmentVariable("BRAINAGEHUD_MOVEMENT_DIR")
    val result = checks.resolve("result.txt")
    doFirst {
        delete(result, checks.resolve("config"), checks.resolve("saves"), checks.resolve("screenshots"))
        checks.mkdirs()
        checks.resolve("options.txt").writeText(
            "soundCategory_master:0.0\npauseOnLostFocus:false\nguiScale:3\nrenderDistance:6\nlang:en_US\n" +
                "key_Create Waypoint:48\nkey_Open Element Editor:65\n"
        )
        if (target.isPresent) {
            require(File(target.get()).isAbsolute) { "BRAINAGEHUD_MOVEMENT_DIR must be absolute" }
            val config = checks.resolve("config/brainagehud").apply { mkdirs() }
            config.resolve("legacy.json").writeText("""{"sprintOnStartup":false}""")
        } else {
            val old = checks.resolve("config/togglesprint").apply { mkdirs() }
            file("src/test/resources/config-1.2.3.json").copyTo(old.resolve("config.json"))
            old.resolve("waypoints.json").writeText(
                """{"singleplayer/client-checks":[{"name":"Old base","x":12,"y":4,"z":-32}]}"""
            )
        }
    }
    doLast {
        check(result.isFile && result.readText().startsWith("PASS")) { "Client checks failed; see $checks" }
        if (target.isPresent) copy { from(checks.resolve("screenshots")); into(target.get()) }
    }
}
