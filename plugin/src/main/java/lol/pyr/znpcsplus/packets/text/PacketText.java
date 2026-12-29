package lol.pyr.znpcsplus.packets.text;

import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.nbt.NBTCompound;
import com.github.retrooper.packetevents.protocol.nbt.codec.NBTCodec;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.util.adventure.AdventureSerializer;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfo;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.Optional;

/**
 * The only class that hands texts and JSON to packetevents. The jars rename the Adventure and Gson of the plugin, but in
 * the small jar packetevents belongs to the server and wants those of the server, in whatever version it has. So this
 * package keeps the real names there (see smallJar in build.gradle), and everything goes in and out as a string.
 */
public final class PacketText {
    private PacketText() {}

    private static Component read(String json) {
        return json == null ? null : AdventureSerializer.serializer().fromJson(json);
    }

    /** @param json the custom name of an entity since 1.13, or null for none */
    public static EntityData<?> customName(String json) {
        return new EntityData<>(2, EntityDataTypes.OPTIONAL_ADV_COMPONENT, Optional.ofNullable(read(json)));
    }

    public static WrapperPlayServerPlayerInfo.PlayerData playerData(String json, UserProfile profile, GameMode gameMode, int ping) {
        return new WrapperPlayServerPlayerInfo.PlayerData(read(json), profile, gameMode, ping);
    }

    public static WrapperPlayServerPlayerInfoUpdate.PlayerInfo playerInfo(String json, UserProfile profile, GameMode gameMode) {
        return new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(profile, false, 1, gameMode, read(json), null);
    }

    /** @throws IllegalArgumentException if it isn't JSON of an object */
    @SuppressWarnings("deprecation") // the static methods are missing in the Gson of old servers
    public static NBTCompound nbt(String json) {
        JsonElement element;
        try {
            element = new JsonParser().parse(json);
        } catch (JsonParseException e) {
            throw new IllegalArgumentException(e);
        }
        if (!element.isJsonObject()) throw new IllegalArgumentException("Not an object: " + json);
        return (NBTCompound) NBTCodec.jsonToNBT(element);
    }

    public static String json(NBTCompound nbt) {
        return NBTCodec.nbtToJson(nbt, true).toString();
    }

    /** @param color the name of one of the 16 colors */
    public static WrapperPlayServerTeams.ScoreBoardTeamInfo hiddenNameTeam(String color) {
        return new WrapperPlayServerTeams.ScoreBoardTeamInfo(
                Component.text(" "), null, null,
                WrapperPlayServerTeams.NameTagVisibility.NEVER,
                WrapperPlayServerTeams.CollisionRule.NEVER,
                NamedTextColor.NAMES.value(color),
                WrapperPlayServerTeams.OptionData.NONE);
    }
}
