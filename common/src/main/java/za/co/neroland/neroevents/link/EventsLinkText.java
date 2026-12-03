package za.co.neroland.neroevents.link;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.resources.Identifier;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.neroevents.client.HistorySentences;

/**
 * The English text the link module sends: event titles, place names, timing phrases, history sentences and
 * notification copy. A dedicated server has no client language, so the bundled {@code en_us.json} files are read
 * from the classpath (NeroEvents' own, and the owning mod's for a dimension or a title in another namespace) once
 * and cached.
 *
 * <p>Every input is an event's own public data (a translation key, a dimension id, a count or a duration): no method
 * here can receive a player, a player id, a name or a position, so none can reach a notification. Pure apart from
 * the classpath read; unit-tested.
 */
public final class EventsLinkText {

    /** NeroEvents' own phrase keys (shipped in {@code tools/lang/link.en_us.json}). */
    static final String KEY_TITLE = "link.neroevents.title";
    static final String KEY_STARTS_MIN = "link.neroevents.time.starts_in_min";
    static final String KEY_STARTS_S = "link.neroevents.time.starts_in_s";
    static final String KEY_LEFT_MIN = "link.neroevents.time.left_min";
    static final String KEY_LEFT_S = "link.neroevents.time.left_s";
    static final String KEY_HEADLINE = "link.neroevents.schedule.headline";
    static final String KEY_HEADLINE_NEXT = "link.neroevents.schedule.headline_next";
    static final String KEY_HEADLINE_QUIET = "link.neroevents.schedule.quiet";
    static final String KEY_LINE = "link.neroevents.schedule.line";
    static final String KEY_PUSH_STARTED = "link.neroevents.push.started";
    static final String KEY_PUSH_CALLED_OFF = "link.neroevents.push.called_off";
    static final String KEY_PUSH_REWARDED = "link.neroevents.push.rewarded";

    /** Longest title or place sent. */
    static final int MAX_NAME = 80;
    /** Longest sentence sent. */
    static final int MAX_TEXT = 240;

    private static final Pattern FORMAT = Pattern.compile("%(?:(\\d+)\\$)?s");
    private static final Map<String, Map<String, String>> LANG = new ConcurrentHashMap<>();

    private EventsLinkText() {
    }

    // --- lookups ----------------------------------------------------------------------------------

    /** The English text of {@code key}, looked up in NeroEvents' file and then the key's own mod, or empty. */
    static @Nullable String lookup(@Nullable String key) {
        if (key == null || key.isEmpty()) {
            return null;
        }
        String own = lang("neroevents").get(key);
        if (own != null) {
            return own;
        }
        String namespace = namespaceOf(key);
        return namespace == null ? null : lang(namespace).get(key);
    }

    /** {@code key} with its {@code %s} / {@code %1$s} arguments filled in; the key's fallback when unknown. */
    static String format(String key, String fallback, Object... args) {
        String template = lookup(key);
        return fill(template == null ? fallback : template, args);
    }

    /** Fills {@code %s} and {@code %n$s} placeholders with the arguments' text (never throws). */
    static String fill(String template, Object... args) {
        if (template == null) {
            return "";
        }
        Matcher m = FORMAT.matcher(template);
        StringBuilder out = new StringBuilder(template.length() + 16);
        int next = 0;
        int last = 0;
        while (m.find()) {
            out.append(template, last, m.start());
            int index = m.group(1) != null ? parseIndex(m.group(1)) - 1 : next++;
            out.append(index >= 0 && index < args.length && args[index] != null ? String.valueOf(args[index]) : "");
            last = m.end();
        }
        out.append(template.substring(last));
        return out.toString().replace("%%", "%");
    }

