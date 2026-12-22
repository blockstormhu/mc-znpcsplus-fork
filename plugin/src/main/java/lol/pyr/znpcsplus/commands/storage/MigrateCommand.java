package lol.pyr.znpcsplus.commands.storage;
import lol.pyr.director.adventure.command.CommandContext;
import lol.pyr.director.adventure.command.CommandHandler;
import lol.pyr.director.common.command.CommandExecutionException;
import lol.pyr.znpcsplus.ZNpcsPlus;
import lol.pyr.znpcsplus.config.ConfigManager;
import lol.pyr.znpcsplus.entity.EntityPropertyRegistryImpl;
import lol.pyr.znpcsplus.interaction.ActionRegistryImpl;
import lol.pyr.znpcsplus.npc.NpcEntryImpl;
import lol.pyr.znpcsplus.npc.NpcRegistryImpl;
import lol.pyr.znpcsplus.npc.NpcTypeRegistryImpl;
import lol.pyr.znpcsplus.packets.PacketFactory;
import lol.pyr.znpcsplus.serialization.NpcSerializerRegistryImpl;
import lol.pyr.znpcsplus.storage.NpcStorage;
import lol.pyr.znpcsplus.storage.NpcStorageType;
import lol.pyr.znpcsplus.storage.StorageException;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.*;
import java.util.stream.Collectors;

public class MigrateCommand implements CommandHandler {
    private final ConfigManager configManager;
    private final ZNpcsPlus plugin;
    private final PacketFactory packetFactory;
    private final ActionRegistryImpl actionRegistry;
    private final NpcTypeRegistryImpl typeRegistry;
    private final EntityPropertyRegistryImpl propertyRegistry;
    private final LegacyComponentSerializer textSerializer;
    private final NpcStorage currentStorage;
    private final NpcStorageType currentStorageType;
    private final NpcRegistryImpl npcRegistry;
    private final NpcSerializerRegistryImpl serializerRegistry;

    public MigrateCommand(ConfigManager configManager, ZNpcsPlus plugin, PacketFactory packetFactory, ActionRegistryImpl actionRegistry, NpcTypeRegistryImpl typeRegistry, EntityPropertyRegistryImpl propertyRegistry, LegacyComponentSerializer textSerializer, NpcStorage currentStorage, NpcStorageType currentStorageType, NpcRegistryImpl npcRegistry, NpcSerializerRegistryImpl serializerRegistry) {
        this.configManager = configManager;
        this.plugin = plugin;
        this.packetFactory = packetFactory;
        this.actionRegistry = actionRegistry;
        this.typeRegistry = typeRegistry;
        this.propertyRegistry = propertyRegistry;
        this.textSerializer = textSerializer;
        this.currentStorage = currentStorage;
        this.currentStorageType = currentStorageType;
        this.npcRegistry = npcRegistry;
        this.serializerRegistry = serializerRegistry;
    }

    @Override
    public void run(CommandContext context) throws CommandExecutionException {
        context.setUsage(context.getLabel() + " storage migrate <from> <to> [force]");
        NpcStorageType from = context.parse(NpcStorageType.class);
        NpcStorageType to = context.parse(NpcStorageType.class);
        boolean force = context.argSize() > 0 && context.parse(Boolean.class);
        if (from.equals(to)) context.halt(Component.text("The storage types must be different.", NamedTextColor.RED));
        // One of the two is usually in use, and what was changed since the last auto-save isn't stored yet
        if (!npcRegistry.trySave()) context.halt(Component.text("The current NPCs couldn't be saved, see the console. Nothing was migrated.", NamedTextColor.RED));

        NpcStorage fromStorage = open(from, context);
        try {
            NpcStorage toStorage = open(to, context);
            try {
                migrate(context, from, fromStorage, to, toStorage, force);
            } finally {
                if (toStorage != currentStorage) toStorage.close();
            }
        } finally {
            if (fromStorage != currentStorage) fromStorage.close();
        }
    }

    private NpcStorage open(NpcStorageType type, CommandContext context) throws CommandExecutionException {
        if (type == currentStorageType) return currentStorage;
        try {
            return type.create(configManager, plugin, packetFactory, actionRegistry, typeRegistry, propertyRegistry, textSerializer, serializerRegistry);
        } catch (StorageException exception) {
            exception.printStackTrace();
            context.halt(Component.text("The " + type.name() + " storage can't be opened, see the console.", NamedTextColor.RED));
            throw exception;
        }
    }

    private void migrate(CommandContext context, NpcStorageType from, NpcStorage fromStorage, NpcStorageType to, NpcStorage toStorage, boolean force) throws CommandExecutionException {
        Collection<NpcEntryImpl> entries;
        Set<String> existing = new HashSet<>();
        try {
            entries = fromStorage.loadNpcs();
            for (NpcEntryImpl entry : toStorage.loadNpcs()) existing.add(entry.getId());
        } catch (StorageException exception) {
            exception.printStackTrace();
            context.halt(Component.text("The NPCs can't be read, see the console. Nothing was migrated.", NamedTextColor.RED));
            return;
        }
        List<NpcEntryImpl> toSave = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (NpcEntryImpl entry : entries) {
            // An npc that couldn't be read must not be overwritten, not even with force
            if (toStorage.isUnreadable(entry.getId()) || (!force && existing.contains(entry.getId()))) skipped.add(entry.getId());
            else toSave.add(entry);
        }
        if (toSave.isEmpty()) {
            context.send(Component.text("No NPCs to migrate.", NamedTextColor.YELLOW));
        } else if (!toStorage.saveNpcs(toSave)) {
            context.send(Component.text("Some NPCs couldn't be saved to " + to.name() + ", see the console.", NamedTextColor.RED));
        } else {
            context.send(Component.text("Migrated " + toSave.size() + " NPCs from ", NamedTextColor.GREEN)
                    .append(Component.text(from.name(), NamedTextColor.GOLD))
                    .append(Component.text(" to ", NamedTextColor.GREEN))
                    .append(Component.text(to.name(), NamedTextColor.GOLD))
                    .append(Component.text(".", NamedTextColor.GREEN)));
        }
        if (toStorage == currentStorage && !toSave.isEmpty()) npcRegistry.reload();
        if (!skipped.isEmpty()) {
            context.send(Component.text("These NPCs were not migrated because the destination already has their IDs:", NamedTextColor.YELLOW));
            for (String id : skipped) context.send(Component.text(id, NamedTextColor.RED));
            if (!force) context.send(Component.text("Add ", NamedTextColor.YELLOW)
                    .append(Component.text("true", NamedTextColor.GOLD))
                    .append(Component.text(" to the command to overwrite them.", NamedTextColor.YELLOW)));
        }
    }

    @Override
    public List<String> suggest(CommandContext context) throws CommandExecutionException {
        if (context.argSize() == 1) {
            return context.suggestEnum(NpcStorageType.values());
        } else if (context.argSize() == 2) {
            NpcStorageType from = context.suggestionParse(0, NpcStorageType.class);
            if (from == null) return Collections.emptyList();
            return context.suggestCollection(Arrays.stream(NpcStorageType.values())
                    .filter(t -> t != from).map(Enum::name).collect(Collectors.toList()));
        } else if (context.argSize() == 3) {
            return context.suggestLiteral("true");
        }
        return Collections.emptyList();
    }
}
