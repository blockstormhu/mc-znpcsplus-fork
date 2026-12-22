package lol.pyr.znpcsplus.conversion.citizens;
import lol.pyr.znpcsplus.config.ConfigManager;
import lol.pyr.znpcsplus.conversion.DataImporter;
import lol.pyr.znpcsplus.conversion.ImportUtil;
import lol.pyr.znpcsplus.conversion.citizens.model.CitizensTrait;
import lol.pyr.znpcsplus.conversion.citizens.model.CitizensTraitsRegistry;
import lol.pyr.znpcsplus.conversion.citizens.model.traits.TypeTrait;
import lol.pyr.znpcsplus.entity.EntityPropertyRegistryImpl;
import lol.pyr.znpcsplus.npc.NpcEntryImpl;
import lol.pyr.znpcsplus.npc.NpcImpl;
import lol.pyr.znpcsplus.npc.NpcRegistryImpl;
import lol.pyr.znpcsplus.npc.NpcTypeRegistryImpl;
import lol.pyr.znpcsplus.packets.PacketFactory;
import lol.pyr.znpcsplus.scheduling.TaskScheduler;
import lol.pyr.znpcsplus.skin.cache.MojangSkinCache;
import lol.pyr.znpcsplus.util.NpcLocation;
import net.kyori.adventure.platform.bukkit.BukkitAudiences;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

@SuppressWarnings("FieldCanBeLocal")
public class CitizensImporter implements DataImporter {
    private final static Logger logger = Logger.getLogger("ZNPCsPlus Citizens Importer");

    private final ConfigManager configManager;
    private final BukkitAudiences adventure;
    private final TaskScheduler scheduler;
    private final PacketFactory packetFactory;
    private final LegacyComponentSerializer textSerializer;
    private final NpcTypeRegistryImpl typeRegistry;
    private final EntityPropertyRegistryImpl propertyRegistry;
    private final MojangSkinCache skinCache;
    private final File dataFile;
    private final CitizensTraitsRegistry traitsRegistry;
    private final NpcRegistryImpl npcRegistry;

    public CitizensImporter(ConfigManager configManager, BukkitAudiences adventure,
                            TaskScheduler taskScheduler, PacketFactory packetFactory, LegacyComponentSerializer textSerializer,
                            NpcTypeRegistryImpl typeRegistry, EntityPropertyRegistryImpl propertyRegistry, MojangSkinCache skinCache,
                            File dataFile, NpcRegistryImpl npcRegistry) {
        this.configManager = configManager;
        this.adventure = adventure;
        this.scheduler = taskScheduler;
        this.packetFactory = packetFactory;
        this.textSerializer = textSerializer;
        this.typeRegistry = typeRegistry;
        this.propertyRegistry = propertyRegistry;
        this.skinCache = skinCache;
        this.dataFile = dataFile;
        this.traitsRegistry = new CitizensTraitsRegistry(propertyRegistry, skinCache, taskScheduler, textSerializer);
        this.npcRegistry = npcRegistry;
    }

    @Override
    public Collection<NpcEntryImpl> importData() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(dataFile);
        ConfigurationSection npcsSection = config.getConfigurationSection("npc");
        if (npcsSection == null) {
            return Collections.emptyList();
        }
        List<NpcEntryImpl> entries = new ArrayList<>();
        Set<String> usedIds = new HashSet<>();
        for (String key : npcsSection.getKeys(false)) {
            ConfigurationSection npcSection = npcsSection.getConfigurationSection(key);
            if (npcSection == null) continue;
            try {
                entries.add(convert(key, npcSection, usedIds));
            } catch (RuntimeException exception) {
                logger.log(Level.SEVERE, "Failed to import the npc " + key, exception);
            }
        }
        return entries;
    }

    private NpcEntryImpl convert(String key, ConfigurationSection npcSection, Set<String> usedIds) {
        String name = npcSection.getString("name", "Citizens NPC");
        UUID uuid = parseUuid(npcSection.getString("uuid"));
        if (uuid == null) uuid = UUID.randomUUID();
        String worldName = findWorld(npcSection.getString("traits.location.worldid"), npcSection.getString("traits.location.world"));
        NpcImpl npc = new NpcImpl(uuid, propertyRegistry, configManager, packetFactory, textSerializer, worldName, typeRegistry.getByName("armor_stand"), new NpcLocation(0, 0, 0, 0, 0));

        ConfigurationSection traits = npcSection.getConfigurationSection("traits");
        if (traits != null) {
            TypeTrait typeTrait = new TypeTrait(typeRegistry);
            npc = typeTrait.apply(npc, traits.getString("type"));
            npc.getType().applyDefaultProperties(npc);
            for (String traitName : traits.getKeys(false)) {
                Object trait = traits.get(traitName);
                CitizensTrait citizensTrait = traitsRegistry.getByName(traitName);
                if (citizensTrait != null) try {
                    npc = citizensTrait.apply(npc, trait);
                } catch (RuntimeException exception) {
                    logger.log(Level.WARNING, "The " + traitName + " trait of the npc " + key + " can't be imported", exception);
                }
            }
        }
        boolean nameVisible = Boolean.parseBoolean(npcSection.getString("metadata.name-visible", "true"));
        if (nameVisible) {
            npc.getHologram().addTextLineComponent(textSerializer.deserialize(name));
        }
        String id = ImportUtil.freeId(key, taken -> npcRegistry.getById(taken) != null || npcRegistry.isUnreadable(taken), usedIds);
        NpcEntryImpl entry = new NpcEntryImpl(id, npc);
        entry.enableEverything();
        return entry;
    }

    private static UUID parseUuid(String text) {
        try {
            return text == null ? null : UUID.fromString(text);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    // https://github.com/CitizensDev/CitizensAPI/commit/daa9421fc5ae18389c7b041cb55ee6860883a702
    private static String findWorld(String id, String name) {
        UUID uuid = parseUuid(id);
        World world = uuid == null ? null : Bukkit.getWorld(uuid);
        if (world == null && id != null) world = Bukkit.getWorld(id);
        if (world != null) return world.getName();
        // The world isn't loaded, the npc shows up once it is
        if (name != null) return name;
        return Bukkit.getWorlds().get(0).getName();
    }

    @Override
    public boolean isValid() {
        return dataFile.isFile();
    }
}
