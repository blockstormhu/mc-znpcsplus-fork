package lol.pyr.znpcsplus.entity;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class EveryVersionTest {
    @TempDir
    Path folder;

    static Stream<ServerVersion> versions() {
        return Arrays.stream(ServerVersion.values()).filter(version -> version != ServerVersion.ERROR && version.isNewerThanOrEquals(ServerVersion.V_1_8));
    }

    @AfterEach
    void backToTheUsualVersion() {
        TestServer.version = ServerVersion.V_1_8_8;
    }

    @ParameterizedTest
    @MethodSource("versions")
    void propertiesAndTypesRegister(ServerVersion version) {
        TestServer.version = version;
        TestServer server = new TestServer(folder);
        assertNotNull(server.types.getByName("horse"));
        assertEquals(version.isOlderThan(ServerVersion.V_1_21_5), server.properties.getByName("is_saddled") != null, "horses wear a saddle item since 1.21.5");
    }
}
