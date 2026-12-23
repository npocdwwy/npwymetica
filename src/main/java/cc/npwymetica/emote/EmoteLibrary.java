package cc.npwymetica.emote;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Shared emote IDs and built-in emotes; client assets are loaded separately. */
public final class EmoteLibrary {
    public record Emote(String id, String name, String description) {}
    private static final List<Emote> BUILT_INS = List.of(
            new Emote("wave", "Wave", "Raise one arm and wave"),
            new Emote("cheer", "Cheer", "Raise both arms"),
            new Emote("heart", "Heart", "Bring both hands together to form a heart"),
            new Emote("bow", "Bow", "Short respectful bow"),
            new Emote("dance", "Dance", "A looping dance pose"),
            new Emote("point", "Point", "Point forward"),
            new Emote("sit", "Sit", "Sit down")
    );
    private static final Set<String> IDS = BUILT_INS.stream().map(Emote::id).collect(Collectors.toUnmodifiableSet());
    private EmoteLibrary() {}
    public static List<Emote> all() { return BUILT_INS; }
    public static boolean isValid(String id) {
        return id != null && (IDS.contains(id) || id.matches("custom_[a-z0-9_-]{1,57}"));
    }
}
