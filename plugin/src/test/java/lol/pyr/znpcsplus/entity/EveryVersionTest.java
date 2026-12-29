package lol.pyr.znpcsplus.entity;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import lol.pyr.znpcsplus.hologram.HologramItem;
import lol.pyr.znpcsplus.util.NpcLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class EveryVersionTest {
    @TempDir
    Path folder;

    static Stream<ServerVersion> versions() {
        return Arrays.stream(ServerVersion.values()).filter(version -> version != ServerVersion.ERROR && version.isNewerThanOrEquals(ServerVersion.V_1_8));
    }

    @AfterEach
    void backToTheUsualVersion() {
        TestServer.version = ServerVersion.V_1_8_8;
    }

    @ParameterizedTest
    @MethodSource("versions")
    void propertiesAndTypesRegister(ServerVersion version) {
        TestServer.version = version;
        TestServer server = new TestServer(folder);
        assertNotNull(server.types.getByName("horse"));
        assertEquals(version.isOlderThan(ServerVersion.V_1_21_5), server.properties.getByName("is_saddled") != null, "horses wear a saddle item since 1.21.5");
    }

    /** Where a dropped item keeps its item stack (no real one here: packetevents needs a server for it), and the switch that keeps it from falling (since 1.10). */
    @ParameterizedTest
    @CsvSource({"V_1_8, 10, false", "V_1_8_8, 10, false", "V_1_9, 5, false", "V_1_9_4, 5, false", "V_1_10, 6, true", "V_1_12_2, 6, true",
            "V_1_13, 6, true", "V_1_13_2, 6, true", "V_1_14, 7, true", "V_1_16_5, 7, true", "V_1_17, 8, true", "V_1_21_4, 8, true", "V_26_1, 8, true"})
    void anItemHologramSendsItsItem(ServerVersion version, int index, boolean floats) {
        TestServer.version = version;
        TestServer server = new TestServer(folder);
        HologramItem line = new HologramItem(null, server.properties, server.packetFactory, new NpcLocation(0, 64, 0, 0, 0), null);
        PacketEntity entity = new PacketEntity(server.packetFactory, line, null, EntityTypes.ITEM, new NpcLocation(0, 64, 0, 0, 0));
        Map<Integer, EntityData<?>> sent = new HashMap<>();
        server.properties.getByName("holo_item").apply(null, entity, false, sent);
        assertNotNull(sent.get(index), "sent in " + sent.keySet());
        assertEquals(EntityDataTypes.ITEMSTACK, sent.get(index).getType());
        assertEquals(floats ? 2 : 1, sent.size(), "nothing else may be sent: " + sent.keySet());
        if (floats) assertEquals(true, sent.get(5).getValue());
    }
}
