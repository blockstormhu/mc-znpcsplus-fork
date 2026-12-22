package lol.pyr.znpcsplus.skin;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * Reads skin files. They are uploaded to a public website, so nothing but pictures from the skins folder may get through.
 */
public final class SkinFiles {
    private static final byte[] PNG_HEADER = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};
    private static final long MAX_SIZE = 1024 * 1024;

    private SkinFiles() {
        throw new UnsupportedOperationException();
    }

    /**
     * @throws FileNotFoundException if there is no such file in the skins folder
     * @throws IOException if the file isn't a png picture
     */
    public static byte[] read(Path folder, String name) throws IOException {
        Path file;
        try {
            // Resolves links too, so neither ../ nor a link can lead out of the folder
            file = folder.resolve(name).toRealPath();
        } catch (IOException | InvalidPathException exception) {
            throw new FileNotFoundException("File not found: " + name);
        }
        if (!file.startsWith(folder.toRealPath()) || !Files.isRegularFile(file)) throw new FileNotFoundException("File not found: " + name);
        if (Files.size(file) > MAX_SIZE) throw new IOException("The file is too large for a skin: " + name);
        byte[] content = Files.readAllBytes(file);
        if (content.length < PNG_HEADER.length || !Arrays.equals(Arrays.copyOf(content, PNG_HEADER.length), PNG_HEADER)) {
            throw new IOException("The file is not a png picture: " + name);
        }
        return content;
    }
}
