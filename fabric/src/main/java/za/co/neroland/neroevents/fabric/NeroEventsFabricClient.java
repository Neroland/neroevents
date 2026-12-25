package za.co.neroland.neroevents.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
//? if >=26.1 {
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
//?}
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
//? if >=26.1 {
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
//?}
//? if <26.4 {
/*import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
*///?}
//? if >=1.21.6 {
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
//?}
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import za.co.neroland.neroevents.NeroEventsCommon;
import za.co.neroland.neroevents.client.EventsClient;
import za.co.neroland.neroevents.client.GalleryCaptureHarness;
import za.co.neroland.neroevents.client.fx.EventFxClient;
import za.co.neroland.neroevents.client.fx.EventParticle;
import za.co.neroland.neroevents.client.fx.RenderBudget;
import za.co.neroland.neroevents.client.fx.RenderBudgetCommand;
import za.co.neroland.neroevents.client.hud.EventHud;
import za.co.neroland.neroevents.client.render.EventConsoleRenderer;
import za.co.neroland.neroevents.client.screen.EventConsoleScreen;
import za.co.neroland.neroevents.console.ConsoleBlocks;
import za.co.neroland.neroevents.fx.EventParticles;
import za.co.neroland.neroevents.network.EventNetwork;
import za.co.neroland.neroevents.payload.client.PayloadEntityRenderers;
import za.co.neroland.neroevents.storm.StormParticles;
import za.co.neroland.neroevents.storm.StormVariant;
import za.co.neroland.neroevents.storm.client.StormClient;
import za.co.neroland.neroevents.storm.client.StormParticle;
import za.co.neroland.neroevents.war.WarBlocks;
import za.co.neroland.neroevents.holdout.client.DistressBeaconRenderer;
import za.co.neroland.neroevents.payload.registry.CorePayloadBlockEntities;
import za.co.neroland.neroevents.war.client.WarBeaconRenderer;

