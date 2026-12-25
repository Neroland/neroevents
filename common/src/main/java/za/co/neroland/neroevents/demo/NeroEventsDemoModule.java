package za.co.neroland.neroevents.demo;

//? if >=26.3 {
import java.util.List;
import java.util.Optional;
import java.util.Random;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import za.co.neroland.nerolandcore.demo.DemoBuildContext;
import za.co.neroland.nerolandcore.demo.DemoFootprint;
import za.co.neroland.nerolandcore.demo.DemoModule;
import za.co.neroland.nerolandcore.demo.DemoRegistry;

import za.co.neroland.neroevents.NeroEventsCommon;
import za.co.neroland.neroevents.console.ConsoleBlocks;
import za.co.neroland.neroevents.console.EventConsoleBlock;
import za.co.neroland.neroevents.event.persist.EventEngineState;
import za.co.neroland.neroevents.holdout.DistressBeaconBlock;
import za.co.neroland.neroevents.holdout.DistressBeaconBlockEntity;
import za.co.neroland.neroevents.payload.registry.CorePayloadBlocks;
import za.co.neroland.neroevents.payload.debris.DebrisEntity;
import za.co.neroland.neroevents.payload.debris.WreckLayout;
import za.co.neroland.neroevents.payload.debris.WreckLayouts;
import za.co.neroland.neroevents.payload.debris.WreckPlacer;
import za.co.neroland.neroevents.payload.meteor.CraterPlan;
import za.co.neroland.neroevents.payload.meteor.CraterPocketBlockEntity;
import za.co.neroland.neroevents.payload.meteor.MeteorEntity;
import za.co.neroland.neroevents.payload.supply.SupplyPodEntity;
import za.co.neroland.neroevents.protect.ExclusionZones.ExclusionZone;
import za.co.neroland.neroevents.scavenger.ScavengerEntity;
import za.co.neroland.neroevents.scavenger.ScavengerRole;
import za.co.neroland.neroevents.war.WarBeaconBlockEntity;
import za.co.neroland.neroevents.war.WarBlocks;

// NeroEvents' plot in Neroland Core's demo world: what each kind of event leaves behind, standing still. Everything here
// is a display that belongs to no event: no event is started, nothing holds loot, nothing counts toward a reward and no
// player is stored or named. The world also gets one exclusion zone around the demo, so a real event the scheduler
// may start later never lands on an exhibit.
public final class NeroEventsDemoModule implements DemoModule {

    private static final DemoFootprint FOOTPRINT = DemoFootprint.of(38, 40);
    private static final int GUIDE_LINES = 6;
    private static final String ZONE = "nero_mods_demo";
    // The two made-up sides of the war stop, as 0xRRGGBB.
    private static final int SIDE_A_COLOUR = 0x2FD6C3;
    private static final int SIDE_B_COLOUR = 0xF2A33C;
    // Blocks around the hub that events keep off: well past the last plot.
    private static final int ZONE_RADIUS = 1000;

    private NeroEventsDemoModule() {
    }

    // Registers the exhibit with Core. Never lets a failure reach the rest of the mod's setup.
    public static void register() {
        try {
            DemoRegistry.register(new NeroEventsDemoModule());
        } catch (RuntimeException | LinkageError e) {
            NeroEventsCommon.LOGGER.warn("[NeroEvents] demo module not registered: {}", e.getClass().getSimpleName());
        }
    }

    @Override
    public String modId() {
        return NeroEventsCommon.MOD_ID;
    }

    @Override
    public Component displayName() {
        return Component.translatable("demo.neroevents.name");
    }

    @Override
    public Identifier icon() {
        return Identifier.fromNamespaceAndPath(NeroEventsCommon.MOD_ID, "textures/item/salvage_core_fragment.png");
    }

    @Override
    public DemoFootprint footprint() {
        return FOOTPRINT;
    }

    @Override
    public List<Component> guide() {
        return java.util.stream.IntStream.rangeClosed(1, GUIDE_LINES)
                .<Component>mapToObj(line -> Component.translatable("demo.neroevents.guide." + line)).toList();
    }

    @Override
    public void build(DemoBuildContext ctx) {
        keepEventsOff(ctx);
        debris(ctx);
        meteor(ctx);
        supply(ctx);
        war(ctx);
        console(ctx);
        scavengers(ctx);
        beacon(ctx);
    }

