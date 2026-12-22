package lol.pyr.znpcsplus.npc;

/**
 * Npc ids are used as file names by the yaml storage, so an id must never be able to point to another folder.
 */
public final class NpcIds {
    public static final int MAX_LENGTH = 128;
    private static final String FORBIDDEN = "/\\:*?\"<>|";

    private NpcIds() {
        throw new UnsupportedOperationException();
    }

    /**
     * @return true if a new npc may get this id, it can be used as a file name on every operating system
     */
    public static boolean isValid(String id) {
        if (id == null || id.isEmpty() || id.length() > MAX_LENGTH) return false;
        if (id.startsWith(".") || id.endsWith(".")) return false;
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (Character.isISOControl(c) || FORBIDDEN.indexOf(c) != -1) return false;
        }
        return true;
    }

    /**
     * Looser than {@link #isValid(String)}, because npcs from older versions can have ids that are no longer handed out.
     *
     * @return true if a file named after the id stays inside the data folder
     */
    public static boolean isInsideFolder(String id) {
        return id != null && !id.isEmpty() && id.indexOf('/') == -1 && id.indexOf('\\') == -1 && id.indexOf('\0') == -1;
    }
}
