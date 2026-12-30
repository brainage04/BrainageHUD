import java.time.Duration
import java.util.Properties

plugins { java }

val metadata = Properties().apply { file("../../gradle.properties").inputStream().use { load(it) } }
group = metadata.getProperty("maven_group")
version = metadata.getProperty("mod_version")
base.archivesName.set("brainagehud-forge-1.7.10")

java.toolchain.languageVersion.set(JavaLanguageVersion.of(8))
sourceSets.main {
    java.srcDirs("../common/src/main/java", "../../common/src/main/java/io/github/brainage04/brainagehud/shared")
    resources.srcDir("../common/src/main/resources")
}
sourceSets.test { java.srcDir("../common/src/test/java") }

// Forge 1614 predates POMs and the userdev format understood by Essential Loom.
// Compile against a named copy of the client and Forge; never ship either one.
repositories {
    mavenCentral()
    maven("https://maven.minecraftforge.net/") {
        metadataSources { artifact() }
        content { includeGroup("net.minecraftforge"); includeGroup("de.oceanlabs.mcp") }
    }
    ivy("https://piston-data.mojang.com/v1/objects/") {
        patternLayout { artifact("[revision]/[artifact].[ext]") }
        metadataSources { artifact() }
        content { includeModule("com.mojang", "client") }
    }
}

val specialSource by configurations.creating
val minecraft by configurations.creating
val forge by configurations.creating
val mappings by configurations.creating

dependencies {
    specialSource("net.md-5:SpecialSource:1.11.5:shaded@jar")
    minecraft("com.mojang:client:e80d9b3bf5085002218d4be59e668bac718abbc6")
    forge("net.minecraftforge:forge:1.7.10-10.13.4.1614-1.7.10:universal@jar")
    mappings("de.oceanlabs.mcp:mcp:1.7.10:srg@zip")
    mappings("de.oceanlabs.mcp:mcp_stable:12-1.7.10@zip")
    compileOnly("com.google.guava:guava:17.0")
    compileOnly("com.google.code.gson:gson:2.2.4")
    compileOnly("io.netty:netty-all:4.0.10.Final")
    compileOnly("org.lwjgl.lwjgl:lwjgl:2.9.3") { isTransitive = false }
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.google.code.gson:gson:2.2.4")
}

val mcp = layout.buildDirectory.dir("mcp")
val unpackMappings by tasks.registering(Sync::class) {
    from({ mappings.map { zipTree(it) } }) { include("joined.srg", "*.csv") }
    into(mcp)
}

val named = layout.buildDirectory.file("minecraft/forge-client-named.jar")
val namedClient by tasks.registering(JavaExec::class) {
    dependsOn(unpackMappings)
    classpath = specialSource
    mainClass.set("net.md_5.specialsource.SpecialSource")
    inputs.files(minecraft, forge, mcp)
    outputs.file(named)
    doFirst {
        args("-i", minecraft.singleFile, "-i", forge.singleFile, "-m", mcp.get().asFile,
            "-o", named.get().asFile, "--stable")
    }
}
dependencies { compileOnly(files(namedClient)) }

tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }
tasks.processResources {
    inputs.property("version", project.version)
    filesMatching(listOf("mcmod.info", "version.properties")) { expand("version" to project.version) }
}
tasks.jar {
    destinationDirectory.set(layout.buildDirectory.dir("dev"))
}

// FML loads SRG member names but *not* obfuscated classes. Inverting joined.srg
// directly would also rename classes, so map members in the named namespace.
val reobf = layout.buildDirectory.file("minecraft/mcp-to-srg.srg")
val reobfMappings by tasks.registering {
    dependsOn(unpackMappings)
    inputs.dir(mcp)
    outputs.file(reobf)
    doLast {
        val data = mcp.get().asFile
        val names = mutableMapOf<String, String>()
        for (file in listOf("fields.csv", "methods.csv")) {
            data.resolve(file).forEachLine { row ->
                names[row.substringBefore(',')] = row.substringAfter(',').substringBefore(',')
            }
        }
        reobf.get().asFile.bufferedWriter().use { output ->
            data.resolve("joined.srg").forEachLine { line ->
                val parts = line.split(' ')
                val isMethod = parts[0] == "MD:"
                if (!isMethod && parts[0] != "FD:") return@forEachLine
                val target = parts[if (isMethod) 3 else 2]
                val name = names[target.substringAfterLast('/')] ?: return@forEachLine
                val source = target.substringBeforeLast('/') + "/" + name
                val descriptor = if (isMethod) " " + parts[4] else ""
                output.appendLine("${parts[0]} $source$descriptor $target$descriptor")
            }
        }
    }
}

