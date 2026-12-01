import dev.kikugie.stonecutter.build.StonecutterBuildExtension

// neoforge: full NeoForge userdev via ModDevGradle. Shares the common module's
// source directly (single copy -> no drift).
//
// 26.2 note: until NeoForge 26.2 is on the public Maven, self-build the 26.2.x
// branch (`./gradlew :neoforge:publishToMavenLocal`) and set neo_version_26.2 to
// the version it prints — mavenLocal() below resolves it.

plugins {
    id("net.neoforged.moddev")
    id("maven-publish")
}

val stonecutter = extensions.getByType<StonecutterBuildExtension>()
fun rootProp(name: String): String = rootProject.property(name).toString()
fun prop(name: String): String? = findProperty(name)?.toString()?.takeIf { it.isNotEmpty() }
fun rootPropOrNull(name: String): String? = rootProject.findProperty(name)?.toString()?.takeIf { it.isNotEmpty() }

// MC version comes from the Stonecutter node (e.g. :neoforge:26.1.2), not a global property.
val mc: String = stonecutter.current.version
// Upper bound of this cell's Minecraft range: the next minor line (26.1.2 -> 26.2, 26.2 -> 26.3), same
// expression as Neroland Core. Without it a jar built for one line loads on the next and fails on a changed
// signature at runtime instead of a clean loader message.
//
// 1.21.x cells are bounded to their API line instead (mc_floor_<v> / mc_ceiling_<v> in gradle.properties).
val mcCeiling = prop("mc_ceiling_$mc") ?: mc.split('.').let { "${it[0]}.${it[1].toInt() + 1}" }
val mcFloor = prop("mc_floor_$mc") ?: mc
val neoVersion = prop("neo_version_$mc")
val jeiMc = if (mc == "1.20.5") "1.20.6" else mc
val jeiVersion = prop("jei_version_$jeiMc")
val emiFile = prop("emi_file_neoforge_$mc")
val nerolandcoreVersion = rootProp("nerolandcore_version")
val neroeconomyVersion = rootProp("neroeconomy_version")
// A cell NeroEconomy has no build for compiles against a neighbouring line (neroeconomy_mc_* in gradle.properties).
val neroeconomyMc = rootPropOrNull("neroeconomy_mc_neoforge_$mc") ?: rootPropOrNull("neroeconomy_mc_$mc") ?: mc

// This node's projectDir is <loader>/versions/<v>; the authoritative loader source +
// templates live in the BRANCH root (neoforge/). Resolve branch-root paths via the parent.
val branchDir = project.parent!!.projectDir

// --- Optional siblings (compat facades) ---------------------------------------------------------------------
// Nerospace, NeroCreatures, NeroColonies, NeroAgriculture, NeroFactions and Open Parties and Claims are compileOnly
// behind compat/<x>/<X>Compat: one bridge class per sibling imports it, found through a META-INF/services seam after
// isModLoaded. A `<x>_compat=false` property (gradle.properties or -P) drops the dependency, excludes that bridge
// class and its services line from the build, and leaves the optional manifest entry out, so the mod builds with no
// sibling artifact at all. Manifest floors are the compiled versions (ecosystem floor rule).
fun compatOn(flag: String): Boolean = (rootPropOrNull(flag) ?: "true").trim() == "true"
val siblingIds = listOf("nerospace", "nerocreatures", "nerocolonies", "neroagriculture", "nerofactions")
fun siblingVersion(id: String): String = rootProp("${id}_version")
val siblingPkg = mapOf("nerospace" to "nerospace", "nerocreatures" to "creatures", "nerocolonies" to "colonies", "neroagriculture" to "agriculture", "nerofactions" to "factions")
val siblingCls = mapOf("nerospace" to "Nerospace", "nerocreatures" to "Creatures", "nerocolonies" to "Colonies", "neroagriculture" to "Agriculture", "nerofactions" to "Factions")
val siblingRun = mapOf("nerospace" to "withNerospace", "nerocreatures" to "withNeroCreatures", "nerocolonies" to "withNeroColonies", "neroagriculture" to "withNeroAgriculture", "nerofactions" to "withNeroFactions")
// `<x>_compat_<mc>=false` switches a sibling off for this Minecraft version only (no build of it for this line).
// `<x>_compat_neoforge_<mc>=false` does the same for this loader only.
val siblingOn = siblingIds.associateWith { id -> compatOn("${id}_compat") && compatOn("${id}_compat_$mc")
        && compatOn("${id}_compat_neoforge_$mc") }
