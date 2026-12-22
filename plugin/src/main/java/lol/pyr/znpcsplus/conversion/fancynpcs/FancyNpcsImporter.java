package lol.pyr.znpcsplus.conversion.fancynpcs;
import lol.pyr.znpcsplus.api.interaction.InteractionType;
import lol.pyr.znpcsplus.api.skin.SkinDescriptor;
import lol.pyr.znpcsplus.config.ConfigManager;
import lol.pyr.znpcsplus.conversion.DataImporter;
import lol.pyr.znpcsplus.conversion.ImportUtil;
import lol.pyr.znpcsplus.entity.EntityPropertyImpl;
import lol.pyr.znpcsplus.entity.EntityPropertyRegistryImpl;
import lol.pyr.znpcsplus.interaction.consolecommand.ConsoleCommandAction;
import lol.pyr.znpcsplus.interaction.message.MessageAction;
import lol.pyr.znpcsplus.interaction.playercommand.PlayerCommandAction;
import lol.pyr.znpcsplus.npc.*;
import lol.pyr.znpcsplus.packets.PacketFactory;
import lol.pyr.znpcsplus.scheduling.TaskScheduler;
import lol.pyr.znpcsplus.skin.SkinImpl;
import lol.pyr.znpcsplus.skin.cache.MojangSkinCache;
import lol.pyr.znpcsplus.skin.descriptor.MirrorDescriptor;
import lol.pyr.znpcsplus.skin.descriptor.PrefetchedDescriptor;
import lol.pyr.znpcsplus.util.LookType;
import lol.pyr.znpcsplus.util.NamedColor;
import lol.pyr.znpcsplus.util.NpcLocation;
import net.kyori.adventure.platform.bukkit.BukkitAudiences;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.*;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class FancyNpcsImporter implements DataImporter {
    private final static Logger logger = Logger.getLogger("ZNPCsPlus FancyNpcs Importer");

    private final ConfigManager configManager;
    private final BukkitAudiences adventure;
    private final TaskScheduler scheduler;
    private final PacketFactory packetFactory;
    private final LegacyComponentSerializer textSerializer;
    private final NpcTypeRegistryImpl typeRegistry;
    private final EntityPropertyRegistryImpl propertyRegistry;
    private final MojangSkinCache skinCache;
    private final File dataFile;
    private final NpcRegistryImpl npcRegistry;

    public FancyNpcsImporter(ConfigManager configManager, BukkitAudiences adventure,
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
        this.npcRegistry = npcRegistry;
    }

    @Override
    public Collection<NpcEntryImpl> importData() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(dataFile);
        ConfigurationSection npcsSection = config.getConfigurationSection("npcs");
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
        String name = npcSection.getString("name", "FancyNPC");
        UUID uuid = UUID.fromString(key);
        String world = npcSection.getString("location.world");
        if (world == null) {
            world = Bukkit.getWorlds().get(0).getName();
        }
        NpcLocation location = new NpcLocation(
                npcSection.getDouble("location.x"),
                npcSection.getDouble("location.y"),
                npcSection.getDouble("location.z"),
                (float) npcSection.getDouble("location.yaw"),
                (float) npcSection.getDouble("location.pitch")
        );
        String typeString = npcSection.getString("type", "player");
        NpcTypeImpl type = typeRegistry.getByName(typeString);
        if (type == null) {
            type = typeRegistry.getByName("player");
        }
        NpcImpl npc = new NpcImpl(uuid, propertyRegistry, configManager, packetFactory, textSerializer, world, type, location);
        npc.getType().applyDefaultProperties(npc);

        npc.getHologram().addTextLineComponent(textSerializer.deserialize(name));
        boolean glowing = npcSection.getBoolean("glowing", false);
        if (glowing) {
            NamedColor color = ImportUtil.parseGlowColor(npcSection.getString("glowingColor"));
            EntityPropertyImpl<NamedColor> property = propertyRegistry.getByName("glow", NamedColor.class);
            npc.setProperty(property, color);
        }
        if (npcSection.getBoolean("turnToPlayer", false)) {
            EntityPropertyImpl<LookType> property = propertyRegistry.getByName("look", LookType.class);
            npc.setProperty(property, LookType.CLOSEST_PLAYER);
        }
        if (npcSection.isConfigurationSection("skin")) {
            ConfigurationSection skinSection = npcSection.getConfigurationSection("skin");
            String texture = skinSection.getString("value");
            String signature = skinSection.getString("signature");
            // Newer versions only store the name or url of the skin
            if (texture != null && signature != null) npc.setProperty(propertyRegistry.getByName("skin", SkinDescriptor.class), new PrefetchedDescriptor(new SkinImpl(texture, signature)));
        }
        if (npcSection.isConfigurationSection("equipment")) {
            ConfigurationSection equipmentSection = npcSection.getConfigurationSection("equipment");
            for (String slot : equipmentSection.getKeys(false)) {
                ItemStack item = equipmentSection.getItemStack(slot);
                String property = getEquipmentPropertyName(slot);
                if (item != null && property != null) {
                    npc.setItemProperty(propertyRegistry.getByName(property), item);
                }
            }
        }
        if (npcSection.getBoolean("mirrorSkin") || npcSection.getBoolean("skin.mirrorSkin")) {
            npc.setProperty(propertyRegistry.getByName("skin", SkinDescriptor.class), new MirrorDescriptor(skinCache));
        }
        long cooldown = (long) (npcSection.getDouble("interactionCooldown", 0) * 1000); // Stored in seconds
        if (npcSection.isConfigurationSection("actions")) logger.warning("The actions of the npc " + name + " use the format of newer FancyNpcs versions, they have to be added by hand.");
        List<String> playerCommands = npcSection.getStringList("playerCommands");
        if (!playerCommands.isEmpty()) {
            for (String command : playerCommands) {
                npc.addAction(new PlayerCommandAction(scheduler, command, InteractionType.ANY_CLICK, cooldown, 0));
            }
        }
        String serverCommand = npcSection.getString("serverCommand");
        if (serverCommand != null) {
            npc.addAction(new ConsoleCommandAction(scheduler, serverCommand, InteractionType.ANY_CLICK, cooldown, 0));
        }
        List<String> messages = npcSection.getStringList("messages");
        if (!messages.isEmpty()) {
            for (String message : messages) {
                npc.addAction(new MessageAction(adventure, textSerializer, message, InteractionType.ANY_CLICK, cooldown, 0));
            }
        }
        String id = ImportUtil.freeId(name, taken -> npcRegistry.getById(taken) != null || npcRegistry.isUnreadable(taken), usedIds);
        NpcEntryImpl entry = new NpcEntryImpl(id, npc);
        entry.enableEverything();
        return entry;
    }

    private String getEquipmentPropertyName(String slot) {
        switch (slot) {
            case "MAINHAND":
                return "hand";
            case "OFFHAND":
                return "offhand";
            case "FEET":
                return "boots";
            case "LEGS":
                return "leggings";
            case "CHEST":
                return "chestplate";
            case "HEAD":
                return "helmet";
            default:
                return null;
        }
    }

    @Override
    public boolean isValid() {
        return dataFile.isFile();
    }
}
