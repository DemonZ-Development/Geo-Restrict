package zip.linuxaddict.georestrict;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandHandlerTest {

    private GeoRestrictService service;
    private GeoCache cache;
    private GeoConfig config;
    private File tmpDir;
    private File configFile;
    private List<String> messages;
    private CommandHandler handler;

    @BeforeEach
    void setUp() throws Exception {
        tmpDir = File.createTempFile("geo-commands", "");
        tmpDir.delete();
        tmpDir.mkdirs();
        configFile = new File(tmpDir, "config.yml");
        Files.writeString(configFile.toPath(),
            "configVersion: " + GeoConfigConstants.CURRENT_VERSION + "\n", StandardCharsets.UTF_8);
        var log = LoggerFactory.getLogger("test");
        cache = new GeoCache(new File(tmpDir, "cache.json"), new com.google.gson.Gson(), log);
        cache.load();
        config = new GeoConfig();
        config.gatewayUrl = "http://127.0.0.1:1/";
        config.connectionTimeoutMs = 500;
        service = new GeoRestrictService(config, log, cache);
        messages = new ArrayList<>();
        handler = new CommandHandler(service, cache, configFile, (fresh, done) -> {
            service.setConfig(fresh);
            done.run();
        });
    }

    @AfterEach
    void tearDown() {
        service.shutdown();
        deleteRecursively(tmpDir);
    }

    private void deleteRecursively(File f) {
        if (f.isDirectory()) for (File c : f.listFiles()) deleteRecursively(c);
        f.delete();
    }

    private void run(String... args) {
        messages.clear();
        handler.execute(new CommandHandler.Sender() {
            @Override public boolean hasPermission(String permission) { return true; }
            @Override public void sendMessage(String message) { messages.add(message); }
        }, name -> null, args);
    }

    private String joined() {
        return String.join("\n", messages);
    }

    @Test
    void helpAndSetupExplainThemselves() {
        run("help");
        assertTrue(joined().contains("testdiscord"), joined());
        assertTrue(joined().contains("validate"), joined());
        run("setup");
        assertTrue(joined().contains("Country rules"), joined());
        assertTrue(joined().contains("Discord alerts"), joined());
    }

    @Test
    void statsAndRecentCommandsWork() {
        service.checkIp("127.0.0.1", "tester").join();
        run("stats");
        assertTrue(joined().contains("Checks:"), joined());
        run("recent");
        assertTrue(joined().contains("tester"), joined());
        run("stats", "reset");
        assertTrue(joined().contains("reset"), joined());
        run("stats");
        assertTrue(joined().contains("Checks:"), joined());
    }

    @Test
    void validateReportsOkForGeneratedConfig() {
        run("validate");
        assertTrue(joined().contains("parses OK"), joined());
    }

    @Test
    void reloadRefusesBrokenConfigAndKeepsRunningSettings() throws Exception {
        Files.writeString(configFile.toPath(), "unknownSetting: true\n", StandardCharsets.UTF_8);
        GeoConfig before = service.getConfig();
        run("reload");
        assertTrue(joined().contains("Reload refused"), joined());
        assertTrue(service.getConfig() == before);
        assertFalse(joined().contains("config reloaded"));
    }

    @Test
    void testDiscordWithoutWebhookExplainsSetup() {
        run("testdiscord");
        assertTrue(joined().contains("No Discord webhook"), joined());
    }

    @Test
    void unknownSubcommandShowsFullUsage() {
        run("bogus");
        assertTrue(joined().contains("stats"), joined());
        assertTrue(joined().contains("recent"), joined());
    }
}
