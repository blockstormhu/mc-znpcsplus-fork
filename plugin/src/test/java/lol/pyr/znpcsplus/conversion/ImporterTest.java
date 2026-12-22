package lol.pyr.znpcsplus.conversion;
import lol.pyr.znpcsplus.api.entity.EntityProperty;
import lol.pyr.znpcsplus.api.skin.SkinDescriptor;
import lol.pyr.znpcsplus.conversion.citizens.CitizensImporter;
import lol.pyr.znpcsplus.conversion.fancynpcs.FancyNpcsImporter;
import lol.pyr.znpcsplus.conversion.znpcs.ZNpcImporter;
import lol.pyr.znpcsplus.entity.TestServer;
import lol.pyr.znpcsplus.npc.NpcEntryImpl;
import lol.pyr.znpcsplus.npc.NpcRegistryImpl;
import lol.pyr.znpcsplus.storage.yaml.YamlStorage;
import lol.pyr.znpcsplus.util.LookType;
import lol.pyr.znpcsplus.util.NamedColor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ImporterTest {
    @TempDir Path folder;
    private TestServer server;
    private NpcRegistryImpl registry;

    @BeforeEach
    void setUp() {
        server = new TestServer(folder);
        registry = new NpcRegistryImpl(server.config, new YamlStorage(server.serializer, folder.resolve("data").toFile()), server.packetFactory, server.scheduler, server.properties, server.text);
    }

    @Test
    void znpcsAreImportedWithoutAConversationsFile() throws IOException {
        File file = write("data.json", "[{'id':1,'npcType':'PLAYER','location':{'world':'world','x':1,'y':2,'z':3,'yaw':0,'pitch':0},'glowName':'DARK_RED',"
                + "'hologramLines':['&aTop','Bottom'],'npcToggleValues':{'look':false,'mirror':false,'glow':true}},"
                + "{'id':2,'npcType':'NOT_A_MOB','location':{'world':'world'}},"
                + "{'id':4,'npcType':'ZOMBIE','location':{'world':'world','x':'abc'}},"
                + "{'id':3,'npcType':'ZOMBIE','location':{'world':'world'},'npcToggleValues':{'look':true}}]");
        List<NpcEntryImpl> npcs = new ArrayList<>(new ZNpcImporter(server.config, null, server.scheduler, server.packetFactory, server.text, server.types, server.properties, server.skins, file, null).importData());
        assertEquals(2, npcs.size());
        NpcEntryImpl first = npcs.get(0);
        assertEquals("1", first.getId());
        assertEquals(NamedColor.DARK_RED, first.getNpc().getProperty(glow()));
        assertEquals(LookType.FIXED, first.getNpc().getProperty(server.properties.getByName("look", LookType.class)));
        assertFalse(first.getNpc().hasProperty(server.properties.getByName("skin", SkinDescriptor.class)));
        assertEquals(LookType.CLOSEST_PLAYER, npcs.get(1).getNpc().getProperty(server.properties.getByName("look", LookType.class)));
    }

    @Test
    void fancyNpcsKeepTheirColorCooldownAndName() throws IOException {
        String npc = "    name: Shop\n    location: {world: world, x: 1, y: 2, z: 3}\n    glowing: true\n    glowingColor: dark_aqua\n"
                + "    interactionCooldown: 2.5\n    playerCommands: [shop]\n    skin: {identifier: Notch}\n";
        File file = write("npcs.yml", "npcs:\n  0b0c2b1e-6a1f-4a35-8f0f-111111111111:\n" + npc + "  0b0c2b1e-6a1f-4a35-8f0f-222222222222:\n" + npc + "  not-a-uuid:\n" + npc);
        List<NpcEntryImpl> npcs = new ArrayList<>(new FancyNpcsImporter(server.config, null, server.scheduler, server.packetFactory, server.text, server.types, server.properties, server.skins, file, registry).importData());
        assertEquals(2, npcs.size());
        assertEquals("shop", npcs.get(0).getId());
        assertEquals("shop_", npcs.get(1).getId());
        assertEquals(NamedColor.DARK_AQUA, npcs.get(0).getNpc().getProperty(glow()));
        assertEquals(2500, npcs.get(0).getNpc().getActions().get(0).getCooldown());
        assertFalse(npcs.get(0).getNpc().hasProperty(server.properties.getByName("skin", SkinDescriptor.class)));
    }

    @Test
    void citizensOfUnloadedWorldsAreImported() throws IOException {
        File file = write("saves.yml", "npc:\n  '0':\n    name: Guard\n    traits:\n      type: VILLAGER\n      location: {worldid: 0b0c2b1e-6a1f-4a35-8f0f-111111111111, world: castle, x: 1, y: 2, z: 3}\n"
                + "      commandtrait: {commands: {'0': {command: shop, player: true, hand: RIGHT, cooldown: 3}}}\n"
                + "  '1':\n    name: Lost\n    traits:\n      type: PLAYER\n");
        List<NpcEntryImpl> npcs = new ArrayList<>(new CitizensImporter(server.config, null, server.scheduler, server.packetFactory, server.text, server.types, server.properties, server.skins, file, registry).importData());
        assertEquals(2, npcs.size());
        assertEquals(3000, npcs.get(0).getNpc().getActions().get(0).getCooldown());
        assertEquals("castle", npcs.get(0).getNpc().getWorldName());
        assertEquals("world", npcs.get(1).getNpc().getWorldName());
    }

    @Test
    void dyeColorsBecomeChatColors() {
        assertEquals(NamedColor.GOLD, ImportUtil.parseGlowColor("ORANGE"));
        assertEquals(NamedColor.RED, ImportUtil.parseGlowColor("red"));
        assertEquals(NamedColor.WHITE, ImportUtil.parseGlowColor("nope"));
        assertEquals(NamedColor.WHITE, ImportUtil.parseGlowColor(null));
    }

    private EntityProperty<NamedColor> glow() {
        return server.properties.getByName("glow", NamedColor.class);
    }

    private File write(String name, String text) throws IOException {
        Path file = folder.resolve(name);
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
        return file.toFile();
    }
}
