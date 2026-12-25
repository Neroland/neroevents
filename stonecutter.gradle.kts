import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import za.co.neroland.gradle.nerolandNode

// Stonecutter controller: the root project's build script (Stonecutter repoints rootProject.buildFileName here).
// The shared node configuration (Java release per line, repositories, common/ processing, resource overlays, legacy
// recipes, 1.20.x resource shapes, Eclipse projects, syncModels/genAssets) is za.co.neroland.controller; this file
// holds what NeroEvents does differently: its own rename list, the sibling compat switches and Open Parties and
// Claims.
plugins {
    id("za.co.neroland.controller")
}

// The version checked out in the IDE / used by a plain `build`. Switch with the generated
// `stonecutterSwitchTo<v>` tasks (or the IDE button). A string LITERAL: Stonecutter rewrites it in place on switch.
stonecutter active "26.4.1"

neroland {
    dependsOnCore = true
    siblings("neroeconomy", "nerospace", "nerocreatures", "nerocolonies", "neroagriculture", "nerofactions")
    // NeoForge mods.toml uses `mandatory` below 1.20.5.
    legacyDependencyBelow = "1.20.5"
    forgeJarJarMetadataSplit = false
    fabricLegacyAccessWidener = { "legacy.accesswidener" }
    // Recipe unlocks (and every other advancement) are rewritten for 1.20.x below.
    legacyRecipes { unlocks = false }
    // No loot table uses match_tool, so the 1.20.x loot rewrite is off (it would only re-format the files).
    legacyLootMatchTool = false
    // The wiki/ pages ship in every jar (assets/neroevents/wiki/ + index.json) for the NeroLink app's wiki section.
    wikiResources = true

    // Mechanical renames for older lines, in this mod's own order (Neroland Core's baseline is interleaved below).
    coreRenames = false
    rename("1.20.5", """(ValueInput|ValueOutput)\.of\(tag, this\.registryAccess\(\)\)""", "\$1.of(tag, null)")
    rename("1.20.3", """\bBlocks\.SHORT_GRASS\b""", "Blocks.GRASS")
    rename("1.20.5", """void saveAdditional\(((?:net\.minecraft\.nbt\.)?CompoundTag \w+), (?:net\.minecraft\.core\.)?HolderLookup\.Provider registries\)""", "void saveAdditional(\$1)")
    rename("1.20.5", """protected void loadAdditional\(((?:net\.minecraft\.nbt\.)?CompoundTag \w+), (?:net\.minecraft\.core\.)?HolderLookup\.Provider registries\)""", "public void load(\$1)")
    rename("1.20.5", """super\.saveAdditional\((\w+), registries\)""", "super.saveAdditional(\$1)")
    rename("1.20.5", """super\.loadAdditional\((\w+), registries\)""", "super.load(\$1)")
    rename("1.20.5", """(ValueInput|ValueOutput)\.of\((\w+), registries\)""", "\$1.of(\$2, null)")
    rename("1.20.5", """CompoundTag getUpdateTag\(HolderLookup\.Provider registries\)""", "CompoundTag getUpdateTag()")
    rename("1.20.5", """super\.getUpdateTag\(registries\)""", "super.getUpdateTag()")
    rename("1.20.5", """saveCustomOnly\(registries\)""", "saveWithoutMetadata()")
    rename("1.20.5", """\bItem\.TooltipContext context\b""", "net.minecraft.world.level.Level context")
    rename("1.20.5", """\bprotected (BlockState rotate|BlockState mirror|RenderShape getRenderShape|BlockState updateShape|void onRemove|void attack|VoxelShape getShape|float getDestroyProgress|boolean hasAnalogOutputSignal|int getAnalogOutputSignal)\(""", "public \$1(")
    rename("1.20.5", """protected InteractionResult useWithoutItem\((BlockState state, Level level, BlockPos pos, Player player,)\s*BlockHitResult""", "public InteractionResult use(\$1 net.minecraft.world.InteractionHand hand, BlockHitResult")
    rename("1.20.5", """void defineSynchedData\(SynchedEntityData\.Builder builder\)""", "void defineSynchedData()")
    rename("1.20.5", """\bbuilder\.define\((DATA_\w+),""", "this.entityData.define(\$1,")
    rename("1.20.5", """\bMath\.clamp\(""", "net.minecraft.util.Mth.clamp(")
    rename("1.20.3", """\breturn super\.playerWillDestroy\(""", "super.playerWillDestroy(")
    rename("1.20.3", """\bBlockState playerWillDestroy\(""", "void playerWillDestroy(")
    rename("1.20.5", """\.normal\(pose,""", ".normal(pose.normal(),")
    rename("1.20.5", """stack\.limitSize\(getMaxStackSize\(stack\)\);""", "stack.setCount(Math.min(stack.getCount(), Math.min(getMaxStackSize(), stack.getMaxStackSize())));")
    rename("1.20.5", """\bContainerHelper\.(saveAllItems|loadAllItems)\((output|input)\.tag\(\), items, \2\.registries\(\)\)""", "ContainerHelper.\$1(\$2.tag(), items)")
    rename("1.20.5", """(Type<(\w+)> TYPE\s*=\s*typeOf\("[^"]+")\);""", "\$1, \$2.class);")
    rename("1.20.2", """lerpTo\(double x, double y, double z, float yRot, float xRot, int steps\)""", "lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport)")
    rename("1.20.2", """mouseScrolled\(double x, double y, double scrollX, double scrollY\)""", "mouseScrolled(double x, double y, double scrollY)")
    rename("1.20.2", """super\.mouseScrolled\(x, y, scrollX, scrollY\)""", "super.mouseScrolled(x, y, scrollY)")
    rename("1.20.5", """\.getOrThrow\(\)""", ".result().orElseThrow()")
    rename("1.20.5", """import net\.minecraft\.network\.RegistryFriendlyByteBuf;""", "import net.minecraft.network.FriendlyByteBuf;")
    rename("1.20.5", """\bRegistryFriendlyByteBuf\b""", "FriendlyByteBuf")
    rename("1.20.5", """import net\.minecraft\.network\.codec\.StreamCodec;""", "import za.co.neroland.nerolandcore.network.legacy.LegacyStreamCodec;")
    rename("1.20.5", """\bStreamCodec\b""", "LegacyStreamCodec")
    rename("1.20.5", """import net\.minecraft\.network\.protocol\.common\.custom\.CustomPacketPayload;""", "import za.co.neroland.nerolandcore.network.legacy.LegacyPayload;")
    rename("1.20.5", """(?<![.\w])CustomPacketPayload\b""", "LegacyPayload")
    // 1.21.11 renamed ResourceLocation -> Identifier and ResourceKey.location() -> identifier().
    rename("1.21.11", """\bIdentifier\b""", "ResourceLocation")
    rename("1.21.11", """\.identifier\(\)""", ".location()")
    rename("1.21", """\b((?:net\.minecraft\.resources\.)?ResourceLocation)\s*\.(?:fromNamespaceAndPath|parse|withDefaultNamespace)\(""", "new \$1(")
    rename("1.21", """\bResourceLocation::parse\b""", "ResourceLocation::new")
    // 26.1 renamed GuiGraphics -> GuiGraphicsExtractor and its drawString(..) -> text(..). The text()
    // rename is keyed on the receiver names this codebase uses for the graphics object (g / graphics).
    rename("26.1", """\bGuiGraphicsExtractor\b""", "GuiGraphics")
    // 1.21.1-1.21.4 have no SavedDataType and an abstract NBT SavedData.save(..). Core ships look-alikes
    // in data.compat; stores are declared through data.SavedDataCompat, so only these two lines differ.
    rename("1.21.5", """import net\.minecraft\.world\.level\.saveddata\.SavedDataType;""",
            "import za.co.neroland.nerolandcore.data.compat.SavedDataType;")
    rename("1.21.5", """(\bclass\s+\w+\s+)extends\s+SavedData\b""",
            "\$1extends za.co.neroland.nerolandcore.data.compat.CodecSavedData")
    rename("26.1", """\b(g|graphics|guiGraphics)\.text\(""", "\$1.drawString(")
    // 1.21.2 renamed Registry.get(ResourceLocation|ResourceKey) -> getValue(..) (same arguments, same result).
    // Keyed on BuiltInRegistries receivers so Map.Entry/BlockState getValue(..) calls are left alone.
    rename("1.21.2", """\b(BuiltInRegistries\.[A-Z_]+)\.getValue\(""", "\$1.get(")
    // 1.21.1-1.21.5 have no ValueInput/ValueOutput (block entities load/save a CompoundTag + registry
    // lookup). Core ships look-alikes in data.compat; the save/load overrides themselves are //? blocks.
    rename("1.21.6", """import net\.minecraft\.world\.level\.storage\.ValueInput;""",
            "import za.co.neroland.nerolandcore.data.compat.ValueInput;")
    rename("1.21.6", """import net\.minecraft\.world\.level\.storage\.ValueOutput;""",
            "import za.co.neroland.nerolandcore.data.compat.ValueOutput;")
    // Loader APIs renamed for 26.1: Fabric Transfer's ContainerStorage was InventoryStorage, the payload
    // registries were playS2C/playC2S; Forge's ModList was an instance (ModList.get()).
    rename("26.1", """\bContainerStorage\b""", "InventoryStorage")
    rename("26.1", """PayloadTypeRegistry\.clientboundPlay\(\)""", "PayloadTypeRegistry.playS2C()")
    rename("26.1", """PayloadTypeRegistry\.serverboundPlay\(\)""", "PayloadTypeRegistry.playC2S()")
    rename("26.1", """\bModList\.(getMods|isLoaded|getModContainerById)\(""", "ModList.get().\$1(")
    // --- NeroEvents additions (pure renames; same rules as above) ---
    // 26.1 moved CameraRenderState into renderer.state.level.
    rename("26.1", """import net\.minecraft\.client\.renderer\.state\.level\.CameraRenderState;""",
            "import net.minecraft.client.renderer.state.CameraRenderState;")
    // 1.21.11 moved RenderType into renderer.rendertype and split its factories into RenderTypes.
    rename("1.21.11", """import net\.minecraft\.client\.renderer\.rendertype\.RenderTypes?;""",
            "import net.minecraft.client.renderer.RenderType;")
    rename("1.21.11", """\bRenderTypes(\.|::)""", "RenderType\$1")
    // 1.21.9 render states + SubmitNodeCollector: before it, client.compat has same-named look-alikes that run the
    // 26.x submit(..) code straight into the old immediate-mode buffers (1.21.1, with no entity render states at
    // all, also gets an EntityModel look-alike).
    rename("1.21.9", """import net\.minecraft\.client\.renderer\.(SubmitNodeCollector|blockentity\.BlockEntityRenderer|blockentity\.state\.BlockEntityRenderState|feature\.ModelFeatureRenderer|state\.(?:level\.)?CameraRenderState|entity\.EntityRenderer|entity\.state\.EntityRenderState);""",
            "import za.co.neroland.neroevents.client.compat.\$1;")
    // 1.21.9 input events: before it, screens got raw (key, scan, modifiers) / (x, y, button) / (char, modifiers);
    // compat.mc has look-alike records and the overrides themselves are //? blocks.
    rename("1.21.9", """import net\.minecraft\.client\.input\.(KeyEvent|MouseButtonEvent|CharacterEvent);""",
            "import za.co.neroland.neroevents.compat.mc.\$1;")
    rename("1.21.2", """import net\.minecraft\.client\.model\.EntityModel;""",
            "import za.co.neroland.neroevents.client.compat.EntityModel;")
    rename("1.21.9", """import za\.co\.neroland\.neroevents\.client\.compat\.(?:\w+\.)*(\w+);""",
            "import za.co.neroland.neroevents.client.compat.\$1;")
    // 26.1 GuiGraphicsExtractor method names and screen render names (keyed on the GUI-graphics argument so entity
    // renderers' extractRenderState is left alone).
    rename("26.1", """\b(g|graphics|guiGraphics)\.outline\(""", "za.co.neroland.neroevents.client.GuiCompat.outline(\$1, ")
    rename("26.1", """\bextractRenderState\((?=\s*(?:GuiGraphics(?:Extractor)?\b|(?:g|graphics|guiGraphics)\s*,))""", "render(")
    rename("26.1", """\bextractLabels\(""", "renderLabels(")
    rename("26.1", """\bextractWidgetRenderState\(""", "renderWidget(")
    rename("1.20.5", """protected void renderWidget\(""", "public void renderWidget(")
    rename("26.1", """\b(g|graphics|guiGraphics)\.centeredText\(""", "\$1.drawCenteredString(")
    // 26.1 made ChunkPos a record: static asLong(..) became pack(..), the BlockPos constructor containing(..), and the
    // x/z fields accessors (keyed on this codebase's ChunkPos variable names).
    rename("26.1", """\bChunkPos\.pack\(""", "ChunkPos.asLong(")
    rename("26.1", """\bChunkPos\.containing\(""", "new ChunkPos(")
    rename("26.1", """\b(chunkPos|centre)\.([xz])\(\)""", "\$1.\$2")
    // 26.1 Player.sendSystemMessage/sendOverlayMessage were displayClientMessage(.., false|true); routed through
    // compat.mc.ChatCompat so the receiver keeps its static type.
    rename("26.1", """(?<![\w.])([a-z]\w*(?:\.[a-z]\w*)*)\.sendSystemMessage\(""", "za.co.neroland.neroevents.compat.mc.ChatCompat.system(\$1, ")
    rename("26.1", """(?<![\w.])([a-z]\w*(?:\.[a-z]\w*)*)\.sendOverlayMessage\(""", "za.co.neroland.neroevents.compat.mc.ChatCompat.overlay(\$1, ")
    // Other 26.1 renames: world clocks were Level.getDayTime(), Particle.getLightCoords was getLightColor, Entity.interact
    // gained the hit location (unused by these overrides).
    rename("26.1", """\.getDefaultClockTime\(\)""", ".getDayTime()")
    rename("26.1", """\bgetLightCoords\(""", "getLightColor(")
    rename("26.1", """\binteract\(Player (\w+), InteractionHand (\w+), Vec3 \w+\)""", "interact(Player \$1, InteractionHand \$2)")
    // 1.21.6 ValueInput/ValueOutput calls Core's 1.21.1-1.21.5 look-alikes don't carry: compat.mc.Values.
    rename("1.21.6", """\b(input|output)\.(putDouble|putFloat|putByte|getDoubleOr|getFloatOr|getByteOr|storeNullable|child|childOrEmpty)\(""",
            "za.co.neroland.neroevents.compat.mc.Values.\$2(\$1, ")
    rename("1.21.6", """\bContainerHelper\.(saveAllItems|loadAllItems)\((input|output), """,
            "za.co.neroland.neroevents.compat.mc.Values.\$1(\$2, ")
    // 1.21.6: Commands.hasPermission(level) predicates (compat.mc.PermissionCompat before it), ServerPlayer.level()
    // narrowed to ServerLevel (it was serverLevel()).
    rename("1.21.6", """\b(?:net\.minecraft\.commands\.)?Commands\.hasPermission\(""", "za.co.neroland.neroevents.compat.mc.PermissionCompat.level(")
    rename("1.21.6", """\bServerLevel (\w+) = (player|serverPlayer|sp|owner)\.level\(\);""", "ServerLevel \$1 = \$2.serverLevel();")
    // 1.21.6 GUI pipelines: before it, blit took a RenderType factory.
    rename("1.21.6", """\bRenderPipelines\.GUI_TEXTURED\b""", "net.minecraft.client.renderer.RenderType::guiTextured")
    rename("1.21.6", """import net\.minecraft\.client\.renderer\.RenderPipelines;""", "")
    // 1.21.5 renames: MobEffects.CONFUSION -> NAUSEA, Entity.moveTo -> snapTo.
    rename("1.21.5", """\bMobEffects\.NAUSEA\b""", "MobEffects.CONFUSION")
    rename("1.21.5", """\.snapTo\(""", ".moveTo(")
    // 1.21.5: Entity.getInterpolation() (compat.mc.InterpolationHandler before it, fed from lerpTo) and the
    // TooltipDisplay tooltip signature.
    rename("1.21.5", """\bnet\.minecraft\.world\.entity\.InterpolationHandler\b""", "za.co.neroland.neroevents.compat.mc.InterpolationHandler")
    rename("1.21.5", """@Override(\s+)public ((?:[\w.]+\.)?InterpolationHandler) getInterpolation\(\)""", "public \$2 getInterpolation()")
    rename("1.21.5", """import net\.minecraft\.world\.item\.component\.TooltipDisplay;""", "")
    rename("1.21.5", """TooltipDisplay display,(\s*)Consumer<Component> tooltip, TooltipFlag flag\) \{""",
            "java.util.List<Component> tooltipLines,\$1TooltipFlag flag) { Consumer<Component> tooltip = tooltipLines::add;")
    rename("1.21.5", """super\.appendHoverText\(stack, context, display, tooltip, flag\)""", "super.appendHoverText(stack, context, tooltipLines, flag)")
    // 1.21.2 renames: item/block Properties carry their registry id (setId) and a block item's description prefix is
    // an explicit opt-in, entity types are built from their key, level heights became getMinY/getMaxY (max is
    // inclusive now).
    rename("1.21.2", """\bEntitySpawnReason\.SPAWN_ITEM_USE\b""", "MobSpawnType.SPAWN_EGG")
    rename("1.21.2", """\bEntitySpawnReason\b""", "MobSpawnType")
    rename("1.20.5", """public SpawnGroupData finalizeSpawn\(([^)]*SpawnGroupData \w+)\)""", "public SpawnGroupData finalizeSpawn(\$1, net.minecraft.nbt.CompoundTag spawnData)")
    rename("1.20.5", """super\.finalizeSpawn\(([^)]*), groupData\);""", "super.finalizeSpawn(\$1, groupData, spawnData);")
    rename("1.20.5", """super\.defineSynchedData\(builder\)""", "super.defineSynchedData()")
    rename("1.20.5", """\.igniteForSeconds\(""", ".setSecondsOnFire(")
    rename("1.21.2", """\.setId\((key|k)\)""", "")
    rename("1.21.2", """\.useBlockDescriptionPrefix\(\)""", "")
    rename("1.21.2", """\.build\(key\)\)""", ".build(key.location().toString()))")
    rename("1.21.2", """(\w+(?:\(\))?)\.getMaxY\(\)""", "(\$1.getMaxBuildHeight() - 1)")
    rename("1.21.2", """\.getMinY\(\)""", ".getMinBuildHeight()")
    // 1.21.11 renamed ResourceLocationArgument -> IdentifierArgument (with ResourceLocation -> Identifier).
    rename("1.21.11", """\bIdentifierArgument\b""", "ResourceLocationArgument")
    // 1.21.9 introduced ContainerUser for container open/close; before it the viewer was always a Player.
    rename("1.21.9", """import net\.minecraft\.world\.entity\.ContainerUser;""", "")
    rename("1.21.9", """\bContainerUser\b""", "net.minecraft.world.entity.player.Player")
    // 1.21.9 renamed the particle cap ParticleGroup -> ParticleLimit (same constructor) and getParticleGroup() ->
    // getParticleLimit(); the particle classes' sprite/layer changes are //? blocks.
    rename("1.21.9", """\bParticleLimit\b""", "ParticleGroup")
    rename("1.21.9", """\bgetParticleLimit\(\)""", "getParticleGroup()")
    // 1.21.9 input events: super calls from the event-shaped overrides go back to the raw-argument forms.
    rename("1.21.9", """\bsuper\.mouseClicked\(event, doubleClick\)""", "super.mouseClicked(event.x(), event.y(), event.button())")
    rename("1.21.9", """\bsuper\.mouseReleased\(event\)""", "super.mouseReleased(event.x(), event.y(), event.button())")
    rename("1.21.9", """\bsuper\.mouseDragged\(event, (\w+), (\w+)\)""", "super.mouseDragged(event.x(), event.y(), event.button(), \$1, \$2)")
    // 1.21.5 CompoundTag getters with a fallback / Optional arrays / getListOrEmpty: compat.mc.Nbt before it (keyed on
    // the tag variable names the resumable-state code uses).
    rename("1.21.5", """\b(tag|entry)\.get(Int|Long|String|Boolean|Double|Byte|Float)Or\(""", "za.co.neroland.neroevents.compat.mc.Nbt.get\$2Or(\$1, ")
    rename("1.21.5", """\btag\.(getLongArray|getIntArray|getListOrEmpty)\(""", "za.co.neroland.neroevents.compat.mc.Nbt.\$1(tag, ")
    rename("1.21.5", """\blist\.getCompoundOrEmpty\(""", "list.getCompound(")
    // 1.21.9 renamed DedicatedServer.getSpawnProtectionRadius() -> spawnProtectionRadius().
    rename("1.21.9", """\bdedicated\.spawnProtectionRadius\(\)""", "dedicated.getSpawnProtectionRadius()")
    // 1.21.11 renamed FriendlyByteBuf.read/writeResourceLocation -> read/writeIdentifier.
    rename("1.21.11", """\.readIdentifier\(\)""", ".readResourceLocation()")
    rename("1.21.11", """\.writeIdentifier\(""", ".writeResourceLocation(")
    // 26.1 renamed Entity.getTags() -> entityTags().
    rename("26.1", """\.entityTags\(\)""", ".getTags()")
    // 1.21.6 loads entities from a ValueInput; before it straight from the CompoundTag.
    rename("1.21.6", """import net\.minecraft\.world\.level\.storage\.TagValueInput;""", "")
    rename("1.21.6", """\.load\(TagValueInput\.create\(ProblemReporter\.DISCARDING, [^,]+, (\w+)\)\)""", ".load(\$1)")
    // 1.21.6 added the screenshot downscale argument.
    rename("1.21.6", """(Screenshot\.grab\([^;]*?mainRenderTarget\(mc\)), 1,""", "\$1,")
    // 1.21.5 renamed MobEffects MOVEMENT_SLOWDOWN -> SLOWNESS and DIG_SLOWDOWN -> MINING_FATIGUE.
    rename("1.21.5", """\bMobEffects\.SLOWNESS\b""", "MobEffects.MOVEMENT_SLOWDOWN")
    rename("1.21.5", """\bMobEffects\.MINING_FATIGUE\b""", "MobEffects.DIG_SLOWDOWN")
    // 1.21.2 cached BlockState.isSolidRender() against an empty getter; before it the getter and position were passed.
    rename("1.21.2", """\.isSolidRender\(\)""", ".isSolidRender(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO)")
    // Loader change at 1.21.9: NeoForge FMLEnvironment fields became methods.
    rename("1.21.9", """\bFMLEnvironment\.getDist\(\)""", "FMLEnvironment.dist")
    rename("1.21.9", """\bFMLEnvironment\.isProduction\(\)""", "FMLEnvironment.production")
}

