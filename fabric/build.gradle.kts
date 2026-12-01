import dev.kikugie.stonecutter.build.StonecutterBuildExtension
import net.fabricmc.loom.api.LoomGradleExtensionAPI

// fabric: Fabric Loom. De-obfuscated 26.x: NO `mappings` line. Shares the common
// module's source directly (single copy -> no drift).

plugins {
    // Two Loom flavours from the same plugin jar: `fabric-loom` for de-obfuscated 26.x (no mappings, no
    // remap) and `fabric-loom-remap` for obfuscated 1.21.x (Mojang mappings + remapJar to intermediary).
    // Neither is applied here; the node picks one below from its Minecraft version.
    id("net.fabricmc.fabric-loom") apply false
    id("net.fabricmc.fabric-loom-remap") apply false
    id("eclipse")   // for eclipse.synchronizationTasks (VS Code / Buildship import hook)
    id("maven-publish")
}

val stonecutter = extensions.getByType<StonecutterBuildExtension>()
fun rootProp(name: String): String = rootProject.property(name).toString()
fun prop(name: String): String? = findProperty(name)?.toString()?.takeIf { it.isNotEmpty() }
fun rootPropOrNull(name: String): String? = rootProject.findProperty(name)?.toString()?.takeIf { it.isNotEmpty() }

// MC version comes from the Stonecutter node (e.g. :fabric:26.1.2), not a global property.
val mc: String = stonecutter.current.version
val mc120 = mc == "1.20" || mc.startsWith("1.20.")
// Minecraft before 26.1 ships obfuscated, so those cells need mappings and a remapped jar.
val obfuscated = mc.startsWith("1.")
apply(plugin = if (obfuscated) "net.fabricmc.fabric-loom-remap" else "net.fabricmc.fabric-loom")
// Loom is applied above (not in the plugins block), so it has no generated accessors: reach it by type.
val loom = extensions.getByType<LoomGradleExtensionAPI>()
// Minecraft range of this cell's jar, same expression as Neroland Core: 1.21.x cells are bounded to their API
// line (mc_floor_<v> / mc_ceiling_<v> in gradle.properties); 26.x cells run up to the next minor line
// (26.1.2 -> 26.2, 26.2 -> 26.3), so each jar declares only its own MC line.
val mcCeiling = prop("mc_ceiling_$mc") ?: mc.split('.').let { "${it[0]}.${it[1].toInt() + 1}" }
val mcFloor = prop("mc_floor_$mc") ?: mc
val fabricApi = findProperty("fabric_api_version_$mc")?.toString()
val jeiMc = if (mc == "1.20.5") "1.20.6" else mc
val jeiVersion = prop("jei_version_$jeiMc")
val emiFile = prop("emi_file_fabric_$mc")
val nerolandcoreVersion = rootProp("nerolandcore_version")
val neroeconomyVersion = rootProp("neroeconomy_version")
// A cell NeroEconomy has no build for compiles against a neighbouring line (neroeconomy_mc_* in gradle.properties).
val neroeconomyMc = rootPropOrNull("neroeconomy_mc_fabric_$mc") ?: rootPropOrNull("neroeconomy_mc_$mc") ?: mc

// This node's projectDir is <loader>/versions/<v>; the authoritative loader source +
// resources live in the BRANCH root (fabric/). Resolve branch-root paths via the parent.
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
// `<x>_compat_fabric_<mc>=false` does the same for this loader only.
val siblingOn = siblingIds.associateWith { id -> compatOn("${id}_compat") && compatOn("${id}_compat_$mc")
        && compatOn("${id}_compat_fabric_$mc") }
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
}// Distinct, descriptive jar name per cell (the node project is named after the MC version, so the
// default jar would be "<mc>-<version>.jar" and COLLIDE with the neoforge cell of the same version).
base { archivesName = "neroevents-fabric-$mc" }

