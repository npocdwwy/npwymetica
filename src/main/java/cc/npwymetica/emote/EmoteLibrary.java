package cc.npwymetica.emote;

import java.util.List;
import java.util.Set;

/** Built-in emotes. IDs are intentionally allow-listed for server validation. */
public final class EmoteLibrary {
    public record Emote(String id, String name, String description) {}
    private static final List<Emote> EMOTES = List.of(
            new Emote("wave", "Wave", "Raise one arm and wave"),
            new Emote("cheer", "Cheer", "Raise both arms"),
            new Emote("bow", "Bow", "Short respectful bow"),
            new Emote("dance", "Dance", "A looping dance pose"),
            new Emote("point", "Point", "Point forward"),
            new Emote("sit", "Sit", "Sit down")
    );
    private static final Set<String> IDS = EMOTES.stream().map(Emote::id).collect(java.util.stream.Collectors.toUnmodifiableSet());
    private EmoteLibrary() {}
    public static List<Emote> all() { return EMOTES; }
    public static boolean isValid(String id) { return id != null && IDS.contains(id); }
}
