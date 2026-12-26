package za.co.neroland.neroevents.forge;

import java.util.List;

import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.client.ConfigScreenHandler;
//? if >=1.20.5 {
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
//?}
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
//? if <26.4 {
/*import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
*///?}
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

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
 * Forge client-only setup: the payload entities' renderers, the war beacon's and the Event Console's block-entity
 * renderers, the console screen, tint and HUD settings screen (mod list config button), the event HUD and its
 * dismiss key, the storm particle providers and the disconnect reset of the client mirrors. Loaded only on the
 * physical client (the entry point gates on {@code Dist.CLIENT}), so client classes never reach a dedicated server.
 */
public final class ForgeClientSetup {

    private ForgeClientSetup() {
    }

    /** Forge 26.x: each event class owns a static {@code BUS}; the client-setup event lives on the mod bus group. */
    public static void init(FMLJavaModLoadingContext context) {
        //? if >=26.4 {
        FMLClientSetupEvent.getBus(context.getModBusGroup()).addListener(ForgeClientSetup::onClientSetup);
        // 26.4: renderers and particle providers are client registries with no Forge register event; the renderers are
        // added in client setup (onClientSetup).
        // Particle providers are read once, when vanilla builds its particle resources, so they go in as soon as
        // NeroEvents' particle types exist (after its own DeferredRegister, hence LOWEST) instead of at client setup.
        net.minecraftforge.registries.RegisterEvent.getBus(context.getModBusGroup()).addListener(
                net.minecraftforge.eventbus.api.listener.Priority.LOWEST, event -> {
                    if (event.getRegistryKey().equals(net.minecraft.core.registries.Registries.PARTICLE_TYPE)) {
                        registerParticles();
                    }
                });
        AddGuiOverlayLayersEvent.BUS.addListener(ForgeClientSetup::onAddGuiLayers);
        RegisterKeyMappingsEvent.BUS.addListener(event -> {
            event.register(EventsClient.DISMISS_HUD);
            event.register(EventsClient.OPEN_HUD_SETTINGS);
        });
        RegisterColorHandlersEvent.Block.BUS.addListener(ForgeClientSetup::onRegisterBlockColors);
        TickEvent.ClientTickEvent.Post.BUS.addListener(event -> clientTick());
        RegisterClientCommandsEvent.BUS.addListener(ForgeClientSetup::onRegisterClientCommands);
        ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(event -> loggedOut());
        //?} else if >=1.21.9 {
        /*FMLClientSetupEvent.getBus(context.getModBusGroup()).addListener(ForgeClientSetup::onClientSetup);
        EntityRenderersEvent.RegisterRenderers.BUS.addListener(ForgeClientSetup::onRegisterEntityRenderers);
        RegisterParticleProvidersEvent.BUS.addListener(ForgeClientSetup::onRegisterParticleProviders);
        AddGuiOverlayLayersEvent.BUS.addListener(ForgeClientSetup::onAddGuiLayers);
        RegisterKeyMappingsEvent.BUS.addListener(event -> {
            event.register(EventsClient.DISMISS_HUD);
            event.register(EventsClient.OPEN_HUD_SETTINGS);
        });
        RegisterColorHandlersEvent.Block.BUS.addListener(ForgeClientSetup::onRegisterBlockColors);
        TickEvent.ClientTickEvent.Post.BUS.addListener(event -> clientTick());
        RegisterClientCommandsEvent.BUS.addListener(ForgeClientSetup::onRegisterClientCommands);
        ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(event -> loggedOut());
        *///?} else if >=1.21.6 {
        /*// Forge 1.21.6 - 1.21.8: the mod-bus events are reached through the mod's bus group.
        var modBusGroup = context.getModBusGroup();
        FMLClientSetupEvent.getBus(modBusGroup).addListener(ForgeClientSetup::onClientSetup);
        EntityRenderersEvent.RegisterRenderers.getBus(modBusGroup).addListener(ForgeClientSetup::onRegisterEntityRenderers);
        RegisterParticleProvidersEvent.getBus(modBusGroup).addListener(ForgeClientSetup::onRegisterParticleProviders);
        AddGuiOverlayLayersEvent.getBus(modBusGroup).addListener(ForgeClientSetup::onAddGuiLayers);
        RegisterKeyMappingsEvent.getBus(modBusGroup).addListener(event -> {
            event.register(EventsClient.DISMISS_HUD);
            event.register(EventsClient.OPEN_HUD_SETTINGS);
        });
        RegisterColorHandlersEvent.Block.getBus(modBusGroup).addListener(ForgeClientSetup::onRegisterBlockColors);
        TickEvent.ClientTickEvent.Post.BUS.addListener(event -> clientTick());
        RegisterClientCommandsEvent.BUS.addListener(ForgeClientSetup::onRegisterClientCommands);
        ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(event -> loggedOut());
        *///?} else {
        /*// Forge before 1.21.6 (EventBus 6): mod-lifecycle events on the mod's own bus, game events on the shared
        // MinecraftForge bus, listeners typed by their parameter.
        net.minecraftforge.eventbus.api.IEventBus modBus = context.getModEventBus();
        modBus.addListener(ForgeClientSetup::onClientSetup);
        modBus.addListener(ForgeClientSetup::onRegisterEntityRenderers);
        modBus.addListener(ForgeClientSetup::onRegisterParticleProviders);
        registerHud(modBus);
        modBus.addListener((RegisterKeyMappingsEvent event) -> {
            event.register(EventsClient.DISMISS_HUD);
            event.register(EventsClient.OPEN_HUD_SETTINGS);
        });
        modBus.addListener(ForgeClientSetup::onRegisterBlockColors);
        registerClientTick();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(ForgeClientSetup::onRegisterClientCommands);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (ClientPlayerNetworkEvent.LoggingOut event) -> loggedOut());
        *///?}
        // The payload effects (trails, impact flash, pod beacon) and the client-only /nsevgallery and /nsevrender.
        EventFxClient.install();
        //? if >=1.20.5 {
        context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new EventHudConfigScreen(parent)));
        //?} else {
        /*net.minecraftforge.fml.ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new EventHudConfigScreen(parent)));
        *///?}
    }

    private static void clientTick() {
        EventsClient.tick();
        GalleryCaptureHarness.tick();
    }

    private static void loggedOut() {
        StormClient.reset();
        EventFxClient.reset();
        RenderBudget.reset();
        EventNetwork.clearClientCaches();
    }

    //? if >=1.20.5 && <1.21.6 {
    /*private static void registerHud(net.minecraftforge.eventbus.api.IEventBus modBus) {
        modBus.addListener(ForgeClientSetup::onAddGuiLayers);
    }

    private static void registerClientTick() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent.Post event) -> clientTick());
    }
    *///?} elif <1.20.5 {
    /*private static void registerHud(net.minecraftforge.eventbus.api.IEventBus modBus) {
        modBus.addListener((net.minecraftforge.client.event.RegisterGuiOverlaysEvent event) ->
                event.registerAboveAll("event_hud", (gui, graphics, delta, width, height) -> EventHud.render(graphics)));
    }

    private static void registerClientTick() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) {
                clientTick();
            }
        });
    }
    *///?}

    //? if >=1.20.5 {
    private static void onAddGuiLayers(AddGuiOverlayLayersEvent event) {
        event.getLayeredDraw().add(
                Identifier.fromNamespaceAndPath(NeroEventsCommon.MOD_ID, "event_hud"), (g, delta) -> EventHud.render(g));
    }
    //?}

    private static void onRegisterBlockColors(RegisterColorHandlersEvent.Block event) {
        //? if >=26.1 {
        event.register(List.of(ConsoleTint.INSTANCE), ConsoleBlocks.EVENT_CONSOLE.get());
        //?} else {
        /*event.register(ConsoleTint.INSTANCE, ConsoleBlocks.EVENT_CONSOLE.get());
        *///?}
    }

    private static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        GalleryCaptureHarness.registerClientCommands(event.getDispatcher());
        RenderBudgetCommand.register(event.getDispatcher());
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        //? if >=26.4 {
        event.enqueueWork(ForgeClientSetup::registerClientContent);
        //?} else {
        /*event.enqueueWork(() -> MenuScreens.register(ConsoleBlocks.EVENT_CONSOLE_MENU.get(), EventConsoleScreen::new));
        *///?}
    }

    //? if >=26.4 {
    // 26.4 keeps renderers, menu screens and particle providers in client registries.
    private static void registerClientContent() {
        PayloadEntityRenderers.registerAll(new PayloadEntityRenderers.Sink() {
            @Override
            public <E extends Entity> void register(EntityType<? extends E> type, EntityRendererProvider<E> provider) {
                registerClient(net.minecraft.client.core.registries.BuiltInClientRegistries.ENTITY_RENDERER,
                        net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type), provider);
            }
        });
        blockEntityRenderer(WarBlocks.WAR_BEACON_BLOCK_ENTITY.get(), ctx -> new WarBeaconRenderer());
        blockEntityRenderer(CorePayloadBlockEntities.DISTRESS_BEACON.get(),
                ctx -> new DistressBeaconRenderer());
        blockEntityRenderer(ConsoleBlocks.EVENT_CONSOLE_BLOCK_ENTITY.get(), ctx -> new EventConsoleRenderer());
        screen(ConsoleBlocks.EVENT_CONSOLE_MENU.get(), EventConsoleScreen::new);
    }

    private static void registerParticles() {
        for (StormVariant variant : StormVariant.values()) {
            spriteParticle(StormParticles.forVariant(variant).get(),
                    sprites -> StormParticle.provider(variant).apply(sprites));
        }
        for (EventParticles.Kind kind : EventParticles.Kind.values()) {
            spriteParticle(EventParticles.forKind(kind).get(), sprites -> EventParticle.provider(kind).apply(sprites));
        }
    }

    private static <T extends net.minecraft.world.level.block.entity.BlockEntity,
            S extends net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState>
            void blockEntityRenderer(net.minecraft.world.level.block.entity.BlockEntityType<? extends T> type,
                    net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider<T, S> provider) {
        registerClient(net.minecraft.client.core.registries.BuiltInClientRegistries.BLOCK_ENTITY_RENDERER,
                net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type), provider);
    }

    private static <M extends net.minecraft.world.inventory.AbstractContainerMenu,
            U extends net.minecraft.client.gui.screens.Screen & net.minecraft.client.gui.screens.inventory.MenuAccess<M>>
            void screen(net.minecraft.world.inventory.MenuType<? extends M> type,
                    net.minecraft.client.gui.screens.MenuScreens.ScreenConstructor<M, U> ctor) {
        registerClient(net.minecraft.client.core.registries.BuiltInClientRegistries.MENU_SCREEN,
                net.minecraft.core.registries.BuiltInRegistries.MENU.getKey(type), ctor);
    }

    // A sprite-backed particle provider. Vanilla's private ParticleResources.register(registry, type, registration)
    // adds the provider and the sprite set the particle texture reload fills; Forge 26.4 has no public route to it.
    @SuppressWarnings("unchecked")
    private static <T extends net.minecraft.core.particles.ParticleOptions> void spriteParticle(
            net.minecraft.core.particles.ParticleType<T> type,
            java.util.function.Function<net.minecraft.client.particle.SpriteSet,
                    ? extends net.minecraft.client.particle.ParticleProvider<T>> factory) {
        net.minecraft.client.particle.ParticleResources.SpriteParticleRegistration<T> registration = factory::apply;
        net.minecraft.core.MappedRegistry<net.minecraft.client.particle.ParticleProvider<?>> mapped =
                (net.minecraft.core.MappedRegistry<net.minecraft.client.particle.ParticleProvider<?>>)
                        net.minecraft.client.core.registries.BuiltInClientRegistries.PARTICLE_PROVIDER;
        synchronized (mapped) {
            mapped.unfreeze();
            try {
                java.lang.reflect.Method register = net.minecraft.client.particle.ParticleResources.class
                        .getDeclaredMethod("register", net.minecraft.core.WritableRegistry.class,
                        net.minecraft.core.particles.ParticleType.class,
                        net.minecraft.client.particle.ParticleResources.SpriteParticleRegistration.class);
                register.setAccessible(true);
                register.invoke(null, mapped, type, registration);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Could not register the particle provider "
                        + net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(type), e);
            } finally {
                mapped.freeze();
            }
        }
    }

    // 26.4 keeps screens/renderers in client registries. Forge 26.4 freezes them before mods load and fires no
    // register event for them, so each registry is opened just long enough to add this mod's entries.
    @SuppressWarnings("unchecked")
    private static <T> void registerClient(net.minecraft.core.Registry<T> registry,
            net.minecraft.resources.Identifier id, T value) {
        net.minecraft.core.MappedRegistry<T> mapped = (net.minecraft.core.MappedRegistry<T>) registry;
        synchronized (mapped) {
            mapped.unfreeze();
            try {
                net.minecraft.core.Registry.register(mapped, id, value);
            } finally {
                mapped.freeze();
            }
        }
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
