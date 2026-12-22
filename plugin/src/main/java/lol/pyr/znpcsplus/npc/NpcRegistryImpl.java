package lol.pyr.znpcsplus.npc;
import lol.pyr.znpcsplus.api.entity.EntityProperty;
import lol.pyr.znpcsplus.api.interaction.InteractionAction;
import lol.pyr.znpcsplus.api.npc.NpcEntry;
import lol.pyr.znpcsplus.api.npc.NpcRegistry;
import lol.pyr.znpcsplus.api.npc.NpcType;
import lol.pyr.znpcsplus.config.ConfigManager;
import lol.pyr.znpcsplus.entity.EntityPropertyRegistryImpl;
import lol.pyr.znpcsplus.hologram.HologramItem;
import lol.pyr.znpcsplus.hologram.HologramLine;
import lol.pyr.znpcsplus.hologram.HologramText;
import lol.pyr.znpcsplus.packets.PacketFactory;
import lol.pyr.znpcsplus.scheduling.TaskScheduler;
import lol.pyr.znpcsplus.storage.NpcStorage;
import lol.pyr.znpcsplus.util.NpcLocation;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.World;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class NpcRegistryImpl implements NpcRegistry {
    private final static Logger logger = Logger.getLogger("ZNPCsPlus Npc Registry");

    private final NpcStorage storage;
    private final PacketFactory packetFactory;
    private final ConfigManager configManager;
    private final LegacyComponentSerializer textSerializer;
    private final EntityPropertyRegistryImpl propertyRegistry;

    // Read on the packet, processor and save threads while commands change them, writes hold the lock on this
    private final List<NpcEntryImpl> npcList = new CopyOnWriteArrayList<>();
    private final Map<String, NpcEntryImpl> npcIdLookupMap = new ConcurrentHashMap<>();
    private final Map<UUID, NpcEntryImpl> npcUuidLookupMap = new ConcurrentHashMap<>();

    // Held while the storage is used, so that a running save can't bring back an npc that is being deleted
    private final Object storageLock = new Object();
    private boolean loaded = false;
    // Stored npcs that aren't loaded because their id or uuid is taken, their ids must not be used until the next reload
    private volatile Set<String> skippedIds = Collections.emptySet();

    public NpcRegistryImpl(ConfigManager configManager, NpcStorage storage, PacketFactory packetFactory, TaskScheduler scheduler, EntityPropertyRegistryImpl propertyRegistry, LegacyComponentSerializer textSerializer) {
        this.textSerializer = textSerializer;
        this.propertyRegistry = propertyRegistry;
        this.storage = storage;
        this.packetFactory = packetFactory;
        this.configManager = configManager;

        if (configManager.getConfig().autoSaveEnabled()) {
            long delay = configManager.getConfig().autoSaveInterval() * 20L;
            scheduler.runDelayedTimerAsync(this::save, delay, delay);
        }
    }

    @Override
    public void register(NpcEntry entry) {
        register((NpcEntryImpl) entry);
    }

    private synchronized void register(NpcEntryImpl entry) {
        if (entry == null) throw new NullPointerException();
        String problem = findConflict(entry);
        if (problem != null) throw new IllegalArgumentException(problem);
        npcIdLookupMap.put(entry.getId(), entry);
        npcUuidLookupMap.put(entry.getNpc().getUuid(), entry);
        npcList.add(entry);
    }

    private String findConflict(NpcEntryImpl entry) {
        if (npcIdLookupMap.containsKey(entry.getId())) return "An npc with the id " + entry.getId() + " already exists!";
        if (entry.isSave() && isUnreadable(entry.getId())) return "The storage has an npc with the id " + entry.getId() + " that couldn't be loaded, see the server log!";
        if (npcUuidLookupMap.containsKey(entry.getNpc().getUuid())) return "The npc " + entry.getId() + " has the same uuid as the npc " + npcUuidLookupMap.get(entry.getNpc().getUuid()).getId() + "!";
        return null;
    }

    private synchronized void unregister(NpcEntryImpl entry) {
        npcList.remove(entry);
        npcIdLookupMap.remove(entry.getId(), entry);
        npcUuidLookupMap.remove(entry.getNpc().getUuid(), entry);
        entry.getNpc().delete();
    }

    /**
     * Registers every npc whose id and uuid are still free, the others are skipped and logged.
     *
     * @return the npcs that were registered
     */
    public synchronized Collection<NpcEntryImpl> registerAll(Collection<NpcEntryImpl> entries) {
        List<NpcEntryImpl> registered = new ArrayList<>(entries.size());
        for (NpcEntryImpl entry : entries) {
            String problem = findConflict(entry);
            if (problem != null) {
                logger.warning("Skipped an npc: " + problem);
                continue;
            }
            register(entry);
            registered.add(entry);
        }
        return registered;
    }

    /**
     * Replaces the saveable npcs with the stored ones. Npcs that other plugins added without saving them stay.
     *
     * @throws StorageException if the storage can't be read, nothing is changed in that case
     */
    public void reload() {
        synchronized (storageLock) {
            Collection<NpcEntryImpl> entries = storage.loadNpcs();
            synchronized (this) {
                for (NpcEntryImpl entry : getAll()) if (entry.isSave()) unregister(entry);
                Set<String> skipped = entries.stream().map(NpcEntryImpl::getId).collect(Collectors.toSet());
                skippedIds = Collections.emptySet();
                for (NpcEntryImpl entry : registerAll(entries)) skipped.remove(entry.getId());
                skippedIds = skipped;
            }
            loaded = true;
        }
    }

    public void save() {
        trySave();
    }

    /**
     * @return true if every npc was saved
     */
    public boolean trySave() {
        synchronized (storageLock) {
            // Until the stored npcs are here a save could only overwrite them
            if (!loaded) return false;
            return storage.saveNpcs(npcList.stream().filter(NpcEntryImpl::isSave).collect(Collectors.toList()));
        }
    }

    @Override
    public NpcEntryImpl getById(String id) {
        return npcIdLookupMap.get(id.toLowerCase());
    }

    @Override
    public NpcEntry getByUuid(UUID uuid) {
        return npcUuidLookupMap.get(uuid);
    }

    public Collection<NpcEntryImpl> getAll() {
        return Collections.unmodifiableCollection(npcList);
    }

    public Collection<NpcEntryImpl> getProcessable() {
        return Collections.unmodifiableCollection(npcList.stream()
                .filter(NpcEntryImpl::isProcessed)
                .collect(Collectors.toList()));
    }

    public Collection<NpcEntryImpl> getAllModifiable() {
        return Collections.unmodifiableCollection(npcList.stream()
                .filter(NpcEntryImpl::isAllowCommandModification)
                .collect(Collectors.toList()));
    }

    public NpcEntryImpl getByEntityId(int id) {
        return npcList.stream().filter(entry -> entry.getNpc().getEntity().getEntityId() == id ||
                        entry.getNpc().getHologram().getLines().stream().anyMatch(line -> line.getEntityId() == id)) // Also match the holograms of npcs
                .findFirst().orElse(null);
    }

    public Collection<String> getAllIds() {
        return Collections.unmodifiableSet(npcIdLookupMap.keySet());
    }

    @Override
    public Collection<? extends NpcEntry> getAllPlayerMade() {
        return getAllModifiable();
    }

    @Override
    public Collection<String> getAllPlayerMadeIds() {
        return getAllModifiable().stream()
                .map(NpcEntryImpl::getId)
                .collect(Collectors.toSet());
    }

    public Collection<String> getModifiableIds() {
        return Collections.unmodifiableSet(npcIdLookupMap.entrySet().stream()
                .filter(entry -> entry.getValue().isAllowCommandModification())
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet()));
    }

    public NpcEntryImpl create(String id, World world, NpcType type, NpcLocation location) {
        return create(id, world, (NpcTypeImpl) type, location);
    }

    public NpcEntryImpl create(String id, World world, NpcTypeImpl type, NpcLocation location) {
        id = id.toLowerCase();
        if (isUnreadable(id)) throw new IllegalArgumentException("The storage has an npc with the id " + id + " that couldn't be loaded, see the server log!");
        NpcImpl npc = new NpcImpl(UUID.randomUUID(), propertyRegistry, configManager, textSerializer, world, type, location, packetFactory);
        type.applyDefaultProperties(npc);
        NpcEntryImpl entry = new NpcEntryImpl(id, npc);
        register(entry);
        return entry;
    }

    public NpcEntryImpl clone(String id, String newId, World newWorld, NpcLocation newLocation) {
        NpcEntryImpl oldNpc = getById(id);
        if (oldNpc == null) return null;
        NpcEntryImpl newNpc = create(newId, newWorld, oldNpc.getNpc().getType(), newLocation);
        newNpc.enableEverything();

        for (EntityProperty<?> property : oldNpc.getNpc().getAllProperties()) {
            newNpc.getNpc().UNSAFE_setProperty(property, oldNpc.getNpc().getProperty(property));
        }

        for (InteractionAction action : oldNpc.getNpc().getActions()) {
            newNpc.getNpc().addAction(action);
        }

        for (HologramLine<?> line : oldNpc.getNpc().getHologram().getLines()) {
            if (line instanceof HologramText) {
                HologramText text = (HologramText) line;
                newNpc.getNpc().getHologram().addTextLineComponent(text.getValue());
            }
            else if (line instanceof HologramItem) {
                HologramItem item = (HologramItem) line;
                newNpc.getNpc().getHologram().addItemLinePEStack(item.getValue());
            }
            else throw new IllegalArgumentException("Unknown hologram line type during clone");
        }

        return newNpc;
    }

    @Override
    public void delete(String id) {
        tryDelete(id);
    }

    @Override
    public void delete(UUID uuid) {
        delete(() -> npcUuidLookupMap.get(uuid));
    }

    /**
     * @return false if the npc couldn't be deleted from the storage, it comes back with the next reload in that case
     */
    public boolean tryDelete(String id) {
        return delete(() -> getById(id));
    }

    private boolean delete(Supplier<NpcEntryImpl> lookup) {
        synchronized (storageLock) {
            NpcEntryImpl entry = lookup.get(); // Not before the lock, a reload replaces the npcs
            if (entry == null) return true;
            unregister(entry);
            return !entry.isSave() || storage.deleteNpc(entry);
        }
    }

    /**
     * Gives an npc a new id. The npc is saved under the new id before the old one is deleted, so a crash can't lose it.
     *
     * @return false if the npc couldn't be saved under the new id, it keeps the old one in that case
     */
    public boolean switchIds(String oldId, String newId) {
        synchronized (storageLock) {
            NpcEntryImpl entry = getById(oldId);
            if (entry == null || getById(newId) != null) return false;
            NpcEntryImpl newEntry = new NpcEntryImpl(newId, entry.getNpc());
            newEntry.setSave(entry.isSave());
            newEntry.setProcessed(entry.isProcessed());
            newEntry.setAllowCommandModification(entry.isAllowCommandModification());
            if (entry.isSave() && !storage.saveNpcs(Collections.singletonList(newEntry))) return false;
            synchronized (this) {
                if (getById(newId) != null) return false; // Another plugin was faster, its npc keeps the id
                unregister(entry);
                register(newEntry);
            }
            if (entry.isSave()) storage.deleteNpc(entry);
            return true;
        }
    }

    public boolean isUnreadable(String id) {
        return storage.isUnreadable(id) || skippedIds.contains(id.toLowerCase());
    }

    public void unload() {
        npcList.forEach(npcEntry -> npcEntry.getNpc().delete());
        synchronized (storageLock) {
            loaded = false; // A save that is still waiting would open the storage again
            storage.close();
        }
    }

    public NpcStorage getStorage() {
        return storage;
    }
}
