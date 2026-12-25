package net.montoyo.wd.client.devices;

import net.minecraftforge.fml.loading.FMLPaths;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.devices.Device;
import net.montoyo.wd.devices.Urls;
import net.montoyo.wd.utilities.Log;
import net.montoyo.wd.utilities.browser.WDBrowser;
import com.cinemamod.mcef.MCEFBrowser;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/** Keeps device browsers alive between openings and remembers the last page. */
public final class DeviceSessions {
    private static final Map<String, MCEFBrowser> BROWSERS = new HashMap<>();

    private DeviceSessions() {
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("webdisplays-devices.properties");
    }

    private static Properties load() {
        Properties props = new Properties();
        if (Files.exists(file())) {
            try (Reader in = Files.newBufferedReader(file(), StandardCharsets.UTF_8)) {
                props.load(in);
            } catch (IOException | IllegalArgumentException e) {
                Log.warning("Could not read saved device pages: %s", e.toString());
            }
        }
        return props;
    }

    public static MCEFBrowser get(Device device, String key) {
        return BROWSERS.computeIfAbsent(key, k -> {
            String url = WebDisplays.applyBlacklist(load().getProperty(k, Urls.HOME));
            MCEFBrowser browser = (MCEFBrowser) WDBrowser.createBrowser(url, false);
            browser.resize(device.width, device.height);
            return browser;
        });
    }

    public static void remember(String key) {
        MCEFBrowser browser = BROWSERS.get(key);
        if (browser == null)
            return;
        String url = browser.getURL();
        if (url == null || url.isEmpty())
            return;
        Properties props = load();
        props.setProperty(key, url);
        try (Writer out = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
            props.store(out, "WebDisplays devices");
        } catch (IOException e) {
            Log.warning("Could not save device pages: %s", e.toString());
        }
    }

    public static void close(String key) {
        remember(key);
        MCEFBrowser browser = BROWSERS.remove(key);
        if (browser != null)
            browser.close(true);
    }

    public static void closeAll() {
        for (String key : BROWSERS.keySet().toArray(new String[0]))
            close(key);
    }
}
