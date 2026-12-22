package lol.pyr.znpcsplus.storage;
import lol.pyr.znpcsplus.npc.NpcEntryImpl;

import java.util.Collection;

public interface NpcStorage {
    /**
     * Reads every npc. A single unreadable npc is logged, skipped and remembered, see {@link #isUnreadable(String)}.
     *
     * @throws StorageException if the storage as a whole can't be read
     */
    Collection<NpcEntryImpl> loadNpcs() throws StorageException;

    /**
     * @return false if at least one npc couldn't be saved, the stored version of that npc is left as it was
     */
    boolean saveNpcs(Collection<NpcEntryImpl> npcs);

    boolean deleteNpc(NpcEntryImpl npc);

    /**
     * @return true if the storage holds an npc with this id that couldn't be read, so the id can't be used for another npc
     */
    default boolean isUnreadable(String id) {
        return false;
    }

    default void close() {

    }
}
