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
    private volatile Set<String> unreadable = Collections.emptySet();
    // Files that aren't named after their npc, they are replaced when the npc is saved and removed when it is deleted
    private final Map<String, File> misnamed = new ConcurrentHashMap<>();

    public YamlStorage(NpcSerializer<YamlConfiguration> yamlSerializer, File folder) {
        this.yamlSerializer = yamlSerializer;
        this.folder = folder;
        if (!this.folder.exists()) this.folder.mkdirs();
    }

    @Override
    public synchronized Collection<NpcEntryImpl> loadNpcs() {
        File[] files = folder.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(EXTENSION));
        if (files == null) throw new StorageException("The npc folder " + folder + " can't be read");
        Arrays.sort(files);
        Set<String> broken = new HashSet<>();

        Map<File, YamlConfiguration> configs = new LinkedHashMap<>();
        for (File file : files) if (file.isFile()) try {
            YamlConfiguration config = new YamlConfiguration();
            config.load(file);
            if (!config.isSet("id")) config.set("id", nameOf(file));
            configs.put(file, config);
        } catch (IOException | InvalidConfigurationException exception) {
            markUnreadable(broken, nameOf(file), file, exception);
        }

        // An npc is saved to the file named after its id, so when two files hold the same id that one is the current one
        List<File> ordered = new ArrayList<>(configs.keySet());
        ordered.sort(Comparator.comparing(file -> rank(file, configs.get(file))));

        Map<String, NpcEntryImpl> npcs = new LinkedHashMap<>();
        Map<String, File> sources = new HashMap<>();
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
                if (!file.getName().equals(id + EXTENSION)) sources.put(id, file);
            } catch (Exception | LinkageError throwable) {
                markUnreadable(broken, id, file, throwable);
                broken.add(nameOf(file));
            }
        }
        for (Map.Entry<String, File> source : sources.entrySet()) {
            String name = nameOf(source.getValue());
            if (npcs.containsKey(name)) continue;
            logger.warning("The file " + source.getValue().getName() + " holds the npc " + source.getKey() + ". The id " + name + " can't be used until that npc was saved and reloaded.");
            broken.add(name); // A new npc with that id would be saved over it
        }
        misnamed.clear();
        misnamed.putAll(sources);
        unreadable = broken;
        return npcs.values();
    }

    private void markUnreadable(Set<String> broken, String id, File file, Throwable throwable) {
        broken.add(id);
        logger.log(Level.SEVERE, "Failed to load npc file " + file.getName() + ", it is left as it is", throwable);
    }

    // Shop.yml can sit next to shop.yml, only the second one is written by the plugin
    private static int rank(File file, YamlConfiguration config) {
        String id = config.getString("id").toLowerCase();
        return file.getName().equals(id + EXTENSION) ? 0 : nameOf(file).equals(id) ? 1 : 2;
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
            deleteMisnamed(entry);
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
    public synchronized boolean deleteNpc(NpcEntryImpl npc) {
        try {
            Path file = fileFor(npc);
            if (holds(file, npc.getId())) Files.delete(file);
            deleteMisnamed(npc);
            return true;
        } catch (IOException exception) {
            logger.log(Level.SEVERE, "Failed to delete the file of the npc with id " + npc.getId(), exception);
            return false;
        }
    }

    private void deleteMisnamed(NpcEntryImpl entry) throws IOException {
        File file = misnamed.get(entry.getId());
        if (file == null) return;
        Path target = fileFor(entry);
        // Some file systems don't tell Shop.yml from shop.yml
        boolean same = file.exists() && Files.exists(target) && Files.isSameFile(file.toPath(), target);
        if (!same && holds(file.toPath(), entry.getId())) Files.delete(file.toPath());
        misnamed.remove(entry.getId());
    }

    // A file can belong to another npc than its name says, so the name alone is no reason to delete it
    private static boolean holds(Path file, String id) throws IOException {
        if (!Files.exists(file)) return false;
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.load(file.toFile());
        } catch (InvalidConfigurationException exception) {
            return false;
        }
        return config.getString("id", nameOf(file.toFile())).equalsIgnoreCase(id);
    }

    private Path fileFor(NpcEntryImpl entry) throws IOException {
        if (!NpcIds.isInsideFolder(entry.getId())) throw new IOException("The id " + entry.getId() + " can't be used as a file name");
        return folder.toPath().resolve(entry.getId() + EXTENSION);
    }
}
