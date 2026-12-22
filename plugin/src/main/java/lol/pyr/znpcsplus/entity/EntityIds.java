package lol.pyr.znpcsplus.entity;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import lol.pyr.znpcsplus.reflection.Reflections;

import java.util.function.IntSupplier;

/**
 * Takes entity ids from the server's own counter, so that they can't collide with real entities.
 */
public final class EntityIds {
    private static IntSupplier source = EntityIds::reserveFromServer;

    private EntityIds() {
        throw new UnsupportedOperationException();
    }

    public static int reserve() {
        return source.getAsInt();
    }

    // Unit tests run without a server
    static void setSource(IntSupplier source) {
        EntityIds.source = source;
    }

    private static int reserveFromServer() {
        ServerVersion version = PacketEvents.getAPI().getServerManager().getVersion();
        if (version.isNewerThanOrEquals(ServerVersion.V_26_2)) return Reflections.ATOMIC_ENTITY_ID_FIELD_26_2.get().incrementAndGet();
        if (version.isNewerThanOrEquals(ServerVersion.V_1_14)) return Reflections.ATOMIC_ENTITY_ID_FIELD.get().incrementAndGet();
        int id = Reflections.ENTITY_ID_MODIFIER.get();
        Reflections.ENTITY_ID_MODIFIER.set(id + 1);
        return id;
    }
}