    private static void keepEventsOff(DemoBuildContext ctx) {
        BlockPos hub = ctx.hubSpawn();
        EventEngineState.get(ctx.server()).addZone(ExclusionZone.of(ZONE, ctx.level().dimension().identifier(),
                hub.getX() - ZONE_RADIUS, hub.getZ() - ZONE_RADIUS, hub.getX() + ZONE_RADIUS,
                hub.getZ() + ZONE_RADIUS));
    }

    // Two of the shipped wreck layouts with empty salvage crates, and a hull fragment tumbling above them.
    private static void debris(DemoBuildContext ctx) {
        BlockState slab = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        floor(ctx, 2, 2, 15, 11, slab, CorePayloadBlocks.SCORCHED_PANEL.get().defaultBlockState());
        wreck(ctx, "wreck_pod_shell", ctx.at(3, 1, 4));
        wreck(ctx, "wreck_hull_rib", ctx.at(10, 1, 4));
        spawn(ctx, DebrisEntity.display(ctx.level(), at(ctx, 8), ctx.origin().getY() + 5, atZ(ctx, 5)));
        sign(ctx, "debris", 8, 7, 5);
    }

    private static void wreck(DemoBuildContext ctx, String name, BlockPos corner) {
        Optional<WreckLayout> layout = WreckLayouts.get(ctx.server(), WreckLayouts.idOf(name));
        if (layout.isEmpty()) {
            return;
        }
        // No event, no loot table: the crates are placed empty and already opened.
        WreckPlacer.ServerWreckWorld world = new WreckPlacer.ServerWreckWorld(ctx.level(), null, null, 0L, 0L);
        for (WreckLayout.Placement cell : layout.get().placements()) {
            world.place(corner.offset(cell.x(), cell.y(), cell.z()), cell);
        }
    }

