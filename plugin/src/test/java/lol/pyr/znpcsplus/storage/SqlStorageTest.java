package lol.pyr.znpcsplus.storage;
import lol.pyr.znpcsplus.entity.TestServer;
import lol.pyr.znpcsplus.npc.NpcEntryImpl;
import lol.pyr.znpcsplus.storage.database.Database;
import lol.pyr.znpcsplus.storage.database.SqlStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.*;
import java.util.*;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The order of the statements and transactions, against a connection that only writes down what it is told.
 */
class SqlStorageTest {
    @TempDir Path folder;
    private TestServer server;
    private final List<String> log = new ArrayList<>();
    private String refusedId, refusedSql, storedId, storedUuid;
    private boolean linkageError;

    @BeforeEach
    void setUp() {
        server = new TestServer(folder);
    }

    @Test
    void everythingOfASaveIsStoredTogether() {
        SqlStorage storage = storage();
        log.clear();
        assertTrue(storage.saveNpcs(Arrays.asList(server.npc("a"), server.npc("b"))));
        assertEquals("autocommit false", log.get(0));
        assertEquals(Arrays.asList("commit", "autocommit true"), log.subList(log.size() - 2, log.size()));
        assertEquals(1, Collections.frequency(log, "commit"));
    }

    @Test
    void oneRefusedNpcDoesNotStopTheOthers() {
        SqlStorage storage = storage();
        log.clear();
        refusedId = "bad";
        List<NpcEntryImpl> npcs = Arrays.asList(server.npc("a"), server.npc("bad"), server.npc("b"));
        assertFalse(storage.saveNpcs(npcs));
        assertEquals(2, Collections.frequency(log, "rollback"));
        assertEquals(2, Collections.frequency(log, "commit"));
    }

    @Test
    void anErrorOfAnotherPluginStoresNothing() {
        SqlStorage storage = storage();
        log.clear();
        linkageError = true;
        assertThrows(NoClassDefFoundError.class, () -> storage.saveNpcs(Collections.singletonList(server.npc("a"))));
        assertFalse(log.contains("commit"));
        assertTrue(log.indexOf("rollback") >= 0 && log.indexOf("rollback") < log.lastIndexOf("autocommit true"), log::toString);
    }

    @Test
    void anIdThatOnlyLooksTheSameIsNotDeleted() {
        SqlStorage storage = storage();
        storedId = "árus";
        assertTrue(storage.deleteNpc(server.npc("arus")));
        assertTrue(log.stream().noneMatch(sql -> sql.startsWith("DELETE")), log::toString);
        storedId = "arus";
        assertTrue(storage.deleteNpc(server.npc("arus")));
        assertEquals(4, log.stream().filter(sql -> sql.startsWith("DELETE")).count());
    }

    @Test
    void anNpcDoesNotReplaceAnotherOneWhoseIdOnlyLooksTheSame() {
        SqlStorage storage = storage();
        NpcEntryImpl entry = server.npc("arus");
        storedId = "árus";
        storedUuid = "another";
        assertFalse(storage.saveNpcs(Collections.singletonList(entry)));
        assertTrue(log.stream().noneMatch(sql -> sql.startsWith("REPLACE")), log::toString);
        storedUuid = entry.getNpc().getUuid().toString(); // The same npc before its id was changed
        assertTrue(storage.saveNpcs(Collections.singletonList(entry)));
        assertTrue(log.stream().anyMatch(sql -> sql.startsWith("REPLACE")), log::toString);
    }

    @Test
    void aFailedReadIsAnErrorAndNotAnEmptyList() {
        SqlStorage storage = storage();
        refusedSql = "SELECT * FROM npcs_actions ORDER";
        assertThrows(StorageException.class, storage::loadNpcs);
    }

    @Test
    void aStorageThatCantBeOpenedIsAnError() {
        refusedSql = "";
        assertThrows(StorageException.class, this::storage);
    }

    private SqlStorage storage() {
        Database database = new Database(Logger.getLogger("Test")) {
            @Override
            public Connection getConnection() {
                return SqlStorageTest.this.connection();
            }
        };
        return new SqlStorage(database, Logger.getLogger("Test"), server.packetFactory, server.config, server.actions, server.types, server.properties, server.text) {
            @Override
            protected Map<String, String> tableColumns() {
                return Collections.singletonMap(TABLE_NPCS, "id TEXT");
            }
        };
    }

    private Connection connection() {
        return TestServer.proxy(Connection.class, (proxy, method, args) -> {
            switch (method.getName()) {
                case "setAutoCommit": log.add("autocommit " + args[0]); return null;
                case "commit": case "rollback": log.add(method.getName()); return null;
                case "createStatement": return statement(Statement.class, null);
                case "prepareStatement": return statement(PreparedStatement.class, (String) args[0]);
                default: return TestServer.empty(method.getReturnType());
            }
        });
    }

    private <T extends Statement> T statement(Class<T> type, String prepared) {
        return TestServer.proxy(type, (proxy, method, args) -> {
            if (method.getName().equals("setString") && args[1].equals(refusedId)) throw new SQLException("refused");
            if (method.getName().startsWith("execute")) {
                if (linkageError && prepared != null) throw new NoClassDefFoundError("test");
                String sql = prepared == null ? (String) args[0] : prepared;
                if (refusedSql != null && sql.startsWith(refusedSql)) throw new SQLException("refused");
                log.add(sql);
                if (method.getName().equals("executeQuery")) return result(sql);
            }
            return TestServer.empty(method.getReturnType());
        });
    }

    private ResultSet result(String sql) {
        Iterator<String> ids = sql.startsWith("SELECT id, uuid FROM npcs WHERE") && storedId != null ? Collections.singletonList(storedId).iterator() : Collections.emptyIterator();
        return TestServer.proxy(ResultSet.class, (proxy, method, args) -> {
            if (method.getName().equals("next")) return ids.hasNext();
            if (method.getName().equals("getString")) return "uuid".equals(args[0]) ? storedUuid : ids.next();
            return TestServer.empty(method.getReturnType());
        });
    }
}
