package lol.pyr.znpcsplus.storage.sqlite;
import lol.pyr.znpcsplus.config.ConfigManager;
import lol.pyr.znpcsplus.entity.EntityPropertyRegistryImpl;
import lol.pyr.znpcsplus.interaction.ActionRegistryImpl;
import lol.pyr.znpcsplus.npc.NpcTypeRegistryImpl;
import lol.pyr.znpcsplus.packets.PacketFactory;
import lol.pyr.znpcsplus.storage.database.SqlStorage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Logger;

public class SQLiteStorage extends SqlStorage {
    private final static Logger logger = Logger.getLogger("SQLiteStorage");

    public SQLiteStorage(PacketFactory packetFactory, ConfigManager configManager, ActionRegistryImpl actionRegistry, NpcTypeRegistryImpl typeRegistry, EntityPropertyRegistryImpl propertyRegistry, LegacyComponentSerializer textSerializer, File file) {
        super(new SQLite(file, logger),
                logger, packetFactory, configManager, actionRegistry, typeRegistry, propertyRegistry, textSerializer);
    }

    @Override
    protected Map<String, String> tableColumns() {
        Map<String, String> columns = new LinkedHashMap<>();
        columns.put(TABLE_NPCS, "id TEXT PRIMARY KEY, isProcessed BOOLEAN, allowCommands BOOLEAN, enabled BOOLEAN, " +
                "uuid TEXT, world TEXT, x REAL, y REAL, z REAL, yaw REAL, pitch REAL, type TEXT, hologramOffset REAL, hologramRefreshDelay INTEGER");
        columns.put(TABLE_NPCS_PROPERTIES, "npc_id TEXT, property TEXT, value TEXT, PRIMARY KEY (npc_id, property)");
        columns.put(TABLE_NPCS_HOLOGRAMS, "npc_id TEXT, line INTEGER, text TEXT, PRIMARY KEY (npc_id, line)");
        columns.put(TABLE_NPCS_ACTIONS, "npc_id TEXT, action_id INTEGER, action_data TEXT, PRIMARY KEY (npc_id, action_id)");
        return columns;
    }
}
