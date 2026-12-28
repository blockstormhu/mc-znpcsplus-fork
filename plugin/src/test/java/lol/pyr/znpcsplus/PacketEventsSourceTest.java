package lol.pyr.znpcsplus;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.injector.ChannelInjector;
import com.github.retrooper.packetevents.manager.player.PlayerManager;
import com.github.retrooper.packetevents.manager.protocol.ProtocolManager;
import com.github.retrooper.packetevents.manager.server.ServerManager;
import com.github.retrooper.packetevents.netty.NettyManager;
import com.github.retrooper.packetevents.util.PEVersion;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The tests run like the small jar: packetevents has its own name, so it belongs to the packetevents plugin. */
class PacketEventsSourceTest {
    private final List<String> calls = new ArrayList<>();
    private PacketEventsAPI<?> before;

    @BeforeEach
    void remember() {
        before = PacketEvents.getAPI();
    }

    @AfterEach
    void putBack() {
        PacketEvents.setAPI(before);
    }

    @Test
    void thePacketeventsOfTheServerIsUsedAndLeftAlone() {
        ServerApi server = new ServerApi(true, false);
        PacketEvents.setAPI(server);

        PacketEventsAPI<Plugin> used = PacketEventsSource.load(null);
        assertSame(server, used);
        assertNull(PacketEventsSource.start(used));
        PacketEventsSource.stop(used);

        assertEquals(Collections.emptyList(), calls);
        assertTrue(server.getSettings().shouldCheckForUpdates());
        assertSame(server, PacketEvents.getAPI());
    }

    @Test
    void aPacketeventsThatDoesNotRunIsNoticed() {
        assertNotNull(PacketEventsSource.start(null));
        assertNotNull(PacketEventsSource.start(new ServerApi(false, false)));
        assertNotNull(PacketEventsSource.start(new ServerApi(true, true)));
    }

    @Test
    void aPacketeventsThatIsTooOldIsNamed() {
        ServerApi old = new ServerApi(true, false);
        old.version = new PEVersion(2, 13, 0);
        assertTrue(PacketEventsSource.start(old).contains("2.13.0"));
        old.version = PacketEventsSource.OLDEST;
        assertNull(PacketEventsSource.start(old));
    }

    private class ServerApi extends PacketEventsAPI<Plugin> {
        private final boolean initialized;
        private final boolean terminated;
        private PEVersion version = super.getVersion();

        ServerApi(boolean initialized, boolean terminated) {
            this.initialized = initialized;
            this.terminated = terminated;
        }

        @Override public PEVersion getVersion() { return version; }
        @Override public void load() { calls.add("load"); }
        @Override public boolean isLoaded() { return true; }
        @Override public void init() { calls.add("init"); }
        @Override public boolean isInitialized() { return initialized; }
        @Override public void terminate() { calls.add("terminate"); }
        @Override public boolean isTerminated() { return terminated; }
        @Override public Plugin getPlugin() { return null; }
        @Override public ServerManager getServerManager() { return null; }
        @Override public ProtocolManager getProtocolManager() { return null; }
        @Override public PlayerManager getPlayerManager() { return null; }
        @Override public NettyManager getNettyManager() { return null; }
        @Override public ChannelInjector getInjector() { return null; }
    }
}
