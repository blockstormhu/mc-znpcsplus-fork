package lol.pyr.znpcsplus.storage.database;
import lol.pyr.znpcsplus.config.ConfigManager;
import lol.pyr.znpcsplus.entity.EntityPropertyRegistryImpl;
import lol.pyr.znpcsplus.hologram.HologramImpl;
import lol.pyr.znpcsplus.interaction.ActionRegistryImpl;
import lol.pyr.znpcsplus.npc.NpcEntryImpl;
import lol.pyr.znpcsplus.npc.NpcImpl;
import lol.pyr.znpcsplus.npc.NpcTypeImpl;
import lol.pyr.znpcsplus.npc.NpcTypeRegistryImpl;
import lol.pyr.znpcsplus.packets.PacketFactory;
import lol.pyr.znpcsplus.serialization.NpcFields;
import lol.pyr.znpcsplus.storage.NpcStorage;
import lol.pyr.znpcsplus.storage.StorageException;
import lol.pyr.znpcsplus.util.NpcLocation;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Everything the sql storages have in common, only the connection and the column types are different.
 */
public abstract class SqlStorage implements NpcStorage {
    protected static final String TABLE_NPCS = "npcs";
    protected static final String TABLE_NPCS_PROPERTIES = "npcs_properties";
    protected static final String TABLE_NPCS_HOLOGRAMS = "npcs_holograms";
    protected static final String TABLE_NPCS_ACTIONS = "npcs_actions";

    private final Logger logger;
    private final PacketFactory packetFactory;
    private final ConfigManager configManager;
    private final ActionRegistryImpl actionRegistry;
    private final NpcTypeRegistryImpl typeRegistry;
    private final EntityPropertyRegistryImpl propertyRegistry;
    private final LegacyComponentSerializer textSerializer;
    private final Database database;
    private final Set<String> unreadable = ConcurrentHashMap.newKeySet();

    protected SqlStorage(Database database, Logger logger, PacketFactory packetFactory, ConfigManager configManager, ActionRegistryImpl actionRegistry, NpcTypeRegistryImpl typeRegistry, EntityPropertyRegistryImpl propertyRegistry, LegacyComponentSerializer textSerializer) {
        this.database = database;
        this.logger = logger;
        this.packetFactory = packetFactory;
        this.configManager = configManager;
        this.actionRegistry = actionRegistry;
        this.typeRegistry = typeRegistry;
        this.propertyRegistry = propertyRegistry;
        this.textSerializer = textSerializer;
        try {
            database.getConnection();
            for (Map.Entry<String, String> table : tableColumns().entrySet()) {
                if (database.tableExists(table.getKey())) continue;
                logger.info("Creating table " + table.getKey() + "...");
                database.executeUpdate("CREATE TABLE " + table.getKey() + " (" + table.getValue() + ")");
            }
        } catch (SQLException exception) {
            database.close();
            throw new StorageException("The database can't be opened: " + exception.getMessage(), exception);
        }
    }

    /**
     * @return the column definitions of every table by the name of the table
     */
    protected abstract Map<String, String> tableColumns();

    @Override
    public synchronized Collection<NpcEntryImpl> loadNpcs() {
        try {
            return readNpcs();
        } catch (SQLException exception) {
            throw new StorageException("The npcs can't be read from the database: " + exception.getMessage(), exception);
        }
    }

