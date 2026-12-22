package lol.pyr.znpcsplus.parsers;
import lol.pyr.director.common.command.CommandExecutionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class NumbersTest {
    @ParameterizedTest
    @ValueSource(strings = {"NaN", "Infinity", "-Infinity", "1e999", "abc", "", "~NaN", "~x"})
    void whatIsNoPlaceIsRefused(String input) {
        assertThrows(CommandExecutionException.class, () -> Numbers.parseRelative(input, 1));
    }

    @Test
    void relativeNumbersStartAtTheCurrentOne() throws CommandExecutionException {
        assertEquals(5, Numbers.parseRelative("~", 5));
        assertEquals(3.5, Numbers.parseRelative("~-1.5", 5));
        assertEquals(-2, Numbers.parseRelative("-2", 5));
        assertThrows(CommandExecutionException.class, () -> Numbers.parseFloat("1e300"));
        assertThrows(CommandExecutionException.class, () -> Numbers.parseRelativeFloat("1e300", 0));
    }
}
