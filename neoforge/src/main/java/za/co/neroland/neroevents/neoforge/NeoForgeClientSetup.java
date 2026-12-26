package za.co.neroland.neroevents.neoforge;

import java.util.List;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
//? if >=1.20.5 {
import net.neoforged.neoforge.client.event.ClientTickEvent;
//?}
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
//? if >=1.20.5 <26.4 {
/*import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
*///?}
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
//? if >=1.20.4 <26.4 {
/*import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
*///?}
//? if <26.4 {
/*import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
*///?}
//? if >=1.20.5 {
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
//?}
import net.neoforged.neoforge.common.NeoForge;

import za.co.neroland.neroevents.NeroEventsCommon;
import za.co.neroland.neroevents.client.EventsClient;
import za.co.neroland.neroevents.client.GalleryCaptureHarness;
import za.co.neroland.neroevents.client.fx.EventFxClient;
import za.co.neroland.neroevents.client.fx.EventParticle;
import za.co.neroland.neroevents.client.fx.RenderBudget;
import za.co.neroland.neroevents.client.fx.RenderBudgetCommand;
import za.co.neroland.neroevents.client.hud.EventHud;
import za.co.neroland.neroevents.client.render.ConsoleTint;
import za.co.neroland.neroevents.client.render.EventConsoleRenderer;
import za.co.neroland.neroevents.client.screen.EventConsoleScreen;
import za.co.neroland.neroevents.client.screen.EventHudConfigScreen;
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

/**
 * NeoForge client-only setup: the payload entities' renderers, the war beacon's and the Event Console's block-entity
 * renderers, the console screen, tint and HUD settings screen (mod list config button), the event HUD and its
 * dismiss key, the storm particle providers and the disconnect reset of the client mirrors. Loaded only on the
 * physical client (the entry point gates on {@code Dist.CLIENT}), so client classes never reach a dedicated server.
 */
public final class NeoForgeClientSetup {

    private NeoForgeClientSetup() {
    }

