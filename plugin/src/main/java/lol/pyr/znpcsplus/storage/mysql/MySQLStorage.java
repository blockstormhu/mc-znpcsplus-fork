package lol.pyr.znpcsplus.storage.mysql;
import lol.pyr.znpcsplus.config.ConfigManager;
import lol.pyr.znpcsplus.entity.EntityPropertyRegistryImpl;
import lol.pyr.znpcsplus.interaction.ActionRegistryImpl;
import lol.pyr.znpcsplus.npc.NpcTypeRegistryImpl;
import lol.pyr.znpcsplus.packets.PacketFactory;
import lol.pyr.znpcsplus.storage.database.SqlStorage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Logger;

public class MySQLStorage extends SqlStorage {
    private final static Logger logger = Logger.getLogger("MySQLStorage");

    public MySQLStorage(PacketFactory packetFactory, ConfigManager configManager, ActionRegistryImpl actionRegistry, NpcTypeRegistryImpl typeRegistry, EntityPropertyRegistryImpl propertyRegistry, LegacyComponentSerializer textSerializer) {
        super(new MySQL(configManager.getConfig().databaseConfig().createConnectionURL("mysql"),
                        configManager.getConfig().databaseConfig().username(), configManager.getConfig().databaseConfig().password(), logger),
                logger, packetFactory, configManager, actionRegistry, typeRegistry, propertyRegistry, textSerializer);
    }

    @Override
    protected Map<String, String> tableColumns() {
        Map<String, String> columns = new LinkedHashMap<>();
        columns.put(TABLE_NPCS, "id VARCHAR(256) PRIMARY KEY, isProcessed BOOLEAN, allowCommands BOOLEAN, enabled BOOLEAN, " +
                "uuid VARCHAR(36), world VARCHAR(128), x DOUBLE, y DOUBLE, z DOUBLE, yaw DOUBLE, pitch DOUBLE, type VARCHAR(128), hologramOffset DOUBLE, hologramRefreshDelay BIGINT");
        columns.put(TABLE_NPCS_PROPERTIES, "npc_id VARCHAR(256), property VARCHAR(128), value TEXT, PRIMARY KEY (npc_id, property)");
        columns.put(TABLE_NPCS_HOLOGRAMS, "npc_id VARCHAR(256), line INT, text TEXT, PRIMARY KEY (npc_id, line)");
        columns.put(TABLE_NPCS_ACTIONS, "npc_id VARCHAR(256), action_id INT, action_data TEXT, PRIMARY KEY (npc_id, action_id)");
        return columns;
    }
}