fun remap(name: String, jar: TaskProvider<Jar>, output: Provider<RegularFile>) =
    tasks.register<JavaExec>(name) {
        dependsOn(jar, reobfMappings)
        // Resolve inherited members such as GuiScreen overrides and EntityPlayer fields.
        classpath(specialSource, namedClient)
        mainClass.set("net.md_5.specialsource.SpecialSource")
        val devJar = jar.flatMap { it.archiveFile }
        inputs.files(devJar, reobf)
        outputs.file(output)
        doFirst {
            args("-i", devJar.get().asFile, "-o", output.get().asFile, "-m", reobf.get().asFile,
                "--live", "--stable")
        }
    }

val production = layout.buildDirectory.file("libs/${base.archivesName.get()}-$version.jar")
val remapJar = remap("remapJar", tasks.jar, production)
tasks.assemble { dependsOn(remapJar) }

// 1.7.10 has no GameTest. Launch the *production*, SRG-remapped mod and a
// separate check mod through LaunchWrapper in a fresh singleplayer instance.
repositories {
    maven("https://libraries.minecraft.net/") { metadataSources { artifact() } }
    maven("https://files.prismlauncher.org/maven/") {
        metadataSources { artifact() }
        content { includeGroup("org.apache.logging.log4j") }
    }
}
val clientLibraries by configurations.creating { isTransitive = false }
val natives by configurations.creating { isTransitive = false }
val lwjgl = "2.9.4-nightly-20150209"
dependencies {
    listOf(
        "net.minecraft:launchwrapper:1.12", "org.ow2.asm:asm-all:5.0.3", "lzma:lzma:0.0.1",
        "org.scala-lang:scala-library:2.11.1", "org.scala-lang:scala-reflect:2.11.1",
        "com.mojang:authlib:1.5.21", "com.mojang:realms:1.3.5", "com.mojang:netty:1.8.8",
        "net.sf.jopt-simple:jopt-simple:4.5", "io.netty:netty-all:4.0.10.Final",
        "com.google.guava:guava:17.0", "com.google.code.gson:gson:2.2.4",
        "org.apache.commons:commons-lang3:3.3.2", "org.apache.commons:commons-compress:1.8.1",
        "org.apache.httpcomponents:httpclient:4.3.3", "org.apache.httpcomponents:httpcore:4.3.2",
        "commons-codec:commons-codec:1.9", "commons-logging:commons-logging:1.1.3", "commons-io:commons-io:2.4",
        "org.apache.logging.log4j:log4j-api:2.0-beta9-fixed", "org.apache.logging.log4j:log4j-core:2.0-beta9-fixed",
        "java3d:vecmath:1.3.1", "net.sf.trove4j:trove4j:3.0.3", "com.ibm.icu:icu4j-core-mojang:51.2",
        "com.paulscode:codecjorbis:20101023", "com.paulscode:codecwav:20101023",
        "com.paulscode:libraryjavasound:20101123", "com.paulscode:librarylwjglopenal:20100824",
        "com.paulscode:soundsystem:20120107", "tv.twitch:twitch:5.16",
        "net.java.jinput:jinput:2.0.5", "net.java.jutils:jutils:1.0.0",
        "org.lwjgl.lwjgl:lwjgl:$lwjgl", "org.lwjgl.lwjgl:lwjgl_util:$lwjgl"
    ).forEach { clientLibraries("$it@jar") }
    natives("org.lwjgl.lwjgl:lwjgl-platform:$lwjgl:natives-linux@jar")
    natives("net.java.jinput:jinput-platform:2.0.5:natives-linux@jar")
}

