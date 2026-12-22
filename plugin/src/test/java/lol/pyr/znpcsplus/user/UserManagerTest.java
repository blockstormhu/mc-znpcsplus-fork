package lol.pyr.znpcsplus.user;
import lol.pyr.znpcsplus.api.interaction.InteractionType;
import lol.pyr.znpcsplus.interaction.playercommand.PlayerCommandAction;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UserManagerTest {
    private final UUID uuid = UUID.randomUUID();

    @Test
    void rejoiningDoesNotResetACooldown() {
        UserManager manager = manager();
        PlayerCommandAction action = action(60_000);
        assertTrue(manager.get(uuid).actionCooldownCheck(action));
        manager.remove(uuid);
        assertFalse(manager.get(uuid).actionCooldownCheck(action));
        assertTrue(manager.get(uuid).actionCooldownCheck(action(60_000)), "another action has its own cooldown");
    }

    @Test
    void playersWithoutACooldownAreForgotten() throws InterruptedException {
        UserManager manager = manager();
        User user = manager.get(uuid);
        assertTrue(user.actionCooldownCheck(action(1)));
        Thread.sleep(5);
        manager.remove(uuid);
        assertNotSame(user, manager.get(uuid));
    }

    private static UserManager manager() {
        return new UserManager(Collections.emptyList());
    }

    private static PlayerCommandAction action(long cooldown) {
        return new PlayerCommandAction(null, "daily", InteractionType.ANY_CLICK, cooldown, 0);
    }
}