val opacVersion = rootProject.findProperty("opac_version_$mc")?.toString()
val opacOn = compatOn("opac_compat") && opacVersion != null
siblingIds.forEach { id ->
    if (!siblingOn.getValue(id)) {
        sourceSets.main.get().java.exclude("za/co/neroland/neroevents/compat/${siblingPkg[id]}/Nero${siblingCls[id]}Bridge.java")
        sourceSets.main.get().resources.exclude("META-INF/services/za.co.neroland.neroevents.compat.${siblingPkg[id]}.${siblingCls[id]}Bridge")
    }
}
if (!opacOn) {
    sourceSets.main.get().java.exclude("za/co/neroland/neroevents/compat/opac/XaeroOpacBridge.java")
    sourceSets.main.get().resources.exclude("META-INF/services/za.co.neroland.neroevents.compat.opac.OpacBridge")
}

// Distinct, descriptive jar name per cell (the node project is named after the MC version, so the
// default jar would be "<mc>-<version>.jar" and COLLIDE with the fabric cell of the same version).
base { archivesName = "neroevents-neoforge-$mc" }

// Publish this cell's jar as a Maven artifact so other Nero mods can declare NeroEvents a dependency:
// `za.co.neroland.neroevents:neroevents-neoforge-<mc>:<version>`. Mirrors Neroland Core's publishing setup.
// `./gradlew publishToMavenLocal` installs all nine cells locally for dev. Dependency-free POM on purpose.
publishing {
    publications {
        register<MavenPublication>("mod") {
            groupId = rootProp("mod_group_id")
            artifactId = "neroevents-neoforge-$mc"
            version = rootProp("mod_version")
            artifact(tasks.named("jar"))
        }
    }
    // Remote target so a fresh CI runner / clone (empty ~/.m2) can resolve NeroEvents — GitHub Packages
    // Maven for the NeroEvents repo. `publishToMavenLocal` still works for local dev; `publish` (or
    // publishModPublicationToGitHubPackagesRepository) pushes here. Auth: gradle props gpr.user/gpr.key,
    // else env GITHUB_ACTOR/GITHUB_TOKEN (both present in GitHub Actions). Lazy getOrNull() means a
    // build that doesn't touch this repo (e.g. a contributor with no token) won't fail at configuration.
    // Privacy (POPIA/GDPR): publishes only build artifacts + version strings, no personal data.
    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/Neroland/neroevents")
            credentials {
                username = providers.gradleProperty("gpr.user").orElse(providers.environmentVariable("GITHUB_ACTOR")).orNull
                password = providers.gradleProperty("gpr.key").orElse(providers.environmentVariable("GITHUB_TOKEN")).orNull
            }
        }
    }
}

repositories {
    mavenLocal() // resolves a self-built NeoForge 26.2 until the official jar drops
}

// Pull in the shared common source + resources.
sourceSets.main.get().java.srcDir(rootProject.extra["commonJava"]!!)
sourceSets.main.get().resources.srcDir(rootProject.extra["commonResources"]!!)

// Plain-JVM unit tests (JUnit 5, no game bootstrap). The shared tests live in
// common/src/test/java but, since `common` is not a Gradle node, they are WIRED here, in the
// neoforge nodes only: ModDevGradle exposes the modding classpath to extra source sets via
// addModdingDependenciesTo (below), which Loom/ForgeGradle have no equivalent for. Run with
// `gradlew :neoforge:<mc>:test`; `build`/`check` runs them automatically, so every neoforge cell
// build runs the suite. (Same pattern as Neroland Core and NeroSecurity.)
sourceSets.test.get().java.srcDir("${rootProject.projectDir}/common/src/test/java")
sourceSets.test.get().resources.srcDir("${rootProject.projectDir}/common/src/test/resources")

