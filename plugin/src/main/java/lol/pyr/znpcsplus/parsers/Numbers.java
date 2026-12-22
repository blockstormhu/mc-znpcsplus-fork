package lol.pyr.znpcsplus.parsers;
import lol.pyr.director.common.command.CommandExecutionException;

/**
 * Java reads "NaN" and "Infinity" as numbers. An npc that is moved there can't be sent to anyone.
 */
public final class Numbers {
    private Numbers() {
        throw new UnsupportedOperationException();
    }

    public static double parse(String input) throws CommandExecutionException {
        try {
            double value = Double.parseDouble(input);
            if (Double.isNaN(value) || Double.isInfinite(value)) throw new CommandExecutionException();
            return value;
        } catch (NumberFormatException exception) {
            throw new CommandExecutionException();
        }
    }

    public static float parseFloat(String input) throws CommandExecutionException {
        return toFloat(parse(input));
    }

    /**
     * @param current the value that ~ stands for, as in vanilla commands
     */
    public static double parseRelative(String input, double current) throws CommandExecutionException {
        if (!input.startsWith("~")) return parse(input);
        return input.length() == 1 ? current : current + parse(input.substring(1));
    }

    public static float parseRelativeFloat(String input, float current) throws CommandExecutionException {
        return toFloat(parseRelative(input, current));
    }

    private static float toFloat(double value) throws CommandExecutionException {
        float result = (float) value;
        if (Float.isInfinite(result)) throw new CommandExecutionException();
        return result;
    }
}