    private Collection<NpcEntryImpl> readNpcs() throws SQLException {
        unreadable.clear();
        Map<String, NpcEntryImpl> npcs = new LinkedHashMap<>();
        Set<UUID> uuids = new HashSet<>();
        try (Statement st = database.getConnection().createStatement(); ResultSet rs = st.executeQuery("SELECT * FROM " + TABLE_NPCS)) {
            while (rs.next()) {
                String id = rs.getString("id");
                try {
                    NpcEntryImpl entry = readNpc(rs, id, uuids);
                    npcs.put(id, entry);
                } catch (IllegalArgumentException | NullPointerException exception) {
                    unreadable.add(id.toLowerCase());
                    logger.log(Level.SEVERE, "Failed to load npc with id " + id + ", it is left as it is", exception);
                }
            }
        }
        try (Statement st = database.getConnection().createStatement(); ResultSet rs = st.executeQuery("SELECT * FROM " + TABLE_NPCS_PROPERTIES)) {
            while (rs.next()) {
                NpcEntryImpl entry = npcs.get(rs.getString("npc_id"));
                if (entry != null) NpcFields.readProperty(propertyRegistry, entry.getNpc(), entry.getId(), rs.getString("property"), rs.getString("value"));
            }
        }
        try (Statement st = database.getConnection().createStatement(); ResultSet rs = st.executeQuery("SELECT * FROM " + TABLE_NPCS_HOLOGRAMS + " ORDER BY line")) {
            while (rs.next()) {
                NpcEntryImpl entry = npcs.get(rs.getString("npc_id"));
                if (entry != null) entry.getNpc().getHologram().addLine(rs.getString("text"));
            }
        }
        try (Statement st = database.getConnection().createStatement(); ResultSet rs = st.executeQuery("SELECT * FROM " + TABLE_NPCS_ACTIONS + " ORDER BY action_id")) {
            while (rs.next()) {
                NpcEntryImpl entry = npcs.get(rs.getString("npc_id"));
                if (entry != null) NpcFields.readAction(actionRegistry, entry.getNpc(), entry.getId(), rs.getString("action_data"));
            }
        }
        return npcs.values();
    }

    private NpcEntryImpl readNpc(ResultSet rs, String id, Set<UUID> uuids) throws SQLException {
        NpcTypeImpl type = typeRegistry.getByName(String.valueOf(rs.getString("type")));
        if (type == null) throw new IllegalArgumentException("Unknown npc type " + rs.getString("type"));
        UUID uuid = UUID.fromString(rs.getString("uuid"));
        if (!uuids.add(uuid)) {
            logger.warning("The npc " + id + " has the same uuid as another npc, it gets a new one.");
            uuid = UUID.randomUUID();
        }
        NpcImpl npc = new NpcImpl(uuid, propertyRegistry, configManager, packetFactory, textSerializer, rs.getString("world"), type,
                new NpcLocation(rs.getDouble("x"), rs.getDouble("y"), rs.getDouble("z"), rs.getFloat("yaw"), rs.getFloat("pitch")));
        if (!rs.getBoolean("enabled")) npc.setEnabled(false);
        npc.getHologram().setOffset(rs.getDouble("hologramOffset"));
        long refreshDelay = rs.getLong("hologramRefreshDelay");
        if (!rs.wasNull()) npc.getHologram().setRefreshDelay(refreshDelay);

        NpcEntryImpl entry = new NpcEntryImpl(id, npc);
        entry.setProcessed(rs.getBoolean("isProcessed"));
        entry.setAllowCommandModification(rs.getBoolean("allowCommands"));
        entry.setSave(true);
        return entry;
    }

    @Override
    public boolean isUnreadable(String id) {
        return unreadable.contains(id.toLowerCase());
    }

    @Override
    public synchronized boolean saveNpcs(Collection<NpcEntryImpl> npcs) {
        if (npcs.isEmpty()) return true;
        long start = System.currentTimeMillis();
        boolean success = true;
        try {
            inTransaction(connection -> {
                for (NpcEntryImpl entry : npcs) writeNpc(connection, entry);
            });
        } catch (Exception all) {
            // One npc that the database refuses must not keep the others from being saved
            logger.log(Level.WARNING, "Failed to save all npcs together, trying them one by one: " + all.getMessage());
            for (NpcEntryImpl entry : npcs) try {
                inTransaction(connection -> writeNpc(connection, entry));
            } catch (Exception exception) {
                success = false;
                logger.log(Level.SEVERE, "Failed to save npc with id " + entry.getId(), exception);
                if (!isReachable()) {
                    logger.severe("The database can't be reached, the npcs stay unsaved until the next save.");
                    break;
                }
            }
        }
        if (configManager.getConfig().debugEnabled()) {
            logger.info("Saved " + npcs.size() + " npcs in " + (System.currentTimeMillis() - start) + "ms");
        }
        return success;
    }

    private boolean isReachable() {
        try {
            database.getConnection();
            return true;
        } catch (SQLException exception) {
            return false;
        }
    }

