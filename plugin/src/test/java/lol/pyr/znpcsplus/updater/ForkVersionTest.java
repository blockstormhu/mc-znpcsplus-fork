package lol.pyr.znpcsplus.updater;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ForkVersionTest {
    @Test
    void versionsAreOrdered() {
        String[] ordered = {"2.1.0-bs.1-rc.1", "v2.1.0-bs.1", "2.1.0-bs.2", "2.1.0-bs.10", "2.2.0-bs.1", "v10.0.0-bs.1"};
        for (int i = 1; i < ordered.length; i++) {
            assertTrue(ForkVersion.parse(ordered[i]).compareTo(ForkVersion.parse(ordered[i - 1])) > 0, ordered[i]);
        }
        assertEquals(0, ForkVersion.parse("v2.1.0-bs.1").compareTo(ForkVersion.parse("2.1.0-bs.1")));
    }

    @Test
    void otherVersionsAreNotCompared() {
        for (String text : new String[]{"2.1.0", "2.1.0-SNAPSHOT", "2.1.0-bs.0-dev", "", "99999999999.0.0-bs.1"}) assertNull(ForkVersion.parse(text), text);
    }
}