    // A low mound with a real crater shape dug into it, and a meteor hanging over the hole.
    private static void meteor(DemoBuildContext ctx) {
        int cx = 26;
        int cz = 6;
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                int d2 = dx * dx + dz * dz;
                for (int y = 0; y <= 2; y++) {
                    if (d2 <= (y == 2 ? 19 : 30)) {
                        ctx.set(ctx.at(cx + dx, y, cz + dz), Blocks.TUFF.defaultBlockState());
                    }
                }
            }
        }
        CraterPlan plan = CraterPlan.of(ctx.at(cx, 2, cz), 3, false, 5, 1, new Random(0x6E45L));
        for (CraterPlan.Cell cell : plan.cells()) {
            ctx.set(cell.pos(), switch (cell.kind()) {
                case AIR -> Blocks.AIR.defaultBlockState();
                case CRUST -> CorePayloadBlocks.COOLED_CRUST.get().defaultBlockState();
                case SLAG -> CorePayloadBlocks.METEOR_SLAG.get().defaultBlockState();
                case ORE -> CorePayloadBlocks.EMBEDDED_METEOR_ORE.get().defaultBlockState();
                case POCKET -> CorePayloadBlocks.CRATER_POCKET.get().defaultBlockState();
            });
            if (ctx.level().getBlockEntity(cell.pos()) instanceof CraterPocketBlockEntity pocket) {
                pocket.configure(null, null, 0L, 0L);
            }
        }
        spawn(ctx, MeteorEntity.display(ctx.level(), at(ctx, cx), ctx.origin().getY() + 5, atZ(ctx, cz)));
        sign(ctx, "meteor", cx, 8, cz);
    }

    // The three sizes of supply pod, landed and empty, each on its own pad.
    private static void supply(DemoBuildContext ctx) {
        BlockState plating = CorePayloadBlocks.HULL_PLATING.get().defaultBlockState();
        floor(ctx, 2, 16, 14, 24, Blocks.POLISHED_DEEPSLATE.defaultBlockState(), plating);
        for (int tier = 1; tier <= 3; tier++) {
            int x = 4 * tier;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    ctx.set(ctx.at(x + dx, 0, 20 + dz), dx == 0 && dz == 0
                            ? Blocks.SEA_LANTERN.defaultBlockState() : plating);
                }
            }
            spawn(ctx, SupplyPodEntity.display(ctx.level(), at(ctx, x), ctx.origin().getY() + 1, atZ(ctx, 20), tier,
                    true));
        }
        sign(ctx, "supply", 8, 4, 20);
    }

    // Three war beacons bound to no war: held by one side, fought over, held by the other.
    private static void war(DemoBuildContext ctx) {
        floor(ctx, 16, 16, 30, 24, Blocks.DEEPSLATE_TILES.defaultBlockState(),
                Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        int ticks = WarBeaconBlockEntity.DEFAULT_CAPTURE_TICKS;
        for (int i = 0; i < 3; i++) {
            BlockPos pos = ctx.at(18 + 5 * i, 1, 20);
            ctx.set(pos, WarBlocks.WAR_BEACON.get().defaultBlockState());
            if (ctx.level().getBlockEntity(pos) instanceof WarBeaconBlockEntity beacon) {
                beacon.bind(null, i, SIDE_A_COLOUR, SIDE_B_COLOUR, ticks, 2);
                if (i == 1) {
                    beacon.sync(WarBeaconBlockEntity.NONE, ticks * 2 / 3, true, WarBeaconBlockEntity.SIDE_A);
                } else {
                    beacon.sync(i == 0 ? WarBeaconBlockEntity.SIDE_A : WarBeaconBlockEntity.SIDE_B, 0, false,
                            WarBeaconBlockEntity.NONE);
                }
            }
        }
        sign(ctx, "war", 23, 4, 20);
    }

    // The real Event Console, in a frame of wreck plating.
    private static void console(DemoBuildContext ctx) {
        BlockState plating = CorePayloadBlocks.HULL_PLATING.get().defaultBlockState();
        floor(ctx, 32, 16, 36, 24, Blocks.POLISHED_DEEPSLATE.defaultBlockState(), plating);
        for (int x = 32; x <= 36; x++) {
            for (int y = 1; y <= 3; y++) {
                ctx.set(ctx.at(x, y, 22), y == 2 && x > 32 && x < 36
                        ? CorePayloadBlocks.SCORCHED_PANEL.get().defaultBlockState() : plating);
            }
        }
        ctx.set(ctx.at(34, 1, 21), ConsoleBlocks.EVENT_CONSOLE.get().defaultBlockState()
                .setValue(EventConsoleBlock.FACING, Direction.NORTH));
        sign(ctx, "console", 34, 5, 21);
    }

    // The three jobs of a scavenger crew in front of an emptied wreck. None of them has a mind of its own.
    private static void scavengers(DemoBuildContext ctx) {
        floor(ctx, 2, 28, 18, 38, Blocks.COBBLED_DEEPSLATE.defaultBlockState(),
                CorePayloadBlocks.SCORCHED_PANEL.get().defaultBlockState());
        wreck(ctx, "wreck_pod_shell", ctx.at(8, 1, 32));
        ScavengerRole[] roles = ScavengerRole.values();
        for (int i = 0; i < roles.length; i++) {
            spawn(ctx, ScavengerEntity.display(ctx.level(), roles[i], at(ctx, 6 + 4 * i), ctx.origin().getY() + 1,
                    atZ(ctx, 30), 180.0F));
        }
        sign(ctx, "scavengers", 10, 6, 31);
    }

    // Two lit distress beacons that belong to no event: a whole one and one that is close to falling.
    private static void beacon(DemoBuildContext ctx) {
        floor(ctx, 21, 28, 35, 38, Blocks.DEEPSLATE_TILES.defaultBlockState(),
                CorePayloadBlocks.HULL_PLATING.get().defaultBlockState());
        for (int i = 0; i < 2; i++) {
            BlockPos pos = ctx.at(25 + 6 * i, 1, 33);
            ctx.set(pos, CorePayloadBlocks.DISTRESS_BEACON.get().defaultBlockState()
                    .setValue(DistressBeaconBlock.ACTIVE, true));
            if (ctx.level().getBlockEntity(pos) instanceof DistressBeaconBlockEntity shown) {
                shown.show(i == 0 ? 100 : 20, 100);
            }
        }
        sign(ctx, "beacon", 28, 5, 33);
    }

    private static void floor(DemoBuildContext ctx, int x0, int z0, int x1, int z1, BlockState inside,
            BlockState edge) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean border = x == x0 || x == x1 || z == z0 || z == z1;
                ctx.level().setBlock(ctx.at(x, 0, z), border ? edge : inside, Block.UPDATE_ALL);
            }
        }
    }

    private static double at(DemoBuildContext ctx, int dx) {
        return ctx.origin().getX() + dx + 0.5D;
    }

    private static double atZ(DemoBuildContext ctx, int dz) {
        return ctx.origin().getZ() + dz + 0.5D;
    }

    private static void spawn(DemoBuildContext ctx, Entity entity) {
        ctx.level().addFreshEntity(entity);
    }

    private static void sign(DemoBuildContext ctx, String stop, int x, int y, int z) {
        ctx.guide(ctx.at(x, y, z), List.of(Component.translatable("demo.neroevents." + stop + ".title"),
                Component.translatable("demo.neroevents." + stop + ".try")));
    }
}
//?}