@Suppress("UNCHECKED_CAST")
fun jsonMap(v: Any?): MutableMap<String, Any?> = v as MutableMap<String, Any?>

fun rootPropOrNull(name: String): String? = rootProject.findProperty(name)?.toString()?.takeIf { it.isNotEmpty() }

// A switch is on unless gradle.properties sets it to false.
fun compatOn(flag: String): Boolean = (rootPropOrNull(flag) ?: "true").trim() == "true"

// Optional sibling mods: id to the package / class stem of its compat bridge, and the -P flag that loads it in a dev
// run. A sibling is compiled in only while `<id>_compat`, `<id>_compat_<mc>` and `<id>_compat_<loader>_<mc>` are all
// on (a sibling with no build for a line is switched off there); otherwise its bridge and service entry are left out.
val compatSiblings = listOf(
        Triple("nerospace", "nerospace", "Nerospace"), Triple("nerocreatures", "creatures", "Creatures"),
        Triple("nerocolonies", "colonies", "Colonies"), Triple("neroagriculture", "agriculture", "Agriculture"),
        Triple("nerofactions", "factions", "Factions"))
val siblingRun = mapOf("nerospace" to "withNerospace", "nerocreatures" to "withNeroCreatures",
        "nerocolonies" to "withNeroColonies", "neroagriculture" to "withNeroAgriculture", "nerofactions" to "withNeroFactions")

