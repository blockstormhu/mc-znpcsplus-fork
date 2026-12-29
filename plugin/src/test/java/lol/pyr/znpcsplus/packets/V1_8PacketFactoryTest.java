package lol.pyr.znpcsplus.packets;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import lol.pyr.znpcsplus.entity.PacketEntity;
import lol.pyr.znpcsplus.entity.TestServer;
import lol.pyr.znpcsplus.hologram.HologramItem;
import lol.pyr.znpcsplus.util.NpcLocation;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class V1_8PacketFactoryTest {
    @TempDir
    Path folder;

    /** Without a velocity packetevents writes -1 for 1.9 to 1.16, and an item hologram flies away. */
    @Test
    @SuppressWarnings("unchecked")
    void anItemIsSpawnedStandingStill() {
        TestServer server = new TestServer(folder);
        List<PacketWrapper<?>> sent = new ArrayList<>();
        V1_8PacketFactory factory = new V1_8PacketFactory(server.scheduler, (PacketEventsAPI<Plugin>) PacketEvents.getAPI(), server.properties, server.text, server.config) {
            @Override
            protected void sendPacket(Player player, PacketWrapper<?> packet) {
                sent.add(packet);
            }
        };
        NpcLocation location = new NpcLocation(0, 64, 0, 0, 0);
        HologramItem line = new HologramItem(null, server.properties, factory, location, null);
        factory.spawnEntity(null, new PacketEntity(factory, line, null, EntityTypes.ITEM, location), line);
        assertEquals(Optional.of(new Vector3d()), ((WrapperPlayServerSpawnEntity) sent.get(0)).getVelocity());
    }
}