/** Fabric client entry point for NeroEvents. */
public final class NeroEventsFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        NeroEventsCommon.LOGGER.info("[NeroEvents] Fabric client bootstrap");
        // Clientbound receivers (client-only API; the main entry point already registered the types).
        FabricEventNetwork.registerClient();
        // The payload entities' renderers (supply pod, meteor, debris): one table in common.
        PayloadEntityRenderers.registerAll(new PayloadEntityRenderers.Sink() {
            @Override
            public <E extends Entity> void register(EntityType<? extends E> type, EntityRendererProvider<E> provider) {
                //? if >=26.4 {
                net.minecraft.core.Registry.register(
                        net.minecraft.client.core.registries.BuiltInClientRegistries.ENTITY_RENDERER,
                        net.minecraft.resources.ResourceKey.create(
                                net.minecraft.client.core.registries.ClientRegistries.ENTITY_RENDERER,
                                net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type)),
                        provider);
                //?} else {
                /*EntityRendererRegistry.register(type, provider);
                *///?}
            }
        });
        //? if >=26.4 {
        blockEntityRenderer(WarBlocks.WAR_BEACON_BLOCK_ENTITY.get(), ctx -> new WarBeaconRenderer());
        blockEntityRenderer(CorePayloadBlockEntities.DISTRESS_BEACON.get(),
                ctx -> new DistressBeaconRenderer());
        menuScreen(ConsoleBlocks.EVENT_CONSOLE_MENU.get(), EventConsoleScreen::new);
        blockEntityRenderer(ConsoleBlocks.EVENT_CONSOLE_BLOCK_ENTITY.get(), ctx -> new EventConsoleRenderer());
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(NeroEventsCommon.MOD_ID, "event_hud"),
                graphics -> EventHud.render(graphics));
        //?} else {
        /*// The war beacon's pylon, emitter ring and ground capture ring.
        BlockEntityRendererRegistry.register(WarBlocks.WAR_BEACON_BLOCK_ENTITY.get(), ctx -> new WarBeaconRenderer());
        BlockEntityRendererRegistry.register(CorePayloadBlockEntities.DISTRESS_BEACON.get(),
                ctx -> new DistressBeaconRenderer());
        // The Event Console: its screen, the severity glyph on its face and the event HUD + its dismiss key.
        MenuScreens.register(ConsoleBlocks.EVENT_CONSOLE_MENU.get(), EventConsoleScreen::new);
        BlockEntityRendererRegistry.register(ConsoleBlocks.EVENT_CONSOLE_BLOCK_ENTITY.get(),
                ctx -> new EventConsoleRenderer());
        *///?}
        //? if >=26.4 {
        //?} else if >=1.21.6 {
        /*HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(NeroEventsCommon.MOD_ID, "event_hud"),
                (graphics, delta) -> EventHud.render(graphics));
        *///?} else {
        /*// Fabric API before 1.21.6 has no HUD element registry: the event HUD is drawn from the HUD callback.
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(
                (graphics, delta) -> EventHud.render(graphics));
        *///?}
        //? if >=26.1 {
        KeyMappingHelper.registerKeyMapping(EventsClient.DISMISS_HUD);
        KeyMappingHelper.registerKeyMapping(EventsClient.OPEN_HUD_SETTINGS);
        //?} else {
        /*net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(EventsClient.DISMISS_HUD);
        net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(EventsClient.OPEN_HUD_SETTINGS);
        *///?}
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            EventsClient.tick();
            GalleryCaptureHarness.tick();
            // Fabric has no tint registration event here: the console tint goes straight into the colour table.
            EventsClient.registerTintFallback();
        });
        // The four storm particles.
        for (StormVariant variant : StormVariant.values()) {
            //? if >=26.1 {
            ParticleProviderRegistry.getInstance().register(StormParticles.forVariant(variant).get(),
                    sprites -> StormParticle.provider(variant).apply(sprites));
            //?} else {
            /*net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance().register(
                    StormParticles.forVariant(variant).get(), sprites -> StormParticle.provider(variant).apply(sprites));
            *///?}
        }
        // The five payload particles, the effects behind them and the client-only /nsevgallery and /nsevrender.
        for (EventParticles.Kind kind : EventParticles.Kind.values()) {
            //? if >=26.1 {
            ParticleProviderRegistry.getInstance().register(EventParticles.forKind(kind).get(),
                    sprites -> EventParticle.provider(kind).apply(sprites));
            //?} else {
            /*net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance().register(
                    EventParticles.forKind(kind).get(), sprites -> EventParticle.provider(kind).apply(sprites));
            *///?}
        }
        EventFxClient.install();
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            GalleryCaptureHarness.registerClientCommands(dispatcher);
            RenderBudgetCommand.register(dispatcher);
        });
        // A new session starts from a clean client mirror.
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            StormClient.reset();
            EventFxClient.reset();
            RenderBudget.reset();
            EventNetwork.clearClientCaches();
        });
    }
    //? if >=26.4 {

    // 26.4 keeps renderers and menu screens in client registries; Fabric leaves them open until mod initialisation ends.
    private static <T extends net.minecraft.world.level.block.entity.BlockEntity,
            S extends net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState>
            void blockEntityRenderer(net.minecraft.world.level.block.entity.BlockEntityType<? extends T> type,
                    net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider<T, S> provider) {
        net.minecraft.core.Registry.register(
                net.minecraft.client.core.registries.BuiltInClientRegistries.BLOCK_ENTITY_RENDERER,
                net.minecraft.resources.ResourceKey.create(
                        net.minecraft.client.core.registries.ClientRegistries.BLOCK_ENTITY_RENDERER,
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type)),
                provider);
    }

    private static <M extends net.minecraft.world.inventory.AbstractContainerMenu,
            U extends net.minecraft.client.gui.screens.Screen & net.minecraft.client.gui.screens.inventory.MenuAccess<M>>
            void menuScreen(net.minecraft.world.inventory.MenuType<M> type,
                    MenuScreens.ScreenConstructor<M, U> constructor) {
        net.minecraft.core.Registry.register(net.minecraft.client.core.registries.BuiltInClientRegistries.MENU_SCREEN,
                net.minecraft.resources.ResourceKey.create(
                        net.minecraft.client.core.registries.ClientRegistries.MENU_SCREEN,
                        net.minecraft.core.registries.BuiltInRegistries.MENU.getKey(type)),
                constructor);
    }
    //?}
}
