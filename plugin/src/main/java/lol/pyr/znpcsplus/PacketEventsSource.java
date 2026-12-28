package lol.pyr.znpcsplus;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.util.PEVersion;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import org.bukkit.plugin.Plugin;

/**
 * The bundled jar has a packetevents of its own, which it loads, starts and stops. The small jar uses the one of the
 * packetevents plugin, which other plugins use as well: it must not change its settings or stop it.
 */
final class PacketEventsSource {
    private static final boolean BUNDLED = PacketEvents.class.getName().startsWith("lol.pyr.");

    private static final String NOT_STARTED = "packetevents did not start. Look for its error above, and install a version of it that supports this server.";

    /** The oldest one this was tested with; older ones lack server versions that are used here */
    static final PEVersion OLDEST = new PEVersion(2, 14, 0);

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

    /** @return why packetevents can't be used, or null if it works; the plugin can do nothing without it */
    static String start(PacketEventsAPI<Plugin> packetEvents) {
        if (packetEvents == null) return NOT_STARTED;
        if (packetEvents.getVersion().isOlderThan(OLDEST)) {
            return "the packetevents plugin is too old (" + packetEvents.getVersion() + "). Install version " + OLDEST + " or newer.";
        }
        if (BUNDLED) packetEvents.init();
        return packetEvents.isInitialized() && !packetEvents.isTerminated() ? null : NOT_STARTED;
    }

    static void stop(PacketEventsAPI<Plugin> packetEvents) {
        if (BUNDLED) packetEvents.terminate();
    }
}