// Publish this cell's jar as a Maven artifact so other Nero mods can declare NeroEvents a dependency:
// `za.co.neroland.neroevents:neroevents-fabric-<mc>:<version>`. Mirrors Neroland Core's publishing setup.
// `./gradlew publishToMavenLocal` installs all nine cells locally for dev. Dependency-free POM on purpose.
publishing {
    publications {
        register<MavenPublication>("mod") {
            groupId = rootProp("mod_group_id")
            artifactId = "neroevents-fabric-$mc"
            version = rootProp("mod_version")
            // 1.21.x consumers remap this mod with modImplementation, so they need the intermediary jar.
            artifact(tasks.named(if (obfuscated) "remapJar" else "jar"))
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

// Pull in the shared common source + resources.
sourceSets.main.get().java.srcDir(rootProject.extra["commonJava"]!!)
sourceSets.main.get().resources.srcDir(rootProject.extra["commonResources"]!!)

dependencies {
    if (mc120) {
        compileOnly("io.github.llamalad7:mixinextras-common:0.4.1")
    }
    "minecraft"("com.mojang:minecraft:$mc")
    if (obfuscated) {
        // Obfuscated 1.21.x: Mojang's official names, remapped to intermediary on jar. Mod dependencies
        // (loader, Fabric API, Core, the optional siblings) go through mod* configurations so Loom remaps them.
        "mappings"(loom.officialMojangMappings())
        "modImplementation"("net.fabricmc:fabric-loader:${rootProp("fabric_loader_version")}")
        if (fabricApi != null) {
            "modImplementation"("net.fabricmc.fabric-api:fabric-api:$fabricApi")
        }
        "modImplementation"("za.co.neroland.nerolandcore:nerolandcore-fabric-$mc:$nerolandcoreVersion")
    } else {
        // NOTE: no `mappings` — de-obfuscated 26.x needs none (Fabric Loom 1.17+).
        implementation("net.fabricmc:fabric-loader:${rootProp("fabric_loader_version")}")
        if (fabricApi != null) {
            implementation("net.fabricmc.fabric-api:fabric-api:$fabricApi")
        }

        // Neroland Core — REQUIRED shared foundation (config schema). Plain `implementation` (NOT
        // `include`) — this de-obf 26.x Loom setup omits `mappings`, so there is no intermediary→named
        // remap and `modImplementation` isn't available. Core ships as its own mod and loads BEFORE
        // NeroEvents (see fabric.mod.json depends).
        implementation("za.co.neroland.nerolandcore:nerolandcore-fabric-$mc:$nerolandcoreVersion")
    }

    // On 1.21.x the Nero siblings are intermediary-named mod jars, so Loom must remap them (mod* configurations).
    val siblingCompileOnly = if (obfuscated) "modCompileOnly" else "compileOnly"
    val siblingRuntimeOnly = if (obfuscated) "modRuntimeOnly" else "runtimeOnly"

    // NeroEconomy — OPTIONAL. compileOnly: never bundled, never a hard requirement. Only the economy bridge
    // class imports it, and only after isModLoaded("neroeconomy"), so NeroEvents runs without it.
    add(siblingCompileOnly, "za.co.neroland.neroeconomy:neroeconomy-fabric-$neroeconomyMc:$neroeconomyVersion")
    // Dev clients load NeroEconomy only with -PwithNeroEconomy; the default run proves it stays optional.
    if (project.hasProperty("withNeroEconomy") && neroeconomyMc == mc) {
        add(siblingRuntimeOnly, "za.co.neroland.neroeconomy:neroeconomy-fabric-$neroeconomyMc:$neroeconomyVersion")
    }

    // Optional siblings — compileOnly, never bundled, never required (see the compat block above).
    siblingIds.forEach { id ->
        if (siblingOn.getValue(id)) {
            val coord = "za.co.neroland.$id:$id-fabric-$mc:${siblingVersion(id)}"
            add(siblingCompileOnly, coord)
            // Dev clients load a sibling only with -PwithNerospace / -PwithNeroCreatures / -PwithNeroColonies /
            // -PwithNeroAgriculture / -PwithNeroFactions.
            if (project.hasProperty(siblingRun.getValue(id))) {
                add(siblingRuntimeOnly, coord)
            }
        }
    }
    // Open Parties and Claims — compileOnly against the loader-neutral API jar (claims only ever deny).
    if (opacOn) {
        compileOnly("xaero.pac:open-parties-and-claims-common-$mc:$opacVersion") { isTransitive = false }
    }

    // Sentry SDK (telemetry/NeroEventsTelemetry): compile against it + embed it as a jar-in-jar so the
    // shipped Fabric jar carries it. Counterpart to the NeoForge JarJar bundling.
    implementation("io.sentry:sentry:8.64.0")
    "include"("io.sentry:sentry:8.64.0")

    // JEI (optional recipe-viewer compat). The shared compat/jei plugin lives in `common` and uses ONLY
    // the loader-agnostic JEI common API; on Fabric it compiles against the common + fabric APIs and loads
    // against the Fabric JEI mod at dev runtime. JEI is a soft dependency (compile-time API only; the mod
    // is runtime-only). Same per-MC version as NeoForge (jei_version_<mc>, BlameJared maven from the root).
    if (jeiVersion != null) {
        compileOnly("mezz.jei:jei-$jeiMc-common-api:$jeiVersion")
        // 1.21.x: the Mojang-named common API is enough to compile the shared plugin; the Fabric JEI jars
        // are intermediary-named there, so they are only wired on de-obfuscated 26.x.
        if (!obfuscated) {
            compileOnly("mezz.jei:jei-$jeiMc-fabric-api:$jeiVersion")
            if (mc != "1.20.5") runtimeOnly("mezz.jei:jei-$jeiMc-fabric:$jeiVersion")
        }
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

// Expand fabric.mod.json from src/main/templates into a generated resources dir.
// The template is NOT under src/main/resources, so the IDE never copies a RAW
// (token-laden) fabric.mod.json into bin/main. eclipse.synchronizationTasks runs
// this on VS Code/Buildship import, so bin/main gets the EXPANDED manifest and
// Run & Debug works — while values stay dynamic (sourced from gradle.properties).
val generateModMetadata = tasks.register<ProcessResources>("generateModMetadata") {
    val props = mapOf(
        "java_version" to project.extra["javaRelease"],
        "mod_id" to rootProp("mod_id"),
        "mod_version" to rootProp("mod_version"),
        "mod_name" to rootProp("mod_name"),
        "mod_authors" to rootProp("mod_authors"),
        "mod_license" to rootProp("mod_license"),
        "fabric_loader_version" to rootProp("fabric_loader_version"),
        "minecraft_version" to mcFloor,
        "minecraft_version_ceiling" to mcCeiling,
        "nerolandcore_version" to nerolandcoreVersion,
        // fabric.mod.json "suggests" entries for the optional siblings: `, "<modid>": ">=<floor>"` or "".
        "nerospace_suggest" to (if (siblingOn.getValue("nerospace")) ", \"nerospace\": \">=${siblingVersion("nerospace")}\"" else ""),
        "nerocreatures_suggest" to (if (siblingOn.getValue("nerocreatures")) ", \"nerocreatures\": \">=${rootProp("nerocreatures_version")}\"" else ""),
        "nerocolonies_suggest" to (if (siblingOn.getValue("nerocolonies")) ", \"nerocolonies\": \">=${siblingVersion("nerocolonies")}\"" else ""),
        "neroagriculture_suggest" to (if (siblingOn.getValue("neroagriculture")) ", \"neroagriculture\": \">=${rootProp("neroagriculture_version")}\"" else ""),
        "nerofactions_suggest" to (if (siblingOn.getValue("nerofactions")) ", \"nerofactions\": \">=${siblingVersion("nerofactions")}\"" else ""),
        "opac_suggest" to (if (opacOn) ", \"openpartiesandclaims\": \">=$opacVersion\"" else ""),
    )
    inputs.properties(props)
    expand(props)
    from("$branchDir/src/main/templates")
    into(layout.buildDirectory.dir("generated/sources/modMetadata"))
}
sourceSets.main.get().resources.srcDir(generateModMetadata)
eclipse.synchronizationTasks(generateModMetadata)

// The access widener's namespace differs by era: 26.x is `official` (de-obfuscated), 1.21.x is `named`
// (Mojang mappings, remapped in remapJar). The 1.21.x file is swapped into the jar under the same name.
val awFile = if (obfuscated) file("$branchDir/src/main/accesswidener/legacy.accesswidener")
        else file("$branchDir/src/main/resources/neroevents.accesswidener")
if (obfuscated) {
    tasks.named<ProcessResources>("processResources") {
        exclude("neroevents.accesswidener")
        from(awFile) { rename { "neroevents.accesswidener" } }
    }
}

loom.apply {
    accessWidenerPath.set(awFile)

    runs {
        maybeCreate("client").apply {
            client()
            // Do NOT let Loom write Eclipse *.launch files — they embed absolute machine
            // paths. The committed .vscode/launch.json (relative ${workspaceFolder}) is the
            // single source of truth for run/debug.
            ideConfigGenerated(false)
            runDir("runs/client")
        }
        maybeCreate("server").apply {
            server()
            ideConfigGenerated(false)
            runDir("runs/server")
        }
    }
}

// Loom creates each run's `runDir` lazily on first launch, but VS Code opens the
// debug terminal in that cwd BEFORE the program starts — so a never-yet-run config
// fails with "Starting directory (cwd) ... does not exist". Pre-create the dirs so
// the cwd always exists. Wired into (a) the Fabric preLaunchTask `configureLaunch`
// (runs before each launch) and (b) eclipse.synchronizationTasks (fresh IDE import).
val createFabricRunDirs = tasks.register("createFabricRunDirs") {
    description = "Pre-create Loom run directories so the IDE debug-terminal cwd exists before first launch."
    doLast {
        file("runs/client").mkdirs()
        file("runs/server").mkdirs()
    }
}
eclipse.synchronizationTasks(createFabricRunDirs)
tasks.matching { it.name == "configureLaunch" }.configureEach { dependsOn(createFabricRunDirs) }

// ecjCheck: run the Eclipse compiler over common + fabric main sources, with the same prefs as VS Code.
val ecj by configurations.creating
dependencies {
    ecj("org.eclipse.jdt:ecj:+")
}
tasks.register<JavaExec>("ecjCheck") {
    group = "verification"
    description = "Run the Eclipse (IDE) analyzer over common + fabric main sources and report its diagnostics."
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
