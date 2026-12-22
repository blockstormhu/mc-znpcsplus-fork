package lol.pyr.znpcsplus.storage;

/**
 * Thrown when the storage can't be opened or read. Nothing may be saved after this, since that would overwrite npcs that
 * are still there but couldn't be read.
 */
public class StorageException extends RuntimeException {
    public StorageException(String message) {
        super(message);
    }

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
