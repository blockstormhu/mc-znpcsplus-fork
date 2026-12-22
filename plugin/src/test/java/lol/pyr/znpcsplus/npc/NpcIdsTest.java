package lol.pyr.znpcsplus.npc;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class NpcIdsTest {
    @ParameterizedTest
    @ValueSource(strings = {"shop", "Shop_1", "my-npc", "bolt.1", "árus", "1"})
    void normalIdsAreAccepted(String id) {
        assertTrue(NpcIds.isValid(id));
        assertTrue(NpcIds.isInsideFolder(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "../../config", "..", ".hidden", "a/b", "a\\b", "c:x", "a\nb", "end.", "a*", "con", "NUL.x", "com1"})
    void idsThatAreNoFileNamesAreRefused(String id) {
        assertFalse(NpcIds.isValid(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Shop: <Main>", "../../config", "...", "nul", "a/b"})
    void importedNamesBecomeValidIds(String name) {
        assertTrue(NpcIds.isValid(NpcIds.fromText(name)), NpcIds.fromText(name));
    }

    @ParameterizedTest
    @ValueSource(strings = {"../../config", "a/b", "..\\x", ""})
    void idsThatLeaveTheFolderAreNeverSaved(String id) {
        assertFalse(NpcIds.isInsideFolder(id));
    }
}
