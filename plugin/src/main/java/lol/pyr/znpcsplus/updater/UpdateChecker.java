package lol.pyr.znpcsplus.updater;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.logging.Logger;

/**
 * Looks for new releases of this fork. Upstream's releases don't have the changes of the fork, so they are not offered.
 */
public class UpdateChecker extends BukkitRunnable {
    private final static Logger logger = Logger.getLogger("ZNPCsPlus Update Checker");
    private final static String LATEST_RELEASE = "https://api.github.com/repos/blockstormhu/mc-znpcsplus-fork/releases/latest";
    public final static String DOWNLOAD_LINK = "https://github.com/blockstormhu/mc-znpcsplus-fork/releases/latest";
    public final static long INTERVAL_TICKS = 6 * 60 * 60 * 20L;

    private final PluginDescriptionFile info;
    private volatile Status status = Status.UNKNOWN;
    private volatile String newestVersion = "N/A";

    public UpdateChecker(PluginDescriptionFile info) {
        this.info = info;
    }

    public void run() {
        ForkVersion current = ForkVersion.parse(info.getVersion());
        if (current == null) return; // Development build
        String found;
        try {
            found = fetchLatestVersion();
        } catch (IOException | RuntimeException exception) {
            logger.warning("Failed to check for updates: " + exception.getMessage());
            return;
        }
        ForkVersion latest = found == null ? null : ForkVersion.parse(found);
        if (latest == null) return;
        newestVersion = found.startsWith("v") ? found.substring(1) : found;
        status = latest.compareTo(current) > 0 ? Status.UPDATE_NEEDED : Status.LATEST_VERSION;
        if (status == Status.UPDATE_NEEDED) notifyConsole();
    }

    private String fetchLatestVersion() throws IOException {
        HttpURLConnection request = (HttpURLConnection) new URL(LATEST_RELEASE).openConnection();
        try {
            request.setRequestProperty("Accept", "application/vnd.github+json");
            request.setRequestProperty("User-Agent", "ZNPCsPlus");
            request.setConnectTimeout(5_000);
            request.setReadTimeout(5_000);
            int code = request.getResponseCode();
            if (code == HttpURLConnection.HTTP_NOT_FOUND) return null; // No release yet
            if (code != HttpURLConnection.HTTP_OK) throw new IOException("HTTP response code " + code);
            try (InputStreamReader reader = new InputStreamReader(request.getInputStream(), StandardCharsets.UTF_8)) {
                JsonObject release = JsonParser.parseReader(reader).getAsJsonObject();
                return release.get("tag_name").getAsString();
            }
        } finally {
            request.disconnect();
        }
    }

    private void notifyConsole() {
        logger.warning("Version " + getLatestVersion() + " of " + info.getName() + " is available now!");
        logger.warning("Download it at " + UpdateChecker.DOWNLOAD_LINK);
    }

    public Status getStatus() {
        return status;
    }

    public String getLatestVersion() {
        return newestVersion;
    }

    public enum Status {
        UNKNOWN, LATEST_VERSION, UPDATE_NEEDED
    }
}
