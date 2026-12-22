package lol.pyr.znpcsplus.interaction;

/**
 * How far away an npc can be clicked from. Clicks are sent by the client, and a modified one can click anything it knows of.
 */
public final class ClickRange {
    // The server itself accepts clicks on real entities from up to 6 blocks
    private static final double REACH = 6;
    private static final double PLAYER_HEIGHT = 2;

    private ClickRange() {
        throw new UnsupportedOperationException();
    }

    /**
     * Generous on purpose: the exact hitbox depends on the client version, and refusing a real click is worse than
     * accepting one from two blocks too far.
     *
     * @param extraHeight how much taller than a player the npc is
     * @param scale the scale attribute of the npc
     * @param size the size of slimes and phantoms, in blocks
     * @param hologramHeight the height of the hologram above the npc
     * @return the largest allowed distance between the eyes of the player and the feet of the npc
     */
    public static double limit(double extraHeight, double scale, double size, double hologramHeight) {
        double height = (PLAYER_HEIGHT + Math.max(0, extraHeight)) * Math.max(1, scale) + Math.max(0, size);
        return REACH + 2 * height + Math.max(0, hologramHeight);
    }
}
