package zip.linuxaddict.georestrict.bungee;

import net.md_5.bungee.api.CommandSender;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.event.LoginEvent;
import net.md_5.bungee.api.event.PostLoginEvent;
import net.md_5.bungee.api.plugin.Command;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.api.plugin.Plugin;
import net.md_5.bungee.event.EventHandler;
import org.bstats.bungeecord.Metrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zip.linuxaddict.georestrict.CommandHandler;
import zip.linuxaddict.georestrict.ConfigLoader;
import zip.linuxaddict.georestrict.GeoCache;
import zip.linuxaddict.georestrict.GeoConfig;
import zip.linuxaddict.georestrict.GeoRestrictService;
import zip.linuxaddict.georestrict.PluginInfo;
import zip.linuxaddict.georestrict.StartupMessages;
import zip.linuxaddict.georestrict.UpdateChecker;
import zip.linuxaddict.georestrict.api.GeoRestrictAPI;

import java.io.File;
import java.time.LocalDate;
import java.util.concurrent.TimeUnit;

public class GeoRestrictBungeePlugin extends Plugin implements Listener {
    private GeoRestrictService service;
    private GeoConfig config;
    private GeoCache cache;
    private UpdateChecker updateChecker;
    private CommandHandler command;
    private Logger log;

    @Override
    public void onEnable() {
        log = LoggerFactory.getLogger("GeoRestrict");
        log.info("GeoRestrict v{} starting...", PluginInfo.VERSION);

        new Metrics(this, PluginInfo.BSTATS_BUNGEE);

        File configFile = new File(getDataFolder(), "config.yml");
        config = ConfigLoader.load(configFile);

        File cacheFile = new File(getDataFolder(), "geo_cache.json");
        cache = new GeoCache(cacheFile, new com.google.gson.Gson(), log);
        cache.load();

        service = new GeoRestrictService(config, log, cache);
        GeoRestrictAPI.register(service, cache);
        getProxy().getPluginManager().registerListener(this, this);

        command = new CommandHandler(service, cache, configFile, this::applyConfig);
        registerCommand();
        startConfigWatcher(configFile);
        startUpdateChecker();
        startCacheMaintenance();
        log.info("GeoRestrict enabled.");
        log.info(PluginInfo.COMMUNITY_MESSAGE);
        log.info(PluginInfo.FEEDBACK_MESSAGE);
        StartupMessages.build(config, getDataFolder(), LocalDate.now()).forEach(log::info);
    }

    @SuppressWarnings("PMD.UnusedPrivateMethod")
    private void applyConfig(GeoConfig fresh, Runnable done) {
        this.config = fresh;
        service.setConfig(fresh);
        done.run();
    }

    private void registerCommand() {
        getProxy().getPluginManager().registerCommand(this, new Command("georestrict", "georestrict.admin") {
            @Override
            public void execute(CommandSender sender, String[] args) {
                String[] a = args == null ? new String[0] : args;
                command.execute(
                    new CommandHandler.Sender() {
                        @Override public boolean hasPermission(String p) { return sender.hasPermission(p); }
                        @Override public void sendMessage(String m) {
                            sender.sendMessage(TextComponent.fromLegacyText(CommandHandler.legacy(m)));
                        }
                    },
                    name -> {
                        ProxiedPlayer online = getProxy().getPlayer(name);
                        return online == null ? null : online.getAddress().getAddress().getHostAddress();
                    },
                    a
                );
            }
        });
    }

    private void startConfigWatcher(File configFile) {
        getProxy().getScheduler().schedule(this, new Runnable() {
            private long lastModified = configFile.lastModified();
            @Override public void run() {
                long now = configFile.lastModified();
                if (now > lastModified) {
                    lastModified = now;
                    log.info("Config changed, reloading...");
                    ConfigLoader.LoadResult loaded = ConfigLoader.tryLoad(configFile);
                    if (!loaded.parseOk) {
                        log.error("Config reload refused ({}); keeping current settings. Fix config.yml.", loaded.error);
                        return;
                    }
                    applyConfig(loaded.config, () -> log.info("Config reloaded."));
                }
            }
        }, 5, 5, TimeUnit.SECONDS);
    }

    private void startUpdateChecker() {
        if (!config.updateCheck) return;
        updateChecker = new UpdateChecker(PluginInfo.VERSION, PluginInfo.MODRINTH_PROJECT,
            "bungeecord", null, config.updateSource);
        getProxy().getScheduler().schedule(this, () ->
            updateChecker.checkForUpdate().thenAccept(latest -> {
                if (latest != null) log.info("Update available: {}", latest);
            }), 5, 6 * 60 * 60, TimeUnit.SECONDS);
    }

    private void startCacheMaintenance() {
        getProxy().getScheduler().schedule(this,
            () -> cache.purgeExpired(config.cacheTtlDays),
            5 * 60, 6 * 60 * 60, TimeUnit.SECONDS);
    }

    @Override
    public void onDisable() {
        GeoRestrictAPI.unregister();
        getProxy().getScheduler().cancel(this);
        if (service != null) service.shutdown();
        if (cache != null) {
            cache.shutdown();
            cache.save();
        }
        if (log != null) log.info("GeoRestrict disabled.");
    }

    @EventHandler
    public void onLogin(LoginEvent event) {
        event.registerIntent(this);
        String ip = event.getConnection().getAddress().getAddress().getHostAddress();
        String name = event.getConnection().getName();
        java.util.UUID uuid = event.getConnection().getUniqueId();
        try {
            service.checkIp(ip, name, uuid, false).whenComplete((result, error) -> {
                try {
                    if (error != null) {
                        log.error("Lookup error for {}: {}", name, error.getMessage());
                        if (config.blockOnLookupFailure) {
                            event.setCancelled(true);
                            event.setCancelReason(TextComponent.fromLegacyText(
                                CommandHandler.legacy(GeoRestrictService.applyPlaceholders(
                                    config.kickMessageLookupFailure, null, name))));
                        }
                        return;
                    }
                    if (!result.allowed) {
                        event.setCancelled(true);
                        event.setCancelReason(TextComponent.fromLegacyText(
                            CommandHandler.legacy(result.reason == null ? "Connection rejected." : result.reason)));
                    }
                } finally {
                    event.completeIntent(this);
                }
            });
        } catch (Exception e) {
            log.error("Lookup failed for {}", name, e);
            event.completeIntent(this);
        }
    }

    @EventHandler
    public void onPostLogin(PostLoginEvent event) {
        ProxiedPlayer player = event.getPlayer();
        if (updateChecker != null && updateChecker.isUpdateAvailable()
            && player.hasPermission("georestrict.admin")) {
            player.sendMessage(TextComponent.fromLegacyText(CommandHandler.legacy(
                "&7[&bGeoRestrict&7] Update available: &b" + updateChecker.getLatestVersion())));
        }
        boolean adminsOnly = config.events == null || config.events.wishAdminsOnly;
        if (!adminsOnly || player.hasPermission("georestrict.admin")) {
            StartupMessages.chatWish(config, LocalDate.now(), player.getName())
                .ifPresent(wish -> player.sendMessage(
                    TextComponent.fromLegacyText(CommandHandler.legacy(wish))));
        }
    }

    public GeoRestrictService getService() {
        return service;
    }

    public GeoCache getCache() {
        return cache;
    }
}