    public static void init(IEventBus modEventBus, ModContainer modContainer) {
        //? if >=26.4 {
        modEventBus.addListener(NeoForgeClientSetup::onRegisterClient);
        //?} else {
        /*modEventBus.addListener(NeoForgeClientSetup::onRegisterEntityRenderers);
        modEventBus.addListener(NeoForgeClientSetup::onRegisterParticleProviders);
        *///?}
        //? if >=26.4 {
        //?} else if >=1.20.4 {
        /*modEventBus.addListener((RegisterMenuScreensEvent event) ->
                event.register(ConsoleBlocks.EVENT_CONSOLE_MENU.get(), EventConsoleScreen::new));
        *///?} else {
        /*modEventBus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) ->
                event.enqueueWork(() -> net.minecraft.client.gui.screens.MenuScreens.register(
                        ConsoleBlocks.EVENT_CONSOLE_MENU.get(), EventConsoleScreen::new)));
        *///?}
        //? if >=26.4 {
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterHudLayersEvent event) -> event.registerAboveAll(
                Identifier.fromNamespaceAndPath(NeroEventsCommon.MOD_ID, "event_hud"), g -> EventHud.render(g)));
        //?} else if >=1.20.5 {
        /*modEventBus.addListener((RegisterGuiLayersEvent event) -> event.registerAboveAll(
                Identifier.fromNamespaceAndPath(NeroEventsCommon.MOD_ID, "event_hud"), (g, delta) -> EventHud.render(g)));
        *///?} else {
        /*modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterGuiOverlaysEvent event) ->
                event.registerAboveAll(Identifier.fromNamespaceAndPath(NeroEventsCommon.MOD_ID, "event_hud"),
                        (gui, graphics, delta, width, height) -> EventHud.render(graphics)));
        *///?}
        modEventBus.addListener((RegisterKeyMappingsEvent event) -> {
            event.register(EventsClient.DISMISS_HUD);
            event.register(EventsClient.OPEN_HUD_SETTINGS);
        });
        //? if >=26.1 {
        modEventBus.addListener((RegisterColorHandlersEvent.BlockTintSources event) ->
                event.register(List.of(ConsoleTint.INSTANCE), ConsoleBlocks.EVENT_CONSOLE.get()));
        //?} else {
        /*modEventBus.addListener((RegisterColorHandlersEvent.Block event) ->
                event.register(ConsoleTint.INSTANCE, ConsoleBlocks.EVENT_CONSOLE.get()));
        *///?}
        //? if >=1.20.5 {
        modContainer.registerExtensionPoint(IConfigScreenFactory.class,
                (IConfigScreenFactory) (container, parent) -> new EventHudConfigScreen(parent));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> {
            EventsClient.tick();
            GalleryCaptureHarness.tick();
        });
        //?} else {
        /*modContainer.registerExtensionPoint(net.neoforged.neoforge.client.ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new net.neoforged.neoforge.client.ConfigScreenHandler.ConfigScreenFactory(
                        (minecraft, parent) -> new EventHudConfigScreen(parent)));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.TickEvent.ClientTickEvent event) -> {
            if (event.phase == net.neoforged.neoforge.event.TickEvent.Phase.END) {
                EventsClient.tick();
                GalleryCaptureHarness.tick();
            }
        });
        *///?}
        // The payload effects (trails, impact flash, pod beacon) and the client-only /nsevgallery and /nsevrender.
        EventFxClient.install();
        NeoForge.EVENT_BUS.addListener((RegisterClientCommandsEvent event) -> {
            GalleryCaptureHarness.registerClientCommands(event.getDispatcher());
            RenderBudgetCommand.register(event.getDispatcher());
        });
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            StormClient.reset();
            EventFxClient.reset();
            RenderBudget.reset();
            EventNetwork.clearClientCaches();
        });
    }

    //? if >=26.4 {
    // 26.4 keeps renderers, menu screens and particle providers in client registries.
    private static void onRegisterClient(net.neoforged.neoforge.registries.RegisterEvent event) {
        event.register(net.minecraft.client.core.registries.ClientRegistries.ENTITY_RENDERER, helper ->
                PayloadEntityRenderers.registerAll(new PayloadEntityRenderers.Sink() {
                    @Override
                    public <E extends Entity> void register(EntityType<? extends E> type,
                            EntityRendererProvider<E> provider) {
                        helper.register(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type),
                                provider);
                    }
                }));
        event.register(net.minecraft.client.core.registries.ClientRegistries.BLOCK_ENTITY_RENDERER, helper -> {
            blockEntityRenderer(helper, WarBlocks.WAR_BEACON_BLOCK_ENTITY.get(), ctx -> new WarBeaconRenderer());
            blockEntityRenderer(helper, CorePayloadBlockEntities.DISTRESS_BEACON.get(),
                    ctx -> new DistressBeaconRenderer());
            blockEntityRenderer(helper, ConsoleBlocks.EVENT_CONSOLE_BLOCK_ENTITY.get(),
                    ctx -> new EventConsoleRenderer());
        });
        event.register(net.minecraft.client.core.registries.ClientRegistries.MENU_SCREEN, helper ->
                menuScreen(helper, ConsoleBlocks.EVENT_CONSOLE_MENU.get(), EventConsoleScreen::new));
        event.register(net.minecraft.client.core.registries.ClientRegistries.PARTICLE_PROVIDER, helper -> {
            for (StormVariant variant : StormVariant.values()) {
                helper.register(net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(
                        StormParticles.forVariant(variant).get()),
                        net.minecraft.client.particle.ParticleResources.instantiateSpriteParticleRegistration(
                                StormParticles.forVariant(variant).get(),
                                sprites -> StormParticle.provider(variant).apply(sprites)));
            }
            for (EventParticles.Kind kind : EventParticles.Kind.values()) {
                helper.register(net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(
                        EventParticles.forKind(kind).get()),
                        net.minecraft.client.particle.ParticleResources.instantiateSpriteParticleRegistration(
                                EventParticles.forKind(kind).get(),
                                sprites -> EventParticle.provider(kind).apply(sprites)));
            }
        });
    }

    private static <T extends net.minecraft.world.level.block.entity.BlockEntity,
            S extends net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState>
            void blockEntityRenderer(net.neoforged.neoforge.registries.RegisterEvent.RegisterHelper<
                    net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider<?, ?>> helper,
                    net.minecraft.world.level.block.entity.BlockEntityType<? extends T> type,
                    net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider<T, S> provider) {
        helper.register(net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type), provider);
    }

    private static <M extends net.minecraft.world.inventory.AbstractContainerMenu,
            U extends net.minecraft.client.gui.screens.Screen & net.minecraft.client.gui.screens.inventory.MenuAccess<M>>
            void menuScreen(net.neoforged.neoforge.registries.RegisterEvent.RegisterHelper<
                    net.minecraft.client.gui.screens.MenuScreens.ScreenConstructor<?, ?>> helper,
                    net.minecraft.world.inventory.MenuType<M> type,
                    net.minecraft.client.gui.screens.MenuScreens.ScreenConstructor<M, U> constructor) {
        helper.register(net.minecraft.core.registries.BuiltInRegistries.MENU.getKey(type), constructor);
    }
    //?} else {
    /*private static void onRegisterEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        PayloadEntityRenderers.registerAll(new PayloadEntityRenderers.Sink() {
            @Override
            public <E extends Entity> void register(EntityType<? extends E> type, EntityRendererProvider<E> provider) {
                event.registerEntityRenderer(type, provider);
            }
        });
        event.registerBlockEntityRenderer(WarBlocks.WAR_BEACON_BLOCK_ENTITY.get(), ctx -> new WarBeaconRenderer());
        event.registerBlockEntityRenderer(CorePayloadBlockEntities.DISTRESS_BEACON.get(),
                ctx -> new DistressBeaconRenderer());
        event.registerBlockEntityRenderer(ConsoleBlocks.EVENT_CONSOLE_BLOCK_ENTITY.get(),
                ctx -> new EventConsoleRenderer());
    }

    private static void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        for (StormVariant variant : StormVariant.values()) {
            event.registerSpriteSet(StormParticles.forVariant(variant).get(),
                    sprites -> StormParticle.provider(variant).apply(sprites));
        }
        for (EventParticles.Kind kind : EventParticles.Kind.values()) {
            event.registerSpriteSet(EventParticles.forKind(kind).get(), sprites -> EventParticle.provider(kind).apply(sprites));
        }
    }
    *///?}
}
