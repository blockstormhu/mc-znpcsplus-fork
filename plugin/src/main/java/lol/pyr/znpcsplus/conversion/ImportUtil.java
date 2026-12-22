package lol.pyr.znpcsplus.conversion;
import lol.pyr.znpcsplus.npc.NpcIds;
import lol.pyr.znpcsplus.util.NamedColor;

import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

public final class ImportUtil {
    private ImportUtil() {
        throw new UnsupportedOperationException();
    }

    /**
     * @param name a chat color ("dark_red") or a dye color ("LIGHT_BLUE"), in any case
     * @return white if there is no such color
     */
    public static NamedColor parseGlowColor(String name) {
        if (name == null) return NamedColor.WHITE;
        String upper = name.trim().toUpperCase(Locale.ROOT);
        switch (upper) { // Dye colors that are not chat colors
            case "ORANGE": return NamedColor.GOLD;
            case "MAGENTA":
            case "PINK": return NamedColor.LIGHT_PURPLE;
            case "LIGHT_BLUE": return NamedColor.AQUA;
            case "LIME": return NamedColor.GREEN;
            case "SILVER":
            case "LIGHT_GRAY": return NamedColor.GRAY;
            case "CYAN": return NamedColor.DARK_AQUA;
            case "PURPLE": return NamedColor.DARK_PURPLE;
        }
        try {
            return NamedColor.valueOf(upper);
        } catch (IllegalArgumentException exception) {
            return NamedColor.WHITE;
        }
    }

    /**
     * @param used the ids that were already given out in this import, the new one is added
     * @return the id without characters that ids can't have, and with underscores added until it is free
     */
    public static String freeId(String id, Predicate<String> isTaken, Set<String> used) {
        String result = NpcIds.fromText(id);
        while (isTaken.test(result) || used.contains(result)) result += "_";
        used.add(result);
        return result;
    }
}
