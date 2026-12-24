package lol.pyr.znpcsplus.npc;
import lol.pyr.znpcsplus.entity.TestServer;
import lol.pyr.znpcsplus.util.Viewable;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;

class NpcImplTest {
    @TempDir Path folder;
    private TestServer server;
    private NpcImpl npc;
    private Player player;

    @BeforeEach
    void setUp() {
        server = new TestServer(folder);
        npc = server.npc("shop").getNpc();
        player = TestServer.player(new Location(Bukkit.getWorld("world"), 1, 64, 3));
    }

    @Test
    void passengersAreRemovedByIdNotByPosition() {
        npc.addPassenger(40);
        npc.addPassenger(41);
        npc.removePassenger(40);
        assertEquals(Collections.singletonList(41), npc.getPassengers());
    }

    @Test
    void theNpcRidesTheVehicleAndNotTheOtherWayAround() {
        npc.show(player).join();
        npc.setVehicleId(77);
        assertTrue(server.packets.contains("setPassengers 77 [" + npc.getPacketEntityId() + "]"), server.packets::toString);
    }

    @Test
    void aSittingNpcIsNotSentAgainToEveryoneWhenSomeoneNewSeesIt() {
        npc.getEntity().setVehicle(server.npc("seat").getNpc().getEntity());
        int seat = npc.getEntity().getVehicle().getEntityId();
        npc.show(player).join();
        server.packets.clear();
        npc.show(TestServer.player(player.getLocation())).join();
        assertEquals(1, server.packets.stream().filter(packet -> packet.startsWith("spawnPlayer " + seat + " ")).count(), server.packets::toString);
        assertTrue(server.packets.stream().noneMatch(packet -> packet.startsWith("destroyEntity " + seat + " ")), server.packets::toString);
    }

    @Test
    void showingASittingNpcIsOnlyDoneWhenItsSeatIsThereToo() throws Exception {
        npc.getEntity().setVehicle(server.npc("seat").getNpc().getEntity());
        int seat = npc.getEntity().getVehicle().getEntityId();
        CompletableFuture<Void> seatSpawn = new CompletableFuture<>();
        server.heldSpawns.put(seat, seatSpawn);

        CompletableFuture<Void> shown = npc.show(player);
        assertThrows(TimeoutException.class, () -> shown.get(1, TimeUnit.SECONDS));

        seatSpawn.complete(null);
        shown.get(10, TimeUnit.SECONDS);
        assertTrue(server.packets.contains("setPassengers " + seat + " [" + npc.getPacketEntityId() + "]"), server.packets::toString);
    }

    @Test
    void anNpcIsTrackedAgainAfterItWasDeletedAndShown() {
        npc.delete();
        server.npc("other").getNpc().show(player).join(); // Runs after the delete on the same thread
        assertFalse(Viewable.all().contains(npc));
        npc.show(player).join();
        assertTrue(Viewable.all().contains(npc));
    }

    @Test
    void aHologramLineKeepsItsPlaceAndColors() {
        npc.getHologram().addLine("first");
        npc.getHologram().addLine("third");
        npc.getHologram().insertLine(1, "§asecond");
        assertEquals(Arrays.asList("first", "&asecond", "third"), npc.getHologram().serializeLines());
    }
}