subprojects {
    if (parent?.parent == null) {
        return@subprojects
    }
    // Open Parties and Claims (xaero.pac) has its own maven.
    repositories {
        maven {
            name = "ChocolateMinecraft"
            url = uri("https://chocolateminecraft.com/maven")
            content { includeGroup("xaero.pac") }
        }
    }

    if (name == "1.20" || name.startsWith("1.20.")) {
        // Java 17 lines: inventory_changed item predicates in every advancement take the old list / tag form.
        tasks.named<ProcessResources>("processResources") {
            val pr = this
            doLast {
                if (project.extra["javaRelease"] != 17) {
                    return@doLast
                }
                project.fileTree(pr.destinationDir).matching {
                    include("data/neroevents/advancements/**/*.json")
                }.forEach { file ->
                    val advancement = jsonMap(JsonSlurper().parse(file))
                    (advancement["criteria"] as? Map<*, *>)?.values?.forEach { c ->
                        val criterion = jsonMap(c)
                        if (criterion["trigger"] == "minecraft:inventory_changed") {
                            (jsonMap(criterion["conditions"])["items"] as? List<*>)?.forEach { p ->
                                val predicate = jsonMap(p)
                                if (predicate["items"] is String) {
                                    val item = predicate.remove("items") as String
                                    if (item.startsWith("#")) {
                                        predicate["tag"] = item.substring(1)
                                    } else {
                                        predicate["items"] = listOf(item)
                                    }
                                }
                            }
                        }
                    }
                    file.writeText(JsonOutput.toJson(advancement), Charsets.UTF_8)
                }
            }
        }
    }

    // Runs before the loader convention's own afterEvaluate, so the metadata tokens below are in place in time.
    afterEvaluate {
        val node = nerolandNode
        val loader = node.loader
        val mc = node.mc
        val main = the<SourceSetContainer>()["main"]
        val remapped = loader == "fabric" && node.obfuscated
        val compileOnlyConf = if (remapped) "modCompileOnly" else "compileOnly"
        val runtimeOnlyConf = if (remapped) "modRuntimeOnly" else "runtimeOnly"
        fun bridgeOff(pkg: String, bridge: String, service: String) {
            main.java.exclude("za/co/neroland/neroevents/compat/$pkg/$bridge.java")
            main.resources.exclude("META-INF/services/za.co.neroland.neroevents.compat.$pkg.$service")
        }
        // An optional dependency line for the mod metadata: a mods.toml table or a fabric.mod.json `suggests` entry.
        fun metadataDep(modId: String, floor: String): String = when (loader) {
            "fabric" -> ", \"$modId\": \">=$floor\""
            else -> "\n[[dependencies.${rootProject.property("mod_id")}]]\nmodId = \"$modId\"\n" +
                    (if (loader == "forge") "mandatory = false" else "type = \"optional\"") +
                    "\nversionRange = \"[$floor,)\"\nordering = \"AFTER\"\nside = \"BOTH\"\n"
        }
        val tokenSuffix = if (loader == "fabric") "suggest" else "dep"

        // NeroEconomy: always compiled against (the bridge is guarded at runtime), never bundled.
        val economyVersion = rootProject.property("neroeconomy_version").toString()
        val economyMc = rootPropOrNull("neroeconomy_mc_${loader}_$mc") ?: rootPropOrNull("neroeconomy_mc_$mc") ?: mc
        val economy = "za.co.neroland.neroeconomy:neroeconomy-$loader-$economyMc:$economyVersion"
        dependencies.add(compileOnlyConf, economy)
        if (loader != "forge" && project.hasProperty("withNeroEconomy") && economyMc == mc) {
            dependencies.add(runtimeOnlyConf, economy)
        }

        compatSiblings.forEach { (id, pkg, cls) ->
            val version = rootProject.property("${id}_version").toString()
            val on = compatOn("${id}_compat") && compatOn("${id}_compat_$mc") && compatOn("${id}_compat_${loader}_$mc")
            node.tokens["${id}_$tokenSuffix"] = if (on) metadataDep(id, version) else ""
            if (on) {
                val siblingMc = rootPropOrNull("${id}_mc_${loader}_$mc") ?: rootPropOrNull("${id}_mc_$mc")
                        ?: rootPropOrNull("siblings_mc_${loader}_$mc") ?: rootPropOrNull("siblings_mc_$mc") ?: mc
                val coordinate = "za.co.neroland.$id:$id-$loader-$siblingMc:$version"
                dependencies.add(compileOnlyConf, coordinate)
                if (project.hasProperty(siblingRun.getValue(id)) && siblingMc == mc) {
                    dependencies.add(runtimeOnlyConf, coordinate)
                }
            } else {
                bridgeOff(pkg, "Nero${cls}Bridge", "${cls}Bridge")
            }
        }

        // Open Parties and Claims: the common API only, for the claim-protection bridge.
        val opacVersion = rootPropOrNull("opac_version_$mc")
        val opacOn = compatOn("opac_compat") && opacVersion != null
        node.tokens["opac_$tokenSuffix"] = if (opacOn) metadataDep("openpartiesandclaims", opacVersion!!) else ""
        if (opacOn) {
            dependencies.add("compileOnly", "xaero.pac:open-parties-and-claims-common-$mc:$opacVersion") {
                isTransitive = false
            }
            if (loader == "neoforge" && project.hasProperty("withOpac")) {
                dependencies.add("runtimeOnly", "xaero.pac:open-parties-and-claims-neoforge-$mc:$opacVersion")
            }
        } else {
            bridgeOff("opac", "XaeroOpacBridge", "OpacBridge")
        }
    }
}
