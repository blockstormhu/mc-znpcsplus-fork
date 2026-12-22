package lol.pyr.znpcsplus.serialization;
import lol.pyr.znpcsplus.api.npc.NpcEntry;
import lol.pyr.znpcsplus.api.serialization.NpcSerializer;
import lol.pyr.znpcsplus.config.ConfigManager;
import lol.pyr.znpcsplus.entity.EntityPropertyRegistryImpl;
import lol.pyr.znpcsplus.hologram.HologramImpl;
import lol.pyr.znpcsplus.interaction.ActionRegistryImpl;
import lol.pyr.znpcsplus.npc.NpcEntryImpl;
import lol.pyr.znpcsplus.npc.NpcImpl;
import lol.pyr.znpcsplus.npc.NpcTypeImpl;
import lol.pyr.znpcsplus.npc.NpcTypeRegistryImpl;
import lol.pyr.znpcsplus.packets.PacketFactory;
import lol.pyr.znpcsplus.util.NpcLocation;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.UUID;

public class YamlSerializer implements NpcSerializer<YamlConfiguration> {
    private final PacketFactory packetFactory;
    private final ConfigManager configManager;
    private final ActionRegistryImpl actionRegistry;
    private final NpcTypeRegistryImpl typeRegistry;
    private final EntityPropertyRegistryImpl propertyRegistry;
    private final LegacyComponentSerializer textSerializer;

    public YamlSerializer(PacketFactory packetFactory, ConfigManager configManager, ActionRegistryImpl actionRegistry, NpcTypeRegistryImpl typeRegistry, EntityPropertyRegistryImpl propertyRegistry, LegacyComponentSerializer textSerializer) {
        this.packetFactory = packetFactory;
        this.configManager = configManager;
        this.actionRegistry = actionRegistry;
        this.typeRegistry = typeRegistry;
        this.propertyRegistry = propertyRegistry;
        this.textSerializer = textSerializer;
    }

    @Override
    public YamlConfiguration serialize(NpcEntry entry) {
        YamlConfiguration config = new YamlConfiguration();
        config.set("id", entry.getId());
        config.set("is-processed", entry.isProcessed());
        config.set("allow-commands", entry.isAllowCommandModification());
        config.set("save", entry.isSave());

        NpcImpl npc = (NpcImpl) entry.getNpc();
        config.set("enabled", npc.isEnabled());
        config.set("uuid", npc.getUuid().toString());
        config.set("world", npc.getWorldName());
        config.set("location", serializeLocation(npc.getLocation()));
        config.set("type", npc.getType().getName());

        NpcFields.writeProperties(propertyRegistry, npc, entry.getId()).forEach((name, value) -> config.set("properties." + name, value));

        HologramImpl hologram = npc.getHologram();
        if (hologram.getOffset() != 0.0) config.set("hologram.offset", hologram.getOffset());
        if (hologram.getRefreshDelay() != -1) config.set("hologram.refresh-delay", hologram.getRefreshDelay());
        config.set("hologram.lines", hologram.serializeLines());
        config.set("actions", NpcFields.writeActions(actionRegistry, npc));

        return config;
    }

    @Override
    public NpcEntry deserialize(YamlConfiguration config) {
        String id = config.getString("id");
        UUID uuid = config.contains("uuid") ? UUID.fromString(config.getString("uuid")) : UUID.randomUUID();
        NpcTypeImpl type = typeRegistry.getByName(String.valueOf(config.getString("type")));
        if (type == null) throw new IllegalArgumentException("Unknown npc type " + config.getString("type"));
        if (!config.isString("world")) throw new IllegalArgumentException("The npc has no world");
        if (!config.isConfigurationSection("location")) throw new IllegalArgumentException("The npc has no location");
        NpcImpl npc = new NpcImpl(uuid, propertyRegistry, configManager, packetFactory, textSerializer, config.getString("world"),
                type, deserializeLocation(config.getConfigurationSection("location")));

        if (config.isBoolean("enabled")) npc.setEnabled(config.getBoolean("enabled"));

        ConfigurationSection properties = config.getConfigurationSection("properties");
        if (properties != null) {
            for (String key : properties.getKeys(false)) NpcFields.readProperty(propertyRegistry, npc, id, key, properties.getString(key));
        }
        HologramImpl hologram = npc.getHologram();
        hologram.setOffset(config.getDouble("hologram.offset", 0.0));
        hologram.setRefreshDelay(config.getLong("hologram.refresh-delay", -1));
        for (String line : config.getStringList("hologram.lines")) hologram.addLine(line);
        for (String s : config.getStringList("actions")) NpcFields.readAction(actionRegistry, npc, id, s);

        NpcEntryImpl entry = new NpcEntryImpl(id, npc);
        entry.setProcessed(config.getBoolean("is-processed"));
        entry.setAllowCommandModification(config.getBoolean("allow-commands"));
        entry.setSave(config.getBoolean("save", true));

        return entry;
    }

    public NpcLocation deserializeLocation(ConfigurationSection section) {
        return new NpcLocation(
                section.getDouble("x"),
                section.getDouble("y"),
                section.getDouble("z"),
                (float) section.getDouble("yaw"),
                (float) section.getDouble("pitch")
        );
    }

    public YamlConfiguration serializeLocation(NpcLocation location) {
        YamlConfiguration config = new YamlConfiguration();
        config.set("x", location.getX());
        config.set("y", location.getY());
        config.set("z", location.getZ());
        config.set("yaw", location.getYaw());
        config.set("pitch", location.getPitch());
        return config;
    }
}
