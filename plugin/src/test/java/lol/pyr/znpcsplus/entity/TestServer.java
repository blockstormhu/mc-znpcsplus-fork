package lol.pyr.znpcsplus.entity;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.injector.ChannelInjector;
import com.github.retrooper.packetevents.manager.player.PlayerManager;
import com.github.retrooper.packetevents.manager.protocol.ProtocolManager;
import com.github.retrooper.packetevents.manager.server.ServerManager;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.netty.NettyManager;
import lol.pyr.znpcsplus.config.ConfigManager;
import lol.pyr.znpcsplus.interaction.ActionRegistryImpl;
import lol.pyr.znpcsplus.npc.NpcEntryImpl;
import lol.pyr.znpcsplus.npc.NpcImpl;
import lol.pyr.znpcsplus.npc.NpcTypeRegistryImpl;
import lol.pyr.znpcsplus.packets.PacketFactory;
import lol.pyr.znpcsplus.scheduling.TaskScheduler;
import lol.pyr.znpcsplus.serialization.YamlSerializer;
import lol.pyr.znpcsplus.skin.cache.MojangSkinCache;
import lol.pyr.znpcsplus.util.NpcLocation;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

/**
 * The parts of a server that npcs need, without a server. Packets are written down as text instead of being sent.
 */
public class TestServer {
    static volatile ServerVersion version = ServerVersion.V_1_8_8;
    private static final Map<String, World> WORLDS = new ConcurrentHashMap<>();

    static {
        Bukkit.setServer(proxy(Server.class, (proxy, method, args) -> {
            switch (method.getName()) {
                case "getWorld": return args[0] instanceof String ? WORLDS.get(args[0]) : null;
                case "getWorlds": return new ArrayList<>(WORLDS.values());
                case "getLogger": return Logger.getLogger("Test");
                default: return empty(method.getReturnType());
            }
        }));
        PacketEvents.setAPI(new Api());
        AtomicInteger ids = new AtomicInteger();
        EntityIds.setSource(ids::incrementAndGet);
    }

    public final List<String> packets = new CopyOnWriteArrayList<>();
    /** Entity ids whose spawn isn't done until the test completes the future */
    public final Map<Integer, CompletableFuture<Void>> heldSpawns = new ConcurrentHashMap<>();
    public final LegacyComponentSerializer text = LegacyComponentSerializer.builder().character('&').hexCharacter('#').hexColors().build();
    public final ConfigManager config;
    public final MojangSkinCache skins;
    public final EntityPropertyRegistryImpl properties;
    public final NpcTypeRegistryImpl types = new NpcTypeRegistryImpl();
    public final ActionRegistryImpl actions = new ActionRegistryImpl();
    public final TaskScheduler scheduler = new NoScheduler();
    public final PacketFactory packetFactory;
    public final YamlSerializer serializer;

    public TestServer(Path folder) {
        WORLDS.clear();
        WORLDS.put("world", world("world"));
        config = new ConfigManager(folder.toFile());
        skins = new MojangSkinCache(config, folder.resolve("skins").toFile());
        packetFactory = proxy(PacketFactory.class, (proxy, method, args) -> {
            StringBuilder packet = new StringBuilder(method.getName());
            for (int i = 1; args != null && i < args.length; i++) {
                Object arg = args[i];
                packet.append(' ').append(arg instanceof PacketEntity ? ((PacketEntity) arg).getEntityId() : arg instanceof int[] ? Arrays.toString((int[]) arg) : arg instanceof Number ? arg : "_");
            }
            packets.add(packet.toString());
            if (!CompletableFuture.class.isAssignableFrom(method.getReturnType())) return null;
            CompletableFuture<Void> held = args[1] instanceof PacketEntity ? heldSpawns.get(((PacketEntity) args[1]).getEntityId()) : null;
            return held != null ? held : CompletableFuture.completedFuture(null);
        });
        properties = new EntityPropertyRegistryImpl(skins, config);
        properties.registerTypes(packetFactory, text, scheduler);
        types.registerDefault(cast(PacketEvents.getAPI()), properties);
        actions.registerTypes(scheduler, null, text, null);
        serializer = new YamlSerializer(packetFactory, config, actions, types, properties, text);
    }

    public NpcEntryImpl npc(String id) {
        NpcImpl npc = new NpcImpl(UUID.randomUUID(), properties, config, packetFactory, text, "world", types.getByName("player"), new NpcLocation(1, 64, 1, 0, 0));
        NpcEntryImpl entry = new NpcEntryImpl(id, npc);
        entry.enableEverything();
        return entry;
    }

    public static World addWorld(String name) {
        World world = world(name);
        WORLDS.put(name, world);
        return world;
    }

    private static World world(String name) {
        return proxy(World.class, (proxy, method, args) -> {
            switch (method.getName()) {
                case "getName": return name;
                case "equals": return proxy == args[0];
                case "hashCode": return System.identityHashCode(proxy);
                default: return empty(method.getReturnType());
            }
        });
    }

    public static Player player(Location location) {
        UUID uuid = UUID.randomUUID();
        return proxy(Player.class, (proxy, method, args) -> {
            switch (method.getName()) {
                case "getUniqueId": return uuid;
                case "getWorld": return location.getWorld();
                case "getLocation": return location.clone();
                case "getEyeLocation": return location.clone().add(0, 1.62, 0);
                case "getPlayer": return proxy;
                case "equals": return proxy == args[0];
                case "hashCode": return uuid.hashCode();
                default: return empty(method.getReturnType());
            }
        });
    }

    public static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(TestServer.class.getClassLoader(), new Class<?>[]{type}, handler));
    }

    public static Object empty(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == long.class) return 0L;
        if (type == double.class) return 0D;
        if (type == float.class) return 0F;
        if (type.isPrimitive() && type != void.class) return 0;
        return null;
    }

    @SuppressWarnings("unchecked")
    private static <T> T cast(Object object) {
        return (T) object;
    }

    private static class Api extends PacketEventsAPI<Plugin> {
        @Override public boolean isLoaded() { return true; }
        @Override public void init() { }
        @Override public boolean isInitialized() { return true; }
        @Override public boolean isTerminated() { return false; }
        @Override public Plugin getPlugin() { return null; }
        @Override public ServerManager getServerManager() { return () -> version; }
        @Override public ProtocolManager getProtocolManager() { return null; }
        @Override public PlayerManager getPlayerManager() { return null; }
        @Override public NettyManager getNettyManager() { return null; }
        @Override public ChannelInjector getInjector() { return null; }
    }

    private static class NoScheduler extends TaskScheduler {
        NoScheduler() { super(null); }
        @Override public void schedulePlayerChat(Player player, String message) { }
        @Override public void schedulePlayerCommand(Player player, String command) { }
        @Override public void runSyncGlobal(Runnable runnable) { }
        @Override public void runAsyncGlobal(Runnable runnable) { }
        @Override public void runLaterAsync(Runnable runnable, long delay) { }
        @Override public void runDelayedTimerAsync(Runnable runnable, long delay, long interval) { }
        @Override public void cancelAll() { }
    }
}