    private static int parseIndex(String digits) {
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** The mod namespace a key names ({@code event.nerospace.x.title} → {@code nerospace}), or null. */
    static @Nullable String namespaceOf(String key) {
        String[] parts = key.split("\\.");
        if (parts.length < 2) {
            return null;
        }
        String candidate = parts[1];
        return candidate.matches("[a-z0-9_.-]{1,64}") ? candidate : null;
    }

    // --- names -------------------------------------------------------------------------------------

    /** "Cindara", "the Overworld": the dimension's own name, NeroEvents' name for it, or its path title-cased. */
    public static String place(@Nullable Identifier dimension) {
        if (dimension == null) {
            return "";
        }
        String path = dimension.getPath().replace('/', '.');
        String own = lang(dimension.getNamespace()).get("dimension." + dimension.getNamespace() + "." + path);
        if (own == null) {
            own = lookup("dimension." + dimension.getNamespace() + "." + path);
        }
        if (own == null) {
            own = lookup("dimension.neroevents." + dimension.getNamespace() + "." + path);
        }
        return clip(own != null ? own : titleCase(dimension.getPath()), MAX_NAME);
    }

    /** An event's own name ("Meteor Shower"), from its definition's title key, else its definition path. */
    public static String eventName(@Nullable String titleKey, @Nullable Identifier definition) {
        String text = lookup(titleKey);
        if (text == null || text.isBlank()) {
            text = definition == null ? "Event" : titleCase(definition.getPath());
        }
        return clip(text, MAX_NAME);
    }

    /** "Meteor Shower on Cindara". */
    public static String title(@Nullable String titleKey, @Nullable Identifier definition,
            @Nullable Identifier dimension) {
        return clip(format(KEY_TITLE, "%1$s on %2$s", eventName(titleKey, definition), place(dimension)), MAX_NAME);
    }

    /** The definition's what-to-do line in English, or empty. */
    public static String whatToDo(@Nullable String key) {
        String text = lookup(key);
        return text == null ? "" : clip(text, MAX_TEXT);
    }

    /** "Starts in 4 min." / "Starts in 40 s." */
    public static String startsIn(long ticks) {
        long seconds = seconds(ticks);
        return seconds < 60L ? format(KEY_STARTS_S, "Starts in %s s.", seconds)
                : format(KEY_STARTS_MIN, "Starts in %s min.", (seconds + 59L) / 60L);
    }

    /** "8 min left" / "40 s left". */
    public static String timeLeft(long ticks) {
        long seconds = seconds(ticks);
        return seconds < 60L ? format(KEY_LEFT_S, "%s s left", seconds)
                : format(KEY_LEFT_MIN, "%s min left", (seconds + 59L) / 60L);
    }

    static long seconds(long ticks) {
        return Math.max(0L, (ticks + 19L) / 20L);
    }

    /** "Meteor Shower on Cindara — 8 min left". */
    static String line(String title, String timing) {
        return clip(format(KEY_LINE, "%1$s — %2$s", title, timing), MAX_TEXT);
    }

    /** The schedule headline: "2 live · 1 coming up · next in 4 min", or "Nothing is happening right now". */
    static String headline(int live, int coming, long nextTicks) {
        if (live <= 0 && coming <= 0) {
            return format(KEY_HEADLINE_QUIET, "Nothing is happening right now");
        }
        if (coming > 0 && nextTicks >= 0L) {
            return format(KEY_HEADLINE_NEXT, "%1$s live · %2$s coming up · next in %3$s min", live, coming,
                    Math.max(1L, (seconds(nextTicks) + 59L) / 60L));
        }
        return format(KEY_HEADLINE, "%1$s live · %2$s coming up", live, coming);
    }

    /** A history sentence tree rendered in English. */
    static String render(HistorySentences.Sentence sentence) {
        return clip(renderTree(sentence, 0), MAX_TEXT);
    }

    private static String renderTree(Object part, int depth) {
        if (depth > 6) {
            return "";
        }
        if (part instanceof HistorySentences.Sentence s) {
            List<Object> args = s.args();
            Object[] filled = new Object[args.size()];
            for (int i = 0; i < filled.length; i++) {
                filled[i] = renderTree(args.get(i), depth + 1);
            }
            String template = lookup(s.key());
            return fill(template == null ? "" : template, filled);
        }
        if (part instanceof HistorySentences.Place p) {
            return place(p.dimension());
        }
        if (part instanceof HistorySentences.Title t) {
            String text = lookup(t.key());
            return text == null ? "" : text;
        }
        return part == null ? "" : String.valueOf(part);
    }

    // --- notification copy -----------------------------------------------------------------------

    static String pushSoon(long ticks) {
        return startsIn(ticks);
    }

    static String pushStarted() {
        return format(KEY_PUSH_STARTED, "Started now.");
    }

    static String pushCalledOff() {
        return format(KEY_PUSH_CALLED_OFF, "Called off.");
    }

    static String pushRewarded() {
        return format(KEY_PUSH_REWARDED, "Over. You earned a reward.");
    }

    // --- helpers -----------------------------------------------------------------------------------

    static String titleCase(String path) {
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

    /** Trims, drops control and format characters, and cuts at {@code max} characters. */
    static String clip(@Nullable String text, int max) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(Math.min(text.length(), max + 8));
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int type = Character.getType(c);
            if (type != Character.CONTROL && type != Character.FORMAT) {
                sb.append(c);
            }
        }
        String out = sb.toString().trim();
        return out.length() <= max ? out : out.substring(0, max);
    }

    private static Map<String, String> lang(String namespace) {
        if (namespace == null || !namespace.matches("[a-z0-9_.-]{1,64}")) {
            return Map.of();
        }
        return LANG.computeIfAbsent(namespace, EventsLinkText::load);
    }

    private static Map<String, String> load(String namespace) {
        String path = "/assets/" + namespace + "/lang/en_us.json";
        try (InputStream in = EventsLinkText.class.getResourceAsStream(path)) {
            if (in == null) {
                return Map.of();
            }
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                JsonElement root = JsonParser.parseReader(reader);
                if (!root.isJsonObject()) {
                    return Map.of();
                }
                Map<String, String> out = new HashMap<>();
                JsonObject obj = root.getAsJsonObject();
                for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
                    if (e.getValue().isJsonPrimitive()) {
                        out.put(e.getKey(), e.getValue().getAsString());
                    }
                }
                return Map.copyOf(out);
            }
        } catch (IOException | RuntimeException e) {
            return Map.of();
        }
    }
}
