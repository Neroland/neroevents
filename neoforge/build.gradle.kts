import za.co.neroland.gradle.nerolandNode

// A NeoForge node (:neoforge:<mc>). The shared setup is za.co.neroland.neoforge; this adds what NeroEvents needs.
// The sibling and Open Parties and Claims dependencies are wired in stonecutter.gradle.kts for all three loaders.
plugins {
    id("za.co.neroland.neoforge")
}

val node = nerolandNode

// The unit tests read fixtures from common/src/test/resources.
sourceSets.test.get().resources.srcDir("${rootProject.projectDir}/common/src/test/resources")

// 1.20.5 has no JEI build of its own; it compiles against the 1.20.6 API (no runtime mod).
if (node.mc == "1.20.5") {
    node.prop("jei_version_1.20.6")?.let { jei ->
        dependencies {
            compileOnly("mezz.jei:jei-1.20.6-common-api:$jei")
            compileOnly("mezz.jei:jei-1.20.6-neoforge-api:$jei")
        }
    }
}
