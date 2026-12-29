package lol.pyr.znpcsplus.entity.properties;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import lol.pyr.znpcsplus.entity.EntityPropertyImpl;
import lol.pyr.znpcsplus.entity.PacketEntity;
import org.bukkit.entity.Player;

import java.util.Map;

public class HologramItemProperty extends EntityPropertyImpl<ItemStack> {

    private final int itemIndex;
    private final boolean canFloat;

    public HologramItemProperty(ServerVersion version) {
        super("holo_item", null, ItemStack.class);
        setPlayerModifiable(false);
        if (version.isNewerThanOrEquals(ServerVersion.V_1_17)) itemIndex = 8;
        else if (version.isNewerThanOrEquals(ServerVersion.V_1_14)) itemIndex = 7;
        else if (version.isNewerThanOrEquals(ServerVersion.V_1_10)) itemIndex = 6;
        else if (version.isNewerThanOrEquals(ServerVersion.V_1_9)) itemIndex = 5;
        else itemIndex = 10;
        // "No gravity" came with 1.10. On 1.9 its place holds the item
        canFloat = version.isNewerThanOrEquals(ServerVersion.V_1_10);
    }

    @Override
    public void apply(Player player, PacketEntity entity, boolean isSpawned, Map<Integer, EntityData<?>> properties) {
        properties.put(itemIndex, newEntityData(itemIndex, EntityDataTypes.ITEMSTACK, entity.getProperty(this)));
        if (canFloat) properties.put(5, newEntityData(5, EntityDataTypes.BOOLEAN, true));
    }
}
