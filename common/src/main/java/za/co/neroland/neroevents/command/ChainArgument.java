package za.co.neroland.neroevents.command;

import java.util.Optional;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import net.minecraft.commands.CommandSourceStack;
//? if <26.4 {
/*import net.minecraft.commands.SharedSuggestionProvider;
*///?}
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import za.co.neroland.neroevents.event.EventDefinitions;
import za.co.neroland.neroevents.event.chain.ChainDefinition;

/** The {@code <chain>} argument: an identifier with suggestions over loaded story ids only. */
final class ChainArgument {

    static final String NAME = "chain";

    static final SuggestionProvider<CommandSourceStack> SUGGEST = (ctx, builder) -> {
        if (ctx.getSource().getServer() == null) {
            return builder.buildFuture();
        }
        //? if >=26.4 {
        return net.minecraft.commands.suggestions.SuggestionContext.suggestResource(
                EventDefinitions.chainsForServer(ctx.getSource().getServer()).keySet(), builder);
        //?} else {
        /*return SharedSuggestionProvider.suggestResource(
                EventDefinitions.chainsForServer(ctx.getSource().getServer()).keySet(), builder);
        *///?}
    };

    private ChainArgument() {
    }

    //? if >=26.4 {
    static com.mojang.brigadier.arguments.ArgumentType<Identifier> type() {
    //?} else {
    /*static IdentifierArgument type() {
    *///?}
        return IdentifierArgument.id();
    }

    /** The story named by the argument, or empty after telling the invoker it is unknown. */
    static Optional<ChainDefinition> resolve(CommandContext<CommandSourceStack> ctx) {
        Identifier id = IdentifierArgument.getId(ctx, NAME);
        ChainDefinition chain = EventDefinitions.chainsForServer(ctx.getSource().getServer()).get(id);
        if (chain == null) {
            ctx.getSource().sendFailure(Component.translatable("command.neroevents.chain.unknown", id.toString()));
            return Optional.empty();
        }
        return Optional.of(chain);
    }
}