val checks by sourceSets.creating {
    java.srcDir("../common/src/checks/java")
    compileClasspath += sourceSets.main.get().output + configurations.compileClasspath.get()
}
val checkJar by tasks.registering(Jar::class) {
    from(checks.output)
    archiveClassifier.set("checks")
    destinationDirectory.set(layout.buildDirectory.dir("dev"))
}
val checkMod = layout.buildDirectory.file("checks/mods/brainagehud-checks.jar")
val remapChecks = remap("remapChecks", checkJar, checkMod)

val extractNatives by tasks.registering(Sync::class) {
    from({ natives.map { zipTree(it) } }) { include("*.so") }
    into(layout.buildDirectory.dir("checks/natives"))
}

tasks.register<Exec>("runClientChecks") {
    dependsOn(remapJar, remapChecks, extractNatives)
    inputs.files(clientLibraries)
    timeout.set(Duration.ofMinutes(4))
    val game = layout.buildDirectory.dir("checks").get().asFile
    val java8 = javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(8)) }
    val target = providers.environmentVariable("BRAINAGEHUD_MOVEMENT_DIR")
    workingDir(game)
    environment.remove("WAYLAND_DISPLAY")
    environment("SDL_VIDEO_DRIVER", "x11")
    environment("SDL_VIDEODRIVER", "x11")
    environment("ALSOFT_DRIVERS", "null")
    doFirst {
        delete(game.resolve("saves"), game.resolve("config"), game.resolve("screenshots"), game.resolve("result.txt"))
        production.get().asFile.copyTo(game.resolve("mods/brainagehud.jar"), overwrite = true)
        val config = game.resolve("config/brainagehud").apply { mkdirs() }
        game.resolve("config/forge.cfg").writeText("general {\n    B:disableVersionCheck=true\n}\n")
        config.resolve("legacy.json").writeText("""{"sprintOnStartup":false}""")
        if (target.isPresent) {
            require(File(target.get()).isAbsolute) { "BRAINAGEHUD_MOVEMENT_DIR must be absolute" }
        }
        game.resolve("options.txt").writeText(
            "soundCategory_master:0.0\npauseOnLostFocus:false\nguiScale:3\nlang:en_US\nshowInventoryAchievementHint:false\n" +
                "renderDistance:5\nenableVsync:false\nmaxFps:60\nfov:0.0\n"
        )
        val assets = providers.environmentVariable("MINECRAFT_ASSETS").getOrElse(game.resolve("assets").path)
        val cp = files(forge, clientLibraries, minecraft).asPath
        // The recording wrapper supplies its own private Xvfb and starts ffmpeg before the game.
        val recording = providers.environmentVariable("BRAINAGEHUD_RECORD").orNull == "1"
        if (recording) {
            require(!System.getenv("DISPLAY").isNullOrBlank()) { "The recording wrapper must provide an Xvfb display" }
            executable(java8.get().executablePath.asFile)
        } else {
            commandLine("xvfb-run", "-n", "335", "-a", "-s", "-screen 0 1920x1080x24 +extension GLX",
                java8.get().executablePath.asFile)
        }
        args("-Xmx1536m", "-Djava.library.path=${game.resolve("natives")}",
            "-Dbrainagehud.checks=true", "-cp", cp, "net.minecraft.launchwrapper.Launch",
            "--tweakClass", "cpw.mods.fml.common.launcher.FMLTweaker", "--username", "HudCheck",
            "--version", "1.7.10", "--gameDir", game, "--assetsDir", assets,
            "--accessToken", "0", "--userProperties", "{}", "--width", "1920", "--height", "1080")
        // The client jar contains the default textures and English font. CI needs no sound download.
        if (File(assets, "indexes/1.7.10.json").isFile) args("--assetIndex", "1.7.10")
    }
    doLast {
        val result = game.resolve("result.txt")
        check(result.isFile && result.readText().startsWith("PASS")) { "Client checks failed; see ${game.resolve("logs")}" }
        if (target.isPresent) {
            copy {
                from(game.resolve("screenshots"))
                into(target.get())
            }
        }
    }
}
