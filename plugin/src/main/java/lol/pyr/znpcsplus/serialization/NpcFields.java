package lol.pyr.znpcsplus.serialization;
import lol.pyr.znpcsplus.api.entity.EntityProperty;
import lol.pyr.znpcsplus.api.interaction.InteractionAction;
import lol.pyr.znpcsplus.entity.EntityPropertyImpl;
import lol.pyr.znpcsplus.entity.EntityPropertyRegistryImpl;
import lol.pyr.znpcsplus.entity.PropertySerializer;
import lol.pyr.znpcsplus.interaction.ActionRegistryImpl;
import lol.pyr.znpcsplus.npc.NpcImpl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Turns properties and actions into text and back, for every storage type.
 * What can't be read (made by a newer version or by a plugin that isn't there) stays on the npc as text and is written
 * back on the next save.
 */
public final class NpcFields {
    private final static Logger logger = Logger.getLogger("ZNPCsPlus Storage");

    private NpcFields() {
        throw new UnsupportedOperationException();
    }

    public static void readProperty(EntityPropertyRegistryImpl registry, NpcImpl npc, String npcId, String name, String text) {
        try {
            EntityPropertyImpl<?> property = registry.getByName(name);
            PropertySerializer<?> serializer = property == null ? null : registry.getSerializer(property.getType());
            Object value = serializer == null || text == null ? null : serializer.deserialize(text);
            if (value != null) {
                npc.UNSAFE_setProperty(property, value);
                return;
            }
            logger.warning("Property '" + name + "' of npc '" + npcId + "' is unknown or has a wrong value, it has no effect.");
        } catch (Exception exception) {
            logger.log(Level.WARNING, "Property '" + name + "' of npc '" + npcId + "' can't be read, it has no effect.", exception);
        }
        if (text != null) npc.keepUnreadProperty(name, text);
    }

    public static void readAction(ActionRegistryImpl registry, NpcImpl npc, String npcId, String text) {
        if (text == null) return;
        try {
            InteractionAction action = registry.deserialize(text);
            if (action != null) {
                npc.addAction(action);
                return;
            }
            logger.warning("An action of npc '" + npcId + "' has an unknown type, it has no effect: " + text.split(";", 2)[0]);
        } catch (Exception exception) {
            logger.log(Level.WARNING, "An action of npc '" + npcId + "' can't be read, it has no effect.", exception);
        }
        npc.keepUnreadAction(text);
    }

    public static Map<String, String> writeProperties(EntityPropertyRegistryImpl registry, NpcImpl npc, String npcId) {
        Map<String, String> result = new LinkedHashMap<>(npc.getUnreadProperties());
        for (EntityProperty<?> property : npc.getAllProperties()) try {
            PropertySerializer<?> serializer = registry.getSerializer(((EntityPropertyImpl<?>) property).getType());
            if (serializer == null) {
                logger.warning("Unknown serializer for property '" + property.getName() + "' for npc '" + npcId + "'. skipping ...");
                continue;
            }
            String text = serializer.UNSAFE_serialize(npc.getProperty(property));
            if (text != null) result.put(property.getName(), text);
        } catch (Exception exception) {
            logger.log(Level.SEVERE, "Failed to serialize property " + property.getName() + " for npc with id " + npcId, exception);
        }
        return result;
    }

    public static List<String> writeActions(ActionRegistryImpl registry, NpcImpl npc) {
        List<String> result = new ArrayList<>();
        for (InteractionAction action : npc.getActions()) {
            String text = registry.serialize(action);
            if (text != null) result.add(text);
        }
        result.addAll(npc.getUnreadActions());
        return result;
    }
}
