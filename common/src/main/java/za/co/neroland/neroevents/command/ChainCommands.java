package za.co.neroland.neroevents.command;

import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

import za.co.neroland.neroevents.event.EventEngine;
import za.co.neroland.neroevents.event.EventScheduler.RuleCheck;
import za.co.neroland.neroevents.event.announce.DimensionNames;
import za.co.neroland.neroevents.event.chain.ChainDefinition;
import za.co.neroland.neroevents.event.chain.ChainDefinition.Branch;
import za.co.neroland.neroevents.event.chain.ChainDefinition.Step;
import za.co.neroland.neroevents.event.chain.ChainMachine;
import za.co.neroland.neroevents.event.chain.ChainView;

/** {@code /neroevents chain ...}: the operator's view of stories. */
final class ChainCommands {

    private ChainCommands() {
    }

    static int list(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        EventEngine engine = EventEngine.get(source.getServer());
        Map<Identifier, ChainDefinition> chains = new TreeMap<>(engine.chainDefinitions());
        reply(source, chains.isEmpty() ? Component.translatable("command.neroevents.chain.list.empty")
                : Component.translatable("command.neroevents.chain.list.header", chains.size()));
        for (ChainDefinition chain : chains.values()) {
            Optional<RuleCheck> failed = engine.explainChain(chain).stream().filter(check -> !check.passed()).findFirst();
            reply(source, Component.translatable("command.neroevents.chain.list.row", chain.id().toString(),
                    Component.translatable(chain.display().title()), chain.steps().size(), chain.weight(),
                    failed.isEmpty() ? Component.translatable("command.neroevents.list.eligible")
                            : Component.translatable("command.neroevents.list.ineligible", failed.get().rule())));
        }
        for (ChainView story : engine.stories()) {
            reply(source, statusRow(story));
        }
        return chains.size();
    }

    /** One running story in one line. */
    static Component statusRow(ChainView story) {
        return Component.translatable(story.instanceId() == null ? "command.neroevents.chain.waiting"
                : "command.neroevents.chain.running", Component.translatable(story.titleKey()), story.chapter(),
                Component.translatable(story.chapterKey()), seconds(story.ticksToNext()));
    }

    static int preview(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        Optional<ChainDefinition> found = ChainArgument.resolve(ctx);
        if (found.isEmpty()) {
            return 0;
        }
        ChainDefinition chain = found.get();
        EventEngine engine = EventEngine.get(source.getServer());
        reply(source, Component.translatable("command.neroevents.chain.preview.header",
                Component.translatable(chain.display().title()), Component.translatable(chain.display().summary())));
        reply(source, Component.translatable(chain.destructive() ? "command.neroevents.chain.preview.destructive"
                : "command.neroevents.chain.preview.harmless", chain.chainBudget()));
        for (Step step : chain.steps()) {
            reply(source, Component.translatable("command.neroevents.chain.preview.step", step.id(),
                    Component.translatable(engine.chapterKey(step)),
                    step.events().stream().map(Identifier::toString).collect(Collectors.joining(", "))));
            for (Branch branch : step.branches()) {
                reply(source, Component.translatable("command.neroevents.chain.preview.branch", branch.minScore(),
                        branch.maxScore(), branch.outcomes().isEmpty() ? "*" : String.join("/", branch.outcomes()),
                        branch.next()));
            }
            if (step.ending()) {
                reply(source, Component.translatable("command.neroevents.chain.preview.ending",
                        ChainMachine.endingIndex(chain, step.id())));
            }
        }
        for (RuleCheck check : engine.explainChain(chain)) {
            if (!check.passed()) {
                reply(source, Component.translatable("command.neroevents.chain.preview.blocked", check.rule()));
            }
        }
        return 1;
    }

    static int start(CommandContext<CommandSourceStack> ctx, boolean hasDimension, boolean hasAnchor)
            throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        Optional<ChainDefinition> found = ChainArgument.resolve(ctx);
        if (found.isEmpty()) {
            return 0;
        }
        Identifier dimension;
        if (hasDimension) {
            dimension = DimensionArgument.getDimension(ctx, "dimension").dimension().identifier();
        } else {
            dimension = source.getEntity() != null ? source.getLevel().dimension().identifier()
                    : Level.OVERWORLD.identifier();
        }
        BlockPos anchor = hasAnchor ? BlockPosArgument.getBlockPos(ctx, "anchor") : null;
        ChainDefinition chain = found.get();
        Optional<String> refused = EventEngine.get(source.getServer()).startChain(chain, dimension, anchor);
        if (refused.isPresent()) {
            source.sendFailure(Component.translatable("command.neroevents.start.refused", chain.id().toString(),
                    refused.get(), ""));
            return 0;
        }
        reply(source, Component.translatable("command.neroevents.chain.started",
                Component.translatable(chain.display().title()), DimensionNames.component(dimension)));
        return 1;
    }

    static int stop(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        Optional<ChainDefinition> found = ChainArgument.resolve(ctx);
        if (found.isEmpty()) {
            return 0;
        }
        Component title = Component.translatable(found.get().display().title());
        if (!EventEngine.get(source.getServer()).stopChain(found.get().id())) {
            source.sendFailure(Component.translatable("command.neroevents.chain.not_running", title));
            return 0;
        }
        reply(source, Component.translatable("command.neroevents.chain.stopped", title));
        return 1;
    }

    private static long seconds(long ticks) {
        return (ticks + 19L) / 20L;
    }

    private static void reply(CommandSourceStack source, Component message) {
        source.sendSuccess(() -> message, false);
    }
}
