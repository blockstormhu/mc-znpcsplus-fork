package lol.pyr.znpcsplus.skin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SkinFilesTest {
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n', 1, 2, 3};
    @TempDir Path plugin;
    private Path skins;

    @BeforeEach
    void setUp() throws IOException {
        skins = Files.createDirectory(plugin.resolve("skins"));
        Files.write(plugin.resolve("outside.png"), PNG);
    }

    @Test
    void picturesInTheFolderAreRead() throws IOException {
        Files.write(skins.resolve("guard.png"), PNG);
        Files.write(Files.createDirectory(skins.resolve("shops")).resolve("a.png"), PNG);
        assertArrayEquals(PNG, SkinFiles.read(skins, "guard.png"));
        assertArrayEquals(PNG, SkinFiles.read(skins, "shops/a.png"));
    }

    @Test
    void nothingOutsideTheFolderIsRead() throws IOException {
        assertThrows(FileNotFoundException.class, () -> SkinFiles.read(skins, "../outside.png"));
        assertThrows(FileNotFoundException.class, () -> SkinFiles.read(skins, plugin.resolve("outside.png").toString()));
        Files.createSymbolicLink(skins.resolve("link.png"), plugin.resolve("outside.png"));
        assertThrows(FileNotFoundException.class, () -> SkinFiles.read(skins, "link.png"));
        assertThrows(FileNotFoundException.class, () -> SkinFiles.read(skins, "missing.png"));
        assertThrows(FileNotFoundException.class, () -> SkinFiles.read(skins, ""));
    }

    @Test
    void onlyPicturesAreRead() throws IOException {
        Files.write(skins.resolve("config.png"), "password: secret".getBytes(StandardCharsets.UTF_8));
        Files.write(skins.resolve("huge.png"), java.util.Arrays.copyOf(PNG, 2 * 1024 * 1024));
        assertThrows(IOException.class, () -> SkinFiles.read(skins, "config.png"));
        assertThrows(IOException.class, () -> SkinFiles.read(skins, "huge.png"));
    }
}