dependencies {
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.named<Test>("test") {
    useJUnitPlatform()
}

dependencies {
    // Neroland Core — REQUIRED shared foundation (config schema). Core ships as its own mod and
    // loads BEFORE NeroEvents (see neoforge.mods.toml, ordering = AFTER); it is never bundled.
    implementation("za.co.neroland.nerolandcore:nerolandcore-neoforge-$mc:$nerolandcoreVersion")

    // NeroEconomy — OPTIONAL. compileOnly: never bundled, never a hard requirement. Only the economy bridge
    // class imports it, and only after isModLoaded("neroeconomy"), so NeroEvents runs without it.
    compileOnly("za.co.neroland.neroeconomy:neroeconomy-neoforge-$neroeconomyMc:$neroeconomyVersion")
    // Dev clients load NeroEconomy only with -PwithNeroEconomy; the default run proves it stays optional.
    if (project.hasProperty("withNeroEconomy") && neroeconomyMc == mc) {
        runtimeOnly("za.co.neroland.neroeconomy:neroeconomy-neoforge-$neroeconomyMc:$neroeconomyVersion")
    }

    // Optional siblings — compileOnly, never bundled, never required (see the compat block above).
    siblingIds.forEach { id ->
        if (siblingOn.getValue(id)) {
            val coord = "za.co.neroland.$id:$id-neoforge-$mc:${siblingVersion(id)}"
            compileOnly(coord)
            // Dev clients load a sibling only with -PwithNerospace / -PwithNeroCreatures / -PwithNeroColonies /
            // -PwithNeroAgriculture / -PwithNeroFactions.
            if (project.hasProperty(siblingRun.getValue(id))) {
                runtimeOnly(coord)
            }
        }
    }
    // Open Parties and Claims — compileOnly against the loader-neutral API jar (claims only ever deny).
    if (opacOn) {
        compileOnly("xaero.pac:open-parties-and-claims-common-$mc:$opacVersion") { isTransitive = false }
        // NeoForge dev runs only (-PwithOpac); Fabric would also need Forge Config API Port, which is not wired.
        if (project.hasProperty("withOpac")) {
            runtimeOnly("xaero.pac:open-parties-and-claims-neoforge-$mc:$opacVersion")
        }
    }

    // Sentry SDK embedded via NeoForge JarJar so players need no extra download (JarJar dedupes if
    // another mod also ships Sentry). Adds it to the compile classpath AND the mod jar.
    "jarJar"(implementation("io.sentry:sentry:8.64.0")!!)

    // JEI (optional recipe-viewer compat; the compat/jei plugin loads only when JEI is present). The API
    // is compile-time; the full NeoForge artifact is runtime-only (dev/test) so it is never published as a
    // hard dependency. Per-MC-version via jei_version_<mc> (BlameJared maven, inherited from the root).
    if (jeiVersion != null) {
        compileOnly("mezz.jei:jei-$jeiMc-common-api:$jeiVersion")
        compileOnly("mezz.jei:jei-$jeiMc-neoforge-api:$jeiVersion")
        if (mc != "1.20.5") runtimeOnly("mezz.jei:jei-$jeiMc-neoforge:$jeiVersion")
    }

    // EMI (optional recipe-viewer compat). EMI ships one jar per loader with its API inside, so compile
    // against the whole jar; it is never published as a dependency. The dev client loads it only with
    // -PwithEmi, so default runs keep the plain JEI setup.
    if (emiFile != null) {
        compileOnly("curse.maven:emi-unofficial-port-unstable-1544558:$emiFile")
        if (project.hasProperty("withEmi")) {
            runtimeOnly("curse.maven:emi-unofficial-port-unstable-1544558:$emiFile")
        }
    }
}

// Expand neoforge.mods.toml from src/main/templates into a generated resources dir
// (same pattern as the repo-root build). The template is NOT under src/main/resources,
// so the IDE never copies a RAW (token-laden) mods.toml into bin/main;
// neoForge.ideSyncTask runs this on IDE sync so bin/main gets the EXPANDED manifest
// and Run & Debug works — values stay dynamic (from gradle.properties).
// The optional sibling entries of the generated manifest: a dependency block per enabled sibling, "" otherwise.
fun tomlDep(modId: String, floor: String, reqKey: String, reqVal: String): String =
    "\n[[dependencies.${rootProp("mod_id")}]]\nmodId = \"$modId\"\n$reqKey = $reqVal\nversionRange = \"[$floor,)\"\nordering = \"AFTER\"\nside = \"BOTH\"\n"
val generateModMetadata = tasks.register<ProcessResources>("generateModMetadata") {
    val legacyMixins = stonecutter.eval(mc, "<1.20.4")
    val props = mapOf(
        "mod_id" to rootProp("mod_id"),
        "mod_version" to rootProp("mod_version"),
        "mod_name" to rootProp("mod_name"),
        "mod_authors" to rootProp("mod_authors"),
        "mod_license" to rootProp("mod_license"),
        "minecraft_version_range" to "[$mcFloor,$mcCeiling)",
        // Floor at the compiled Core version: a too-old Core would be missing APIs NeroEvents
        // links against, which surfaces as a NoSuchMethodError deep in gameplay instead of a clean
        // "update Neroland Core" loader message.
        "nerolandcore_version_range" to "[$nerolandcoreVersion,2.0)",
        "nerospace_dep" to (if (siblingOn.getValue("nerospace")) tomlDep("nerospace", siblingVersion("nerospace"), "type", "\"optional\"") else ""),
        "nerocreatures_dep" to (if (siblingOn.getValue("nerocreatures")) tomlDep("nerocreatures", rootProp("nerocreatures_version"), "type", "\"optional\"") else ""),
        "nerocolonies_dep" to (if (siblingOn.getValue("nerocolonies")) tomlDep("nerocolonies", siblingVersion("nerocolonies"), "type", "\"optional\"") else ""),
        "neroagriculture_dep" to (if (siblingOn.getValue("neroagriculture")) tomlDep("neroagriculture", rootProp("neroagriculture_version"), "type", "\"optional\"") else ""),
        "nerofactions_dep" to (if (siblingOn.getValue("nerofactions")) tomlDep("nerofactions", siblingVersion("nerofactions"), "type", "\"optional\"") else ""),
        "opac_dep" to (if (opacOn) tomlDep("openpartiesandclaims", opacVersion.toString(), "type", "\"optional\"") else ""),
    )
    inputs.properties(props)
    expand(props)
    from("$branchDir/src/main/templates")
    if (stonecutter.eval(mc, "<1.20.5")) {
        filesMatching("META-INF/neoforge.mods.toml") {
            name = "mods.toml"
            filter { line: String ->
                line.replace("type = \"required\"", "mandatory = true")
                        .replace("type = \"optional\"", "mandatory = false")
            }
            // NeoForge before 20.4 has no [[mixins]] table: the config is declared in the jar manifest instead.
            if (legacyMixins) {
                filter { line: String -> if (line == "[[mixins]]" || line == "config = \"neroevents-common.mixins.json\"") "" else line }
            }
        }
    }
    into(layout.buildDirectory.dir("generated/sources/modMetadata"))
}
sourceSets.main.get().resources.srcDir(generateModMetadata)

if (stonecutter.eval(mc, "<1.20.4")) {
    tasks.named<Jar>("jar") {
        manifest.attributes(mapOf("MixinConfigs" to "neroevents-common.mixins.json"))
    }
}

// These NeoForge POMs (20.2, 20.3, 20.5) predate the ModDevGradle variants. The original userdev jar supplies
// the game patches and the original POM supplies dependencies for the compile and test classpaths.
if (mc in listOf("1.20.2", "1.20.3", "1.20.5")) {
    dependencies.components.withModule("net.neoforged:neoforge") {
        val details = this
        if (details.id.version == neoVersion) {
            details.withVariant("sources") {
                withDependencies { clear() }
            }
            details.addVariant("legacyModDevBundle") {
                withCapabilities { addCapability("net.neoforged", "neoforge-moddev-bundle", neoVersion!!) }
                withFiles { addFile("neoforge-$neoVersion-userdev.jar") }
            }
            listOf("compile", "runtime").forEach { pomVariant ->
                details.addVariant("legacyModDev-$pomVariant", pomVariant) {
                    withCapabilities {
                        removeCapability("net.neoforged", "neoforge")
                        addCapability("net.neoforged", "neoforge-dependencies", neoVersion!!)
                    }
                    withFiles { removeAllFiles() }
                }
            }
        }
    }
}

neoForge {
    // setVersion (NOT `version =`, which would set the Gradle project's version in Kotlin).
    setVersion(neoVersion)
    ideSyncTask(generateModMetadata)

    // Give the unit-test source set the same (de-obfuscated) Minecraft + NeoForge classpath as
    // main, so tests can use game types (Identifier, ...) without a running server.
    addModdingDependenciesTo(sourceSets.test.get())

    val at = rootProject.file("common/src/main/resources/META-INF/accesstransformer.cfg")
    if (at.exists()) {
        accessTransformers.from(at.absolutePath)
    }

    runs {
        register("client") {
            client()
            gameDirectory.set(file("runs/client"))
        }
        register("server") {
            server()
            gameDirectory.set(file("runs/server"))
        }

        // Stop ModDevGradle from (re)generating absolute, machine-specific
        // "neoforge - Client/Server" entries into multiloader/.vscode/launch.json
        // on every Gradle/IDE sync. The committed relative configs
        // (${workspaceFolder} + preLaunchTask) are the source of truth.
        // Mirrors the root build's runs.configureEach { disableIdeRun() }.
        configureEach {
            disableIdeRun()
            // ModDevGradle run tasks IGNORE Gradle's `--debug-jvm` (unlike Fabric Loom), so VS Code
            // can't attach. Opt-in JDWP agent instead: the 'ML: Debug NeoForge ...' tasks pass
            // `-PneroeventsDebug`, which makes the game JVM suspend listening on :5005 so the matching
            // 'Debug: NeoForge ...' attach config can connect. No effect on normal runs/builds.
            if (project.hasProperty("neroeventsDebug")) {
                jvmArguments.add("-agentlib:jdwp=transport=dt_socket,server=y,suspend=y,address=*:5005")
            }
        }
    }

    mods {
        register(rootProp("mod_id")) {
            sourceSet(sourceSets.main.get())
        }
    }
}

// ecjCheck: run the Eclipse compiler (the SAME analyzer VS Code's Java extension uses) over the shared
// common + neoforge main sources, with the repo-root tools/ecj.prefs mirroring the IDE's diagnostic
// settings. Surfaces Problems-panel diagnostics (null analysis, unused members, unnecessary
// suppressions, ...) from the command line / gradle MCP. Warnings are reported in the log; the task only
// FAILS on real errors. The NeoForge module is analysed because its compile classpath resolves the full
// vanilla + NeoForge API (common alone is raw vanilla and won't resolve loader-facing references), and
// its main sourceSet already includes the common sources (srcDir above). Mirrors the repo-root ecjCheck.
val ecj by configurations.creating
dependencies {
    ecj("org.eclipse.jdt:ecj:+")
}
tasks.register<JavaExec>("ecjCheck") {
    group = "verification"
    description = "Run the Eclipse (IDE) analyzer over common + neoforge main sources and report its diagnostics."
    notCompatibleWithConfigurationCache("assembles the analysis classpath at execution time")
    dependsOn(tasks.named("compileJava"))
    classpath = ecj
    mainClass = "org.eclipse.jdt.internal.compiler.batch.Main"
    val exec = this
    doFirst {
        val main = sourceSets.main.get()
        val analysisCp = (main.compileClasspath.files + main.output.files)
                .filter { it.exists() }
                .joinToString(File.pathSeparator)
        // The source FILES, not the source dirs, so the `<x>_compat=false` excludes apply here exactly as in
        // compileJava. Passed through an @argfile (forward slashes) to keep the Windows command line short.
        val ecjSources = project.layout.buildDirectory.file("tmp/ecjCheck/sources.txt").get().asFile
        ecjSources.parentFile.mkdirs()
        ecjSources.writeText(main.java.files.joinToString("\n") { it.absolutePath.replace('\\', '/') } + "\n")
        val srcDirs = listOf("@" + ecjSources.absolutePath.replace('\\', '/'))
        exec.args = listOf(
                "--release", "${project.extra["javaRelease"]}",
                "-proc:none",
                "-d", "none",
                "-properties", rootProject.file("tools/ecj.prefs").absolutePath,
                // No '-warn:' override — tools/ecj.prefs is the single source of truth for severities.
                // A CLI -warn:+token forces a category ON regardless of the prefs `ignore`, so the
                // framework-interop nullness categories would re-appear. nullanalysis=enabled in the
                // prefs already turns annotation-based analysis on for the genuine categories.
                "-annotationpath", "CLASSPATH",
                "-classpath", analysisCp,
        ) + srcDirs
    }
}
