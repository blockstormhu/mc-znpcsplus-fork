package lol.pyr.znpcsplus.entity.properties;

import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import lol.pyr.znpcsplus.entity.EntityPropertyImpl;
import lol.pyr.znpcsplus.entity.PacketEntity;
import lol.pyr.znpcsplus.packets.text.PacketText;
import org.bukkit.entity.Player;

import java.util.Map;

public class DinnerboneProperty extends EntityPropertyImpl<Boolean> {
    private static final String NAME = "Dinnerbone";
    private static final String NAME_JSON = "{\"text\":\"" + NAME + "\"}";

    private final boolean optional;

    public DinnerboneProperty(boolean optional) {
        super("dinnerbone", false, Boolean.class);
        this.optional = optional;
    }

    @Override
    public void apply(Player player, PacketEntity entity, boolean isSpawned, Map<Integer, EntityData<?>> properties) {
        if (optional) {
            properties.put(2, PacketText.customName(entity.getProperty(this) ? NAME_JSON : null));
        } else {
            properties.put(2, new EntityData<>(2, EntityDataTypes.STRING, entity.getProperty(this) ? NAME : ""));
        }
    }
}
