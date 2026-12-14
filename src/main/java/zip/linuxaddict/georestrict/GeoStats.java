package zip.linuxaddict.georestrict;

import java.util.EnumMap;
import java.util.Map;

public final class GeoStats {

    public final long startedAtMillis;
    public final long checks;
    public final long allowed;
    public final Map<DecisionReason, Long> byReason;
    public final long cacheHits;
    public final long cacheMisses;
    public final long gatewayErrors;
    public final long gatewayTimeouts;
    public final long lastLatencyMs;
    public final long averageLatencyMs;

    public GeoStats(long startedAtMillis, long checks, long allowed,
                    Map<DecisionReason, Long> byReason,
                    long cacheHits, long cacheMisses,
                    long gatewayErrors, long gatewayTimeouts,
                    long lastLatencyMs, long averageLatencyMs) {
        this.startedAtMillis = startedAtMillis;
        this.checks = checks;
        this.allowed = allowed;
        this.byReason = byReason == null ? new EnumMap<>(DecisionReason.class) : new EnumMap<>(byReason);
        this.cacheHits = cacheHits;
        this.cacheMisses = cacheMisses;
        this.gatewayErrors = gatewayErrors;
        this.gatewayTimeouts = gatewayTimeouts;
        this.lastLatencyMs = lastLatencyMs;
        this.averageLatencyMs = averageLatencyMs;
    }

    public long blockedBy(DecisionReason reason) {
        return byReason.getOrDefault(reason, 0L);
    }

    public double cacheHitRatePercent() {
        long total = cacheHits + cacheMisses;
        if (total <= 0) return 0.0;
        return cacheHits * 100.0 / total;
    }
}
