package lol.pyr.znpcsplus.user;
import lol.pyr.znpcsplus.api.interaction.InteractionAction;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class User {
    private final UUID uuid;
    private volatile long lastNpcInteraction;
    private volatile long lastNpcKnockback;
    private final Map<UUID, Long> actionCooldownEnds = new ConcurrentHashMap<>();

    public User(UUID uuid) {
        this.uuid = uuid;
    }

    public Player getPlayer() {
        return Bukkit.getPlayer(uuid);
    }

    public synchronized boolean canInteract() {
        if (System.currentTimeMillis() - lastNpcInteraction > 100L) {
            lastNpcInteraction = System.currentTimeMillis();
            return true;
        }
        return false;
    }

    public synchronized boolean canKnockback(int cooldown) {
        if (System.currentTimeMillis() - lastNpcKnockback > cooldown) {
            lastNpcKnockback = System.currentTimeMillis();
            return true;
        }
        return false;
    }

    public UUID getUuid() {
        return uuid;
    }

    public synchronized boolean actionCooldownCheck(InteractionAction action) {
        long now = System.currentTimeMillis();
        Long end = actionCooldownEnds.get(action.getUuid());
        if (end != null && now < end) return false;
        actionCooldownEnds.put(action.getUuid(), now + action.getCooldown());
        return true;
    }

    /**
     * @return true if the player still has to wait for an action, so this user can't be forgotten yet
     */
    public synchronized boolean hasActiveCooldown() {
        long now = System.currentTimeMillis();
        actionCooldownEnds.values().removeIf(end -> end <= now);
        return !actionCooldownEnds.isEmpty();
    }
}
