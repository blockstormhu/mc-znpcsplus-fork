package lol.pyr.znpcsplus.npc;
import lol.pyr.znpcsplus.entity.TestServer;
import lol.pyr.znpcsplus.storage.NpcStorage;
import lol.pyr.znpcsplus.storage.StorageException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class NpcRegistryTest {
    @TempDir Path folder;
    private TestServer server;
    private MemoryStorage storage;
    private NpcRegistryImpl registry;

    @BeforeEach
    void setUp() {
        server = new TestServer(folder);
        storage = new MemoryStorage();
        registry = new NpcRegistryImpl(server.config, storage, server.packetFactory, server.scheduler, server.properties, server.text);
    }

    @Test
    void aTakenIdIsRefusedAndTheFirstNpcStays() {
        NpcEntryImpl first = server.npc("shop");
        registry.register(first);
        assertThrows(IllegalArgumentException.class, () -> registry.register(server.npc("shop")));
        assertSame(first, registry.getById("shop"));
        assertSame(first, registry.getByUuid(first.getNpc().getUuid()));
        assertEquals(1, registry.getAll().size());
    }

    @Test
    void anImportSkipsTakenIdsAndKeepsTheRest() {
        NpcEntryImpl first = server.npc("shop");
        registry.register(first);
        assertEquals(1, registry.registerAll(Arrays.asList(server.npc("shop"), server.npc("guide"))).size());
        assertSame(first, registry.getById("shop"));
        assertNotNull(registry.getById("guide"));
    }

    @Test
    void nothingIsSavedUntilTheNpcsWereLoaded() {
        storage.broken = true;
        assertThrows(StorageException.class, registry::reload);
        registry.register(server.npc("new"));
        assertFalse(registry.trySave());
        assertTrue(storage.npcs.isEmpty());
    }

    @Test
    void aFailedReloadChangesNothing() {
        registry.reload();
        NpcEntryImpl entry = server.npc("shop");
        registry.register(entry);
        storage.broken = true;
        assertThrows(StorageException.class, registry::reload);
        assertSame(entry, registry.getById("shop"));
    }

    @Test
    void npcsOfOtherPluginsStayAfterAReload() {
        NpcEntryImpl temporary = server.npc("plugin_npc");
        temporary.setSave(false);
        registry.register(temporary);
        NpcEntryImpl unsaved = server.npc("unsaved");
        registry.register(unsaved);
        storage.npcs.put("stored", server.npc("stored"));
        registry.reload();
        assertSame(temporary, registry.getById("plugin_npc"));
        assertNull(registry.getById("unsaved"));
        assertNotNull(registry.getById("stored"));
    }

    @Test
    void aNewIdIsSavedBeforeTheOldOneIsDeleted() {
        registry.reload();
        registry.register(server.npc("old"));
        registry.save();
        storage.log.clear();
        assertTrue(registry.switchIds("old", "New"));
        assertEquals(Arrays.asList("save new", "delete old"), storage.log);
        assertNull(registry.getById("old"));
        NpcEntryImpl entry = registry.getById("new");
        assertSame(entry, registry.getByUuid(entry.getNpc().getUuid()));
    }

    @Test
    void anNpcKeepsItsIdWhenTheNewOneCantBeSaved() {
        registry.reload();
        NpcEntryImpl entry = server.npc("old");
        registry.register(entry);
        storage.full = true;
        assertFalse(registry.switchIds("old", "new"));
        assertSame(entry, registry.getById("old"));
        assertNull(registry.getById("new"));
    }

    @Test
    void theIdOfAnUnreadableNpcCantBeUsed() {
        storage.unreadable.add("broken");
        assertThrows(IllegalArgumentException.class, () -> registry.register(server.npc("broken")));
        assertThrows(IllegalArgumentException.class, () -> registry.create("broken", TestServer.addWorld("w"), server.types.getByName("player"), server.npc("x").getNpc().getLocation()));
    }

    @Test
    void theIdOfAStoredNpcThatWasSkippedCantBeUsed() {
        NpcEntryImpl temporary = server.npc("shop");
        temporary.setSave(false);
        registry.register(temporary);
        storage.npcs.put("shop", server.npc("shop"));
        registry.reload();
        registry.delete("shop");
        assertEquals(1, storage.npcs.size());
        assertThrows(IllegalArgumentException.class, () -> registry.register(server.npc("shop")));
        registry.reload();
        assertNotNull(registry.getById("shop"));
    }

    @Test
    void changingAnIdToATakenOneChangesNothing() {
        registry.reload();
        registry.register(server.npc("a"));
        registry.register(server.npc("b"));
        assertFalse(registry.switchIds("a", "b"));
        assertFalse(registry.switchIds("missing", "c"));
        assertNotNull(registry.getById("a"));
        assertNotNull(registry.getById("b"));
    }

    @Test
    void clicksAreLookedUpWhileNpcsChange() throws Exception {
        AtomicBoolean stop = new AtomicBoolean();
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());
        Thread clicks = new Thread(() -> {
            try {
                while (!stop.get()) registry.getByEntityId(-1);
            } catch (Throwable throwable) {
                errors.add(throwable);
            }
        });
        clicks.start();
        for (int i = 0; i < 500; i++) {
            NpcEntryImpl entry = server.npc("npc" + i);
            entry.getNpc().getHologram().addTextLine("line");
            registry.register(entry);
            entry.getNpc().getHologram().addTextLine("another");
            if (i % 2 == 0) registry.delete("npc" + i);
        }
        stop.set(true);
        clicks.join();
        assertEquals(Collections.emptyList(), errors);
    }

    private static class MemoryStorage implements NpcStorage {
        final Map<String, NpcEntryImpl> npcs = new LinkedHashMap<>();
        final List<String> log = new ArrayList<>();
        final Set<String> unreadable = new HashSet<>();
        boolean broken, full;

        @Override
        public Collection<NpcEntryImpl> loadNpcs() {
            if (broken) throw new StorageException("test");
            return new ArrayList<>(npcs.values());
        }

        @Override
        public boolean saveNpcs(Collection<NpcEntryImpl> entries) {
            if (full) return false;
            for (NpcEntryImpl entry : entries) {
                npcs.put(entry.getId(), entry);
                log.add("save " + entry.getId());
            }
            return true;
        }

        @Override
        public boolean deleteNpc(NpcEntryImpl npc) {
            npcs.remove(npc.getId());
            log.add("delete " + npc.getId());
            return true;
        }

        @Override
        public boolean isUnreadable(String id) {
            return unreadable.contains(id);
        }
    }
}