    private void writeNpc(Connection connection, NpcEntryImpl entry) throws SQLException {
        NpcImpl npc = entry.getNpc();
        HologramImpl hologram = npc.getHologram();
        NpcLocation location = npc.getLocation();
        try (PreparedStatement ps = connection.prepareStatement("REPLACE INTO " + TABLE_NPCS + " (id, isProcessed, allowCommands, enabled, uuid, world, x, y, z, yaw, pitch, type, hologramOffset, hologramRefreshDelay) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)")) {
            ps.setString(1, entry.getId());
            ps.setBoolean(2, entry.isProcessed());
            ps.setBoolean(3, entry.isAllowCommandModification());
            ps.setBoolean(4, npc.isEnabled());
            ps.setString(5, npc.getUuid().toString());
            ps.setString(6, npc.getWorldName());
            ps.setDouble(7, location.getX());
            ps.setDouble(8, location.getY());
            ps.setDouble(9, location.getZ());
            ps.setFloat(10, location.getYaw());
            ps.setFloat(11, location.getPitch());
            ps.setString(12, npc.getType().getName());
            ps.setDouble(13, hologram.getOffset());
            ps.setLong(14, hologram.getRefreshDelay());
            ps.executeUpdate();
        }
        deleteDetails(connection, entry.getId());
        for (Map.Entry<String, String> property : NpcFields.writeProperties(propertyRegistry, npc, entry.getId()).entrySet()) {
            try (PreparedStatement ps = connection.prepareStatement("INSERT INTO " + TABLE_NPCS_PROPERTIES + " (npc_id, property, value) VALUES(?,?,?)")) {
                ps.setString(1, entry.getId());
                ps.setString(2, property.getKey());
                ps.setString(3, property.getValue());
                ps.executeUpdate();
            }
        }
        writeList(connection, "INSERT INTO " + TABLE_NPCS_HOLOGRAMS + " (npc_id, line, text) VALUES(?,?,?)", entry.getId(), hologram.serializeLines());
        writeList(connection, "INSERT INTO " + TABLE_NPCS_ACTIONS + " (npc_id, action_id, action_data) VALUES(?,?,?)", entry.getId(), NpcFields.writeActions(actionRegistry, npc));
    }

    private void writeList(Connection connection, String sql, String id, List<String> values) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i = 0; i < values.size(); i++) {
                ps.setString(1, id);
                ps.setInt(2, i);
                ps.setString(3, values.get(i));
                ps.executeUpdate();
            }
        }
    }

    private void deleteDetails(Connection connection, String id) throws SQLException {
        for (String table : Arrays.asList(TABLE_NPCS_PROPERTIES, TABLE_NPCS_HOLOGRAMS, TABLE_NPCS_ACTIONS)) {
            try (PreparedStatement ps = connection.prepareStatement("DELETE FROM " + table + " WHERE npc_id = ?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
        }
    }

    @Override
    public synchronized void deleteNpc(NpcEntryImpl entry) {
        try {
            inTransaction(connection -> {
                try (PreparedStatement ps = connection.prepareStatement("DELETE FROM " + TABLE_NPCS + " WHERE id = ?")) {
                    ps.setString(1, entry.getId());
                    ps.executeUpdate();
                }
                deleteDetails(connection, entry.getId());
            });
        } catch (SQLException exception) {
            logger.log(Level.SEVERE, "Failed to delete npc with id " + entry.getId(), exception);
        }
    }

    // Either everything in here is stored or nothing, so a crash can't leave an npc without its properties or actions
    private void inTransaction(SqlTask task) throws SQLException {
        Connection connection = database.getConnection();
        connection.setAutoCommit(false);
        try {
            task.run(connection);
            connection.commit();
        } catch (SQLException | RuntimeException exception) {
            try {
                connection.rollback();
            } catch (SQLException rollback) {
                exception.addSuppressed(rollback);
            }
            throw exception;
        } finally {
            try {
                connection.setAutoCommit(true);
            } catch (SQLException exception) {
                database.close(); // The connection is broken, the next save opens a new one
            }
        }
    }

    @Override
    public synchronized void close() {
        database.close();
    }

    private interface SqlTask {
        void run(Connection connection) throws SQLException;
    }
}
