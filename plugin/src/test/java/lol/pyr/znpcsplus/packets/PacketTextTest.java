package lol.pyr.znpcsplus.packets;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import lol.pyr.znpcsplus.entity.TestServer;
import lol.pyr.znpcsplus.packets.text.PacketText;
import lol.pyr.znpcsplus.util.NamedColor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PacketTextTest {
    private static final Component NAME = Component.text("Shop ", NamedTextColor.GOLD, TextDecoration.BOLD)
            .append(Component.text("\"új\" {áru}\\", TextColor.color(0x12ab34)));

    @BeforeEach
    void server(@TempDir Path folder) {
        new TestServer(folder);
        assertNotNull(PacketEvents.getAPI());
    }

    @Test
    void aTextArrivesAsItWasWritten() {
        String json = GsonComponentSerializer.gson().serialize(NAME);
        UserProfile profile = new UserProfile(new UUID(1, 2), "1");

        assertEquals(Optional.of(NAME.compact()), ((Optional<?>) PacketText.customName(json).getValue()).map(text -> ((Component) text).compact()));
        assertEquals(NAME.compact(), PacketText.playerData(json, profile, GameMode.CREATIVE, 1).getDisplayName().compact());
        assertEquals(NAME.compact(), PacketText.playerInfo(json, profile, GameMode.CREATIVE).getDisplayName().compact());
        assertEquals(Optional.empty(), PacketText.customName(null).getValue());
    }

    @Test
    void theDataOfAnItemStaysTheSame() {
        String json = "{\"Count\":3,\"display\":{\"Name\":\"\\\"új\\\"\"}}";
        assertEquals(PacketText.nbt(json), PacketText.nbt(PacketText.json(PacketText.nbt(json))));
        assertEquals(3, PacketText.nbt(json).getNumberTagOrNull("Count").getAsInt());
        for (String wrong : new String[] {"{{", "", "[1]", "3"}) assertThrows(IllegalArgumentException.class, () -> PacketText.nbt(wrong), wrong);
    }

    @Test
    void everyGlowColorHasATeamColor() {
        for (NamedColor color : NamedColor.values()) {
            assertEquals(color.name().toLowerCase(), String.valueOf(PacketText.hiddenNameTeam(color.name().toLowerCase()).getColor()));
        }
    }
}
