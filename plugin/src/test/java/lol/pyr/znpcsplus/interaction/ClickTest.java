package lol.pyr.znpcsplus.interaction;
import lol.pyr.znpcsplus.entity.TestServer;
import lol.pyr.znpcsplus.npc.NpcImpl;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ClickTest {
    @TempDir Path folder;
    private NpcImpl npc;

    @BeforeEach
    void setUp() {
        npc = new TestServer(folder).npc("shop").getNpc(); // Stands at 1 64 1
    }

    @Test
    void aPlayerNextToTheNpcCanClickIt() {
        assertTrue(InteractionPacketListener.canClick(viewer("world", 5), npc, false));
    }

    @Test
    void anNpcThatIsHiddenFromThePlayerCantBeClicked() {
        assertFalse(InteractionPacketListener.canClick(TestServer.player(new Location(Bukkit.getWorld("world"), 1, 64, 2)), npc, false));
    }

    @Test
    void anNpcOfAnotherWorldCantBeClicked() {
        TestServer.addWorld("other");
        assertFalse(InteractionPacketListener.canClick(viewer("other", 1), npc, false));
    }

    @Test
    void anNpcThatIsFarAwayCantBeClicked() {
        assertFalse(InteractionPacketListener.canClick(viewer("world", 25), npc, false));
    }

    @Test
    void anNpcOnAVehicleCanBeClickedWhereverTheVehicleIsButNotWhenHidden() {
        assertTrue(InteractionPacketListener.canClick(viewer("world", 25), npc, true));
        assertFalse(InteractionPacketListener.canClick(TestServer.player(new Location(Bukkit.getWorld("world"), 1, 64, 2)), npc, true));
    }

    @Test
    void bigNpcsCanBeClickedFromFurtherAway() {
        assertEquals(10, ClickRange.limit(0, 1, 0, 0));
        assertTrue(ClickRange.limit(10.025, 1, 0, 0) > 25); // Giant
        assertTrue(ClickRange.limit(0, 4, 0, 0) > 20);
        assertTrue(ClickRange.limit(0, 4, 10, 0) > 80); // Scaled slime
        assertEquals(10, ClickRange.limit(-1.5, 0.1, 0, 0)); // Small npcs keep the normal range
    }

    private Player viewer(String world, double distance) {
        World bukkitWorld = Bukkit.getWorld(world);
        Player player = TestServer.player(new Location(bukkitWorld, 1, 64, 1 + distance));
        npc.show(player).join();
        return player;
    }
}
