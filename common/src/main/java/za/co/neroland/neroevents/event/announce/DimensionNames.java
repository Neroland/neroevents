package za.co.neroland.neroevents.event.announce;

import java.util.Locale;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

import org.jetbrains.annotations.Nullable;

/**
 * A dimension as a player reads it: "the Overworld", "the Nether", "Cindara", never {@code minecraft:overworld}.
 *
 * <p>Server text is sent as {@code dimension.neroevents.<namespace>.<path>} with a fallback built from the
 * dimension's path ({@code nerospace:greenxertz} reads "Greenxertz", {@code mymod:deep/dark_caves} "Dark Caves"),
 * so every dimension, modded ones included, gets a friendly name even where no language file names it.
 */
public final class DimensionNames {

    private DimensionNames() {
    }

    /** The language key NeroEvents ships a dimension's name under. */
    public static String key(Identifier dimension) {
        return "dimension.neroevents." + dimension.getNamespace() + "." + dimension.getPath().replace('/', '.');
    }

    /** The friendly name made from the dimension's path alone: its last segment, words capitalised. */
    public static String fallback(@Nullable Identifier dimension) {
        if (dimension == null) {
            return "";
        }
        String path = dimension.getPath();
        String last = path.substring(path.lastIndexOf('/') + 1).replace('_', ' ');
        StringBuilder out = new StringBuilder();
        for (String word : last.split(" ")) {
            if (word.isEmpty()) {
                continue;
            }
            if (out.length() > 0) {
                out.append(' ');
            }
            out.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
        }
        return out.toString();
    }

    /** The dimension's name for chat: translated on the reader's side, the path-made name where none ships. */
    public static MutableComponent component(@Nullable Identifier dimension) {
        if (dimension == null) {
            return Component.empty();
        }
        return Component.translatableWithFallback(key(dimension), fallback(dimension));
    }
}
