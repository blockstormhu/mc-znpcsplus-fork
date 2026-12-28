package lol.pyr.znpcsplus;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import org.bukkit.plugin.Plugin;

/**
 * The bundled jar has a packetevents of its own, which it loads, starts and stops. The small jar uses the one of the
 * packetevents plugin, which other plugins use as well: it must not change its settings or stop it.
 */
final class PacketEventsSource {
    private static final boolean BUNDLED = PacketEvents.class.getName().startsWith("lol.pyr.");

    private PacketEventsSource() {}

    @SuppressWarnings("unchecked")
    static PacketEventsAPI<Plugin> load(Plugin owner) {
        if (BUNDLED) {
            PacketEventsAPI<Plugin> own = SpigotPacketEventsBuilder.build(owner);
            PacketEvents.setAPI(own);
            own.getSettings().checkForUpdates(false);
            own.load();
        }
        return (PacketEventsAPI<Plugin>) PacketEvents.getAPI();
    }

    /** @return whether packetevents works; the plugin can do nothing without it */
    static boolean start(PacketEventsAPI<Plugin> packetEvents) {
        if (BUNDLED) packetEvents.init();
        return packetEvents.isInitialized() && !packetEvents.isTerminated();
    }

    static void stop(PacketEventsAPI<Plugin> packetEvents) {
        if (BUNDLED) packetEvents.terminate();
    }
}
