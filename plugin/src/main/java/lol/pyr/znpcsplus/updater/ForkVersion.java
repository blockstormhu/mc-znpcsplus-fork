package lol.pyr.znpcsplus.updater;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A version of this fork: the upstream version plus our build number, for example 2.1.0-bs.1.
 */
public final class ForkVersion implements Comparable<ForkVersion> {
    private static final Pattern PATTERN = Pattern.compile("v?(\\d{1,6})\\.(\\d{1,6})\\.(\\d{1,6})-bs\\.(\\d{1,6})(?:-rc\\.(\\d{1,6}))?");

    private final int[] parts = new int[5];

    private ForkVersion(Matcher matcher) {
        for (int i = 0; i < 4; i++) parts[i] = Integer.parseInt(matcher.group(i + 1));
        // A release candidate comes before its release
        parts[4] = matcher.group(5) == null ? Integer.MAX_VALUE : Integer.parseInt(matcher.group(5));
    }

    /**
     * @return null if the text isn't a version of this fork, for example in a development build
     */
    public static ForkVersion parse(String text) {
        Matcher matcher = PATTERN.matcher(text);
        return matcher.matches() ? new ForkVersion(matcher) : null;
    }

    @Override
    public int compareTo(ForkVersion other) {
        for (int i = 0; i < parts.length; i++) {
            int result = Integer.compare(parts[i], other.parts[i]);
            if (result != 0) return result;
        }
        return 0;
    }
}
