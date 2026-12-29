package lol.pyr.znpcsplus.entity.properties;

import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import lol.pyr.znpcsplus.entity.EntityPropertyImpl;
import lol.pyr.znpcsplus.entity.PacketEntity;
import lol.pyr.znpcsplus.packets.text.PacketText;
import lol.pyr.znpcsplus.util.RabbitType;
import org.bukkit.entity.Player;

import java.util.Map;

public class RabbitTypeProperty extends EntityPropertyImpl<RabbitType> {
    private static final String NAME = "Toast";
    private static final String NAME_JSON = "{\"text\":\"" + NAME + "\"}";

    private final int index;
    private final boolean legacyBooleans;
    private final boolean optional;

    public RabbitTypeProperty(int index, boolean legacyBooleans, boolean optional) {
        super("rabbit_type", RabbitType.BROWN, RabbitType.class);
        this.index = index;
        this.legacyBooleans = legacyBooleans;
        this.optional = optional;
    }

    @Override
    public void apply(Player player, PacketEntity entity, boolean isSpawned, Map<Integer, EntityData<?>> properties) {
        RabbitType rabbitType = entity.getProperty(this);
        if (rabbitType == null) return;
        if (!rabbitType.equals(RabbitType.TOAST)) {
            properties.put(index, legacyBooleans ?
                    newEntityData(index, EntityDataTypes.BYTE, (byte) rabbitType.getId()) :
                    newEntityData(index, EntityDataTypes.INT, rabbitType.getId()));
            if (optional) {
                properties.put(2, PacketText.customName(null));
            } else {
                properties.put(2, new EntityData<>(2, EntityDataTypes.STRING, ""));
            }
        } else {
            if (optional) {
                properties.put(2, PacketText.customName(NAME_JSON));
            } else {
                properties.put(2, newEntityData(2, EntityDataTypes.STRING, NAME));
            }
        }
    }
}
