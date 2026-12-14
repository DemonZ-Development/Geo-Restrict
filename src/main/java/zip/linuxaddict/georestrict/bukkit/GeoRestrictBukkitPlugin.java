package zip.linuxaddict.georestrict.bukkit;

import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bstats.charts.SingleLineChart;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zip.linuxaddict.georestrict.CommandHandler;
import zip.linuxaddict.georestrict.ConfigLoader;
import zip.linuxaddict.georestrict.DecisionReason;
import zip.linuxaddict.georestrict.GeoCache;
import zip.linuxaddict.georestrict.GeoConfig;
import zip.linuxaddict.georestrict.GeoRestrictService;
import zip.linuxaddict.georestrict.PluginInfo;
import zip.linuxaddict.georestrict.StartupMessages;
import zip.linuxaddict.georestrict.UpdateChecker;
import zip.linuxaddict.georestrict.api.GeoRestrictAPI;
import zip.linuxaddict.georestrict.scheduler.BukkitTaskScheduler;
import zip.linuxaddict.georestrict.scheduler.FoliaTaskScheduler;
import zip.linuxaddict.georestrict.scheduler.TaskScheduler;

import java.io.File;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public class GeoRestrictBukkitPlugin extends JavaPlugin implements Listener {
    private static final long PENDING_CHECK_TTL_MS = 300_000L;

    private GeoRestrictService service;
    private GeoConfig config;
    private GeoCache cache;
    private TaskScheduler scheduler;
    private UpdateChecker updateChecker;
    private CommandHandler command;
    private Logger log;
    private final Map<UUID, PendingCheck> pendingChecks = new ConcurrentHashMap<>();
    private final AtomicLong connectionCount = new AtomicLong();

    @Override
    public void onEnable() {
        log = LoggerFactory.getLogger("GeoRestrict");
        log.info("GeoRestrict v{} starting...", PluginInfo.VERSION);

        scheduler = createScheduler();

        File configFile = new File(getDataFolder(), "config.yml");
        config = ConfigLoader.load(configFile);

        File cacheFile = new File(getDataFolder(), "geo_cache.json");
        cache = new GeoCache(cacheFile, new com.google.gson.Gson(), log);
        cache.load();

        service = new GeoRestrictService(config, log, cache);
        GeoRestrictAPI.register(service, cache);
        getServer().getServicesManager().register(GeoRestrictService.class, service, this, ServicePriority.Normal);
        getServer().getPluginManager().registerEvents(this, this);

        Metrics metrics = new Metrics(this, PluginInfo.BSTATS_BUKKIT);
        metrics.addCustomChart(new SingleLineChart("connections", () -> (int) connectionCount.getAndSet(0)));
        metrics.addCustomChart(new SimplePie("country_mode", () -> config.countryMode.name().toLowerCase()));
        metrics.addCustomChart(new SimplePie("vpn_check", () -> config.vpnCheckEnabled ? "enabled" : "disabled"));

        command = new CommandHandler(service, cache, configFile, this::applyConfig);
        registerCommand();
        startConfigWatcher(configFile);
        startUpdateChecker();
        startCacheMaintenance();
        startPendingCheckPruning();
        log.info("GeoRestrict enabled.");
        log.info(PluginInfo.COMMUNITY_MESSAGE);
        log.info(PluginInfo.FEEDBACK_MESSAGE);
    }

    @SuppressWarnings("PMD.UnusedPrivateMethod")
    private void applyConfig(GeoConfig fresh, Runnable done) {
        this.config = fresh;
        service.setConfig(fresh);
        done.run();
    }

    private void registerCommand() {
        PluginCommand cmd = getCommand("georestrict");
        if (cmd == null) {
            log.warn("Command 'georestrict' is missing from plugin.yml");
            return;
        }
        cmd.setExecutor((sender, bukkitCmd, label, args) -> {
            String[] resolved = args == null ? new String[0] : args;
            Player player = sender instanceof Player ? (Player) sender : null;
            return command.execute(
                new CommandHandler.Sender() {
                    @Override public boolean hasPermission(String p) { return sender.hasPermission(p); }
                    @Override public void sendMessage(String m) { sender.sendMessage(CommandHandler.legacy(m)); }
                },
                name -> {
                    if (player != null && name.equalsIgnoreCase(player.getName())) {
                        return player.getAddress().getAddress().getHostAddress();
                    }
                    Player online = getServer().getPlayer(name);
                    return online == null ? null : online.getAddress().getAddress().getHostAddress();
                },
                resolved
            );
        });
        cmd.setTabCompleter((sender, command, alias, args) -> {
            if (args.length == 1) {
                String prefix = args[0].toLowerCase(java.util.Locale.ROOT);
                java.util.List<String> subs = java.util.Arrays.asList(
                    "check", "stats", "recent", "validate", "testdiscord", "setup", "help",
                    "purgecache", "cachestats", "reload");
                java.util.List<String> out = new java.util.ArrayList<>();
                for (String sub : subs) if (sub.startsWith(prefix)) out.add(sub);
                return out;
            }
            if (args.length == 2 && args[0].equalsIgnoreCase("check")) {
                String prefix = args[1].toLowerCase(java.util.Locale.ROOT);
                java.util.List<String> out = new java.util.ArrayList<>();
                for (Player online : getServer().getOnlinePlayers()) {
                    if (online.getName().toLowerCase(java.util.Locale.ROOT).startsWith(prefix)) {
                        out.add(online.getName());
                    }
                }
                return out;
            }
            if (args.length == 2 && args[0].equalsIgnoreCase("stats")) {
                return "reset".startsWith(args[1].toLowerCase(java.util.Locale.ROOT))
                    ? java.util.Collections.singletonList("reset") : java.util.Collections.emptyList();
            }
            if (args.length == 2 && args[0].equalsIgnoreCase("recent")) {
                return java.util.Arrays.asList("5", "10", "20", "50");
            }
            return java.util.Collections.emptyList();
        });
    }

    private void startConfigWatcher(File configFile) {
        scheduler.runTimerAsync(this, new Runnable() {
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
        }, 100L, 100L);
    }

    private void startUpdateChecker() {
        if (!config.updateCheck) return;
        String platform = "paper";
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            platform = "folia";
        } catch (ClassNotFoundException ignored) {
        }
        String mcVersion = null;
        String bukkitVersion = getServer().getBukkitVersion();
        if (bukkitVersion != null) {
            String candidate = bukkitVersion.split("-", 2)[0].trim();
            if (candidate.matches("[0-9]+(\\.[0-9]+)+")) mcVersion = candidate;
        }
        updateChecker = new UpdateChecker(PluginInfo.VERSION, PluginInfo.MODRINTH_PROJECT,
            platform, mcVersion, config.updateSource);
        scheduler.runTimerAsync(this, () ->
            updateChecker.checkForUpdate().thenAccept(latest -> {
                if (latest != null) log.info("Update available: {}", latest);
            }), 100L, 432000L);
    }

    private void startCacheMaintenance() {
        scheduler.runTimerAsync(this, () -> cache.purgeExpired(config.cacheTtlDays), 6000L, 216000L);
    }

    private void startPendingCheckPruning() {
        scheduler.runTimerAsync(this, () -> {
            long cutoff = System.currentTimeMillis() - PENDING_CHECK_TTL_MS;
            pendingChecks.entrySet().removeIf(entry -> entry.getValue().isExpired(cutoff));
        }, 1200L, 1200L);
    }

    @Override
    public void onDisable() {
        GeoRestrictAPI.unregister();
        if (getServer() != null && getServer().getServicesManager() != null && service != null) {
            getServer().getServicesManager().unregister(service);
        }
        pendingChecks.clear();
        if (scheduler != null) scheduler.cancelAll(this);
        if (service != null) service.shutdown();
        if (cache != null) {
            cache.shutdown();
            cache.save();
        }
        if (log != null) log.info("GeoRestrict disabled.");
    }

    @EventHandler
    public void onAsyncLogin(AsyncPlayerPreLoginEvent event) {
        String ip = event.getAddress().getHostAddress();
        String name = event.getName();
        UUID uuid = event.getUniqueId();

        try {
            connectionCount.incrementAndGet();
            GeoRestrictService.CheckResult result = service.checkIp(ip, name, uuid, false).join();
            pendingChecks.put(uuid, new PendingCheck(result, System.currentTimeMillis()));
        } catch (Exception e) {
            log.error("Lookup failed during login for {}", name, e);
            if (config.blockOnLookupFailure) {
                GeoRestrictService.CheckResult result = new GeoRestrictService.CheckResult(
                    false, GeoRestrictService.applyPlaceholders(config.kickMessageLookupFailure, null, name),
                    null, DecisionReason.LOOKUP_FAILED, "lookup error during login");
                pendingChecks.put(uuid, new PendingCheck(result, System.currentTimeMillis()));
            }
        }
    }

    @EventHandler
    public void onPlayerLogin(PlayerLoginEvent event) {
        PendingCheck pending = pendingChecks.remove(event.getPlayer().getUniqueId());
        if (event.getResult() != PlayerLoginEvent.Result.ALLOWED) return;
        if (event.getPlayer().isOp() || event.getPlayer().hasPermission("georestrict.bypass")) return;

        GeoRestrictService.CheckResult result = pending == null
            ? service.checkLocalIp(event.getAddress().getHostAddress(), event.getPlayer().getName(),
                event.getPlayer().getUniqueId(), false)
            : pending.result;
        if (result == null || result.allowed) return;
        String reason = result.reason == null ? "Connection rejected." : result.reason;
        event.disallow(PlayerLoginEvent.Result.KICK_OTHER, reason);
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (updateChecker != null && updateChecker.isUpdateAvailable()
            && player.hasPermission("georestrict.admin")) {
            player.sendMessage(CommandHandler.legacy(
                "&7[&bGeoRestrict&7] Update available: &b" + updateChecker.getLatestVersion()));
        }
        boolean adminsOnly = config.events == null || config.events.wishAdminsOnly;
        if (!adminsOnly || player.hasPermission("georestrict.admin")) {
            StartupMessages.chatWish(config, LocalDate.now(), player.getName())
                .ifPresent(wish -> player.sendMessage(CommandHandler.legacy(wish)));
        }
    }

    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        if (event.getType() != ServerLoadEvent.LoadType.STARTUP) return;
        StartupMessages.build(config, getDataFolder(), LocalDate.now()).forEach(log::info);
    }

    public static TaskScheduler createScheduler() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return new FoliaTaskScheduler();
        } catch (ClassNotFoundException e) {
            return new BukkitTaskScheduler();
        } catch (NoClassDefFoundError e) {
            return new BukkitTaskScheduler();
        }
    }

    private static final class PendingCheck {
        private final GeoRestrictService.CheckResult result;
        private final long createdAt;

        private PendingCheck(GeoRestrictService.CheckResult result, long createdAt) {
            this.result = result;
            this.createdAt = createdAt;
        }

        boolean isExpired(long cutoffMillis) {
            return createdAt < cutoffMillis;
        }
    }

    public GeoRestrictService getService() {
        return service;
    }

    public GeoCache getCache() {
        return cache;
    }
}
