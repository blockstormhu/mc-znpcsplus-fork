package lol.pyr.znpcsplus.storage.yaml;
import lol.pyr.znpcsplus.api.serialization.NpcSerializer;
import lol.pyr.znpcsplus.npc.NpcEntryImpl;
import lol.pyr.znpcsplus.npc.NpcIds;
import lol.pyr.znpcsplus.storage.NpcStorage;
import lol.pyr.znpcsplus.storage.StorageException;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class YamlStorage implements NpcStorage {
    private final static Logger logger = Logger.getLogger("YamlStorage");
    private final static String EXTENSION = ".yml";

    private final File folder;
    private final NpcSerializer<YamlConfiguration> yamlSerializer;
    private final Set<String> unreadable = ConcurrentHashMap.newKeySet();

    public YamlStorage(NpcSerializer<YamlConfiguration> yamlSerializer, File folder) {
        this.yamlSerializer = yamlSerializer;
        this.folder = folder;
        if (!this.folder.exists()) this.folder.mkdirs();
    }

    @Override
    public Collection<NpcEntryImpl> loadNpcs() {
        File[] files = folder.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(EXTENSION));
        if (files == null) throw new StorageException("The npc folder " + folder + " can't be read");
        Arrays.sort(files);
        unreadable.clear();

        Map<File, YamlConfiguration> configs = new LinkedHashMap<>();
        for (File file : files) if (file.isFile()) try {
            YamlConfiguration config = new YamlConfiguration();
            config.load(file);
            if (!config.isSet("id")) config.set("id", nameOf(file));
            configs.put(file, config);
        } catch (IOException | InvalidConfigurationException exception) {
            markUnreadable(nameOf(file), file, exception);
        }

        // An npc is saved to the file named after its id, so when two files hold the same id that one is the current one
        List<File> ordered = new ArrayList<>(configs.keySet());
        ordered.sort(Comparator.comparing(file -> !isNamedAfterId(file, configs.get(file))));

        Map<String, NpcEntryImpl> npcs = new LinkedHashMap<>();
        Set<String> uuids = new HashSet<>();
        for (File file : ordered) {
            YamlConfiguration config = configs.get(file);
            String id = config.getString("id").toLowerCase();
            if (npcs.containsKey(id)) {
                logger.warning("The npc file " + file.getName() + " was skipped because another file already has the id " + id + ". Change the id in the file to use it.");
                continue;
            }
            if (config.isSet("uuid") && !uuids.add(config.getString("uuid"))) {
                logger.warning("The npc " + id + " has the same uuid as another npc, it gets a new one.");
                config.set("uuid", UUID.randomUUID().toString());
            }
            try {
                npcs.put(id, (NpcEntryImpl) yamlSerializer.deserialize(config));
            } catch (Exception | LinkageError throwable) {
                markUnreadable(id, file, throwable);
                unreadable.add(nameOf(file));
            }
        }
        return npcs.values();
    }

    private void markUnreadable(String id, File file, Throwable throwable) {
        unreadable.add(id);
        logger.log(Level.SEVERE, "Failed to load npc file " + file.getName() + ", it is left as it is", throwable);
    }

    private static boolean isNamedAfterId(File file, YamlConfiguration config) {
        return nameOf(file).equals(config.getString("id").toLowerCase());
    }

    private static String nameOf(File file) {
        return file.getName().substring(0, file.getName().length() - EXTENSION.length()).toLowerCase();
    }

    @Override
    public boolean isUnreadable(String id) {
        return unreadable.contains(id.toLowerCase());
    }

    @Override
    public synchronized boolean saveNpcs(Collection<NpcEntryImpl> npcs) {
        boolean success = true;
        for (NpcEntryImpl entry : npcs) try {
            write(yamlSerializer.serialize(entry), fileFor(entry));
        } catch (Exception exception) {
            success = false;
            logger.log(Level.SEVERE, "Failed to save npc with id " + entry.getId(), exception);
        }
        return success;
    }

    // Writes next to the old file and then swaps them, so a crash or a full disk can't leave half an npc behind
    private void write(YamlConfiguration config, Path target) throws IOException {
        Path temporary = target.resolveSibling(target.getFileName() + ".tmp");
        try {
            config.save(temporary.toFile());
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    @Override
    public synchronized void deleteNpc(NpcEntryImpl npc) {
        try {
            Files.deleteIfExists(fileFor(npc));
        } catch (IOException exception) {
            logger.log(Level.SEVERE, "Failed to delete the file of the npc with id " + npc.getId(), exception);
        }
    }

    private Path fileFor(NpcEntryImpl entry) throws IOException {
        if (!NpcIds.isInsideFolder(entry.getId())) throw new IOException("The id " + entry.getId() + " can't be used as a file name");
        return folder.toPath().resolve(entry.getId() + EXTENSION);
    }
}
