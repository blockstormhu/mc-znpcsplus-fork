package lol.pyr.znpcsplus.storage;
import lol.pyr.znpcsplus.api.interaction.InteractionType;
import lol.pyr.znpcsplus.entity.TestServer;
import lol.pyr.znpcsplus.interaction.consolecommand.ConsoleCommandAction;
import lol.pyr.znpcsplus.npc.NpcEntryImpl;
import lol.pyr.znpcsplus.npc.NpcImpl;
import lol.pyr.znpcsplus.storage.yaml.YamlStorage;
import lol.pyr.znpcsplus.util.NamedColor;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class YamlStorageTest {
    @TempDir Path folder;
    private TestServer server;
    private Path data;
    private YamlStorage storage;

    @BeforeEach
    void setUp() {
        server = new TestServer(folder);
        data = folder.resolve("data");
        storage = new YamlStorage(server.serializer, data.toFile());
    }

    @Test
    void anNpcComesBackAsItWas() {
        NpcEntryImpl entry = server.npc("shop");
        NpcImpl npc = entry.getNpc();
        npc.getHologram().addLine("&aShop");
        npc.setProperty(server.properties.getByName("glow", NamedColor.class), NamedColor.RED);
        npc.addAction(new ConsoleCommandAction(server.scheduler, "say hi; {player}", InteractionType.LEFT_CLICK, 5000, 20));
        assertTrue(storage.saveNpcs(Collections.singletonList(entry)));

        NpcImpl loaded = load().get("shop").getNpc();
        assertEquals(npc.getUuid(), loaded.getUuid());
        assertEquals(npc.getLocation(), loaded.getLocation());
        assertEquals(Collections.singletonList("&aShop"), loaded.getHologram().serializeLines());
        assertEquals(NamedColor.RED, loaded.getProperty(server.properties.getByName("glow", NamedColor.class)));
        ConsoleCommandAction action = (ConsoleCommandAction) loaded.getActions().get(0);
        assertEquals("say hi; {player}", action.getCommand());
        assertEquals(5000, action.getCooldown());
        assertEquals(20, action.getDelay());
    }

    @Test
    void whatThisServerCantReadIsKept() throws IOException {
        save("shop");
        String text = read("shop.yml").replace("actions: []", "actions:\n- other.plugin.Action;abc")
                + "properties:\n  from_the_future: '1'\n  player_knockback_sound_name: NOT_A_SOUND\n";
        write("shop.yml", text);
        NpcEntryImpl entry = load().get("shop");
        assertTrue(entry.getNpc().getActions().isEmpty());
        assertTrue(storage.saveNpcs(Collections.singletonList(entry)));
        String saved = read("shop.yml");
        assertTrue(saved.contains("other.plugin.Action;abc"), saved);
        assertTrue(saved.contains("from_the_future: '1'"), saved);
        assertTrue(saved.contains("NOT_A_SOUND"), saved);
    }

    @Test
    void anUnreadableNpcIsLeftAloneAndTheOthersAreLoaded() throws IOException {
        save("good");
        write("broken.yml", "id: broken\n  oops: [");
        write("newer.yml", read("good.yml").replace("id: good", "id: newer").replace("type: player", "type: dragonfly"));
        assertEquals(Collections.singleton("good"), load().keySet());
        assertTrue(storage.isUnreadable("broken"));
        assertTrue(storage.isUnreadable("Newer"));
        assertFalse(storage.isUnreadable("good"));
    }

    @Test
    void theFileNamedAfterTheIdWinsAndCopiesGetTheirOwnUuid() throws IOException {
        save("b");
        write("a.yml", read("b.yml").replace("world: world", "world: old"));
        write("c.yml", read("b.yml").replace("id: b", "id: c"));
        Map<String, NpcEntryImpl> npcs = load();
        assertEquals(new HashSet<>(Arrays.asList("b", "c")), npcs.keySet());
        assertEquals("world", npcs.get("b").getNpc().getWorldName());
        assertNotEquals(npcs.get("b").getNpc().getUuid(), npcs.get("c").getNpc().getUuid());
    }

    @Test
    void anUpperCaseCopyDoesNotReplaceTheCurrentFile() throws IOException {
        save("shop");
        write("Shop.yml", read("shop.yml").replace("world: world", "world: old"));
        Assumptions.assumeTrue(Files.list(data).count() == 2, "needs a case-sensitive file system");
        assertEquals("world", load().get("shop").getNpc().getWorldName());
    }

    @Test
    void aFileWithAnotherNameMovesToTheIdAndIsDeletedWithIt() throws IOException {
        save("shop");
        Files.move(data.resolve("shop.yml"), data.resolve("old name.yml"));
        assertTrue(storage.saveNpcs(load().values()));
        assertTrue(Files.exists(data.resolve("shop.yml")));
        assertFalse(Files.exists(data.resolve("old name.yml")));

        Files.move(data.resolve("shop.yml"), data.resolve("old name.yml"));
        assertTrue(storage.deleteNpc(load().get("shop")));
        assertTrue(load().isEmpty());
    }

    @Test
    void npcsInEachOthersFilesBothSurviveASave() throws IOException {
        save("a");
        save("b");
        String a = read("a.yml");
        write("a.yml", read("b.yml"));
        write("b.yml", a);
        assertTrue(storage.saveNpcs(load().values()));
        assertEquals(new HashSet<>(Arrays.asList("a", "b")), load().keySet());
        assertTrue(read("a.yml").contains("id: a"));

        a = read("a.yml");
        write("a.yml", read("b.yml"));
        write("b.yml", a);
        assertTrue(storage.deleteNpc(load().get("b")));
        assertEquals(Collections.singleton("a"), load().keySet());
    }

    @Test
    void theNameOfAFileWithAnotherNpcCantBeUsedAsAnId() throws IOException {
        save("shop");
        Files.move(data.resolve("shop.yml"), data.resolve("bank.yml"));
        NpcEntryImpl shop = load().get("shop");
        assertTrue(storage.isUnreadable("bank"));
        assertFalse(storage.isUnreadable("shop"));
        assertTrue(storage.saveNpcs(Collections.singletonList(shop)));
        load();
        assertFalse(storage.isUnreadable("bank"));
    }

    @Test
    void anIdCantLeaveTheFolder() throws IOException {
        Files.write(folder.resolve("victim.yml"), "keep: me".getBytes(StandardCharsets.UTF_8));
        NpcEntryImpl entry = server.npc("../victim");
        assertFalse(storage.saveNpcs(Collections.singletonList(entry)));
        assertFalse(storage.deleteNpc(entry));
        assertEquals("keep: me", new String(Files.readAllBytes(folder.resolve("victim.yml")), StandardCharsets.UTF_8));
    }

    @Test
    void savingLeavesNoTemporaryFiles() throws IOException {
        save("shop");
        save("shop");
        try (Stream<Path> files = Files.list(data)) {
            assertEquals(Collections.singletonList("shop.yml"), files.map(file -> file.getFileName().toString()).collect(Collectors.toList()));
        }
    }

    @Test
    void aMissingFolderIsAnError() throws IOException {
        Files.delete(data);
        assertThrows(StorageException.class, storage::loadNpcs);
    }

    private void save(String id) {
        assertTrue(storage.saveNpcs(Collections.singletonList(server.npc(id))));
    }

    private Map<String, NpcEntryImpl> load() {
        return storage.loadNpcs().stream().collect(Collectors.toMap(NpcEntryImpl::getId, entry -> entry));
    }

    private String read(String name) throws IOException {
        return new String(Files.readAllBytes(data.resolve(name)), StandardCharsets.UTF_8);
    }

    private void write(String name, String text) throws IOException {
        Files.write(data.resolve(name), text.getBytes(StandardCharsets.UTF_8));
    }
}
