package lol.pyr.znpcsplus.user;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class UserManager {
    private final Map<UUID, User> userMap = new ConcurrentHashMap<>();

    public UserManager() {
        this(Bukkit.getOnlinePlayers());
    }

    UserManager(Collection<? extends Player> players) {
        players.forEach(this::get);
    }

    public User get(Player player) {
        return get(player.getUniqueId());
    }

    public User get(UUID uuid) {
        return userMap.computeIfAbsent(uuid, User::new);
    }

    public void remove(Player player) {
        remove(player.getUniqueId());
    }

    /**
     * Forgets a player that left, unless an action is still on cooldown: rejoining must not reset it.
     */
    public void remove(UUID uuid) {
        userMap.computeIfPresent(uuid, (id, user) -> user.hasActiveCooldown() ? user : null);
    }

    /**
     * Forgets the players that left while an action was on cooldown, once it is over.
     */
    public void removeExpired() {
        for (UUID uuid : userMap.keySet()) if (Bukkit.getPlayer(uuid) == null) remove(uuid);
    }

    public void shutdown() {
        userMap.clear();
    }
}
