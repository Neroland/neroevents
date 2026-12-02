import za.co.neroland.gradle.nerolandNode

// A Fabric node (:fabric:<mc>). The shared setup is za.co.neroland.fabric; this adds what NeroEvents needs.
// The sibling and Open Parties and Claims dependencies are wired in stonecutter.gradle.kts for all three loaders.
plugins {
    id("za.co.neroland.fabric")
}

val node = nerolandNode

dependencies {
    // 1.20.x Fabric Loader does not bundle MixinExtras' annotations.
    if (node.mc == "1.20" || node.mc.startsWith("1.20.")) {
        compileOnly("io.github.llamalad7:mixinextras-common:0.4.1")
    }
    // 1.20.5 has no JEI build of its own; it compiles against the 1.20.6 common API.
    if (node.mc == "1.20.5") {
        node.prop("jei_version_1.20.6")?.let { compileOnly("mezz.jei:jei-1.20.6-common-api:$it") }
    }
}
