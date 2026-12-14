package zip.linuxaddict.georestrict;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public final class DecisionLog {

    public static final class RecentDecision {
        public final long timestampMillis;
        public final String playerName;
        public final String ip;
        public final String countryCode;
        public final String asn;
        public final boolean allowed;
        public final DecisionReason reason;
        public final boolean fromCache;

        public RecentDecision(long timestampMillis, String playerName, String ip,
                              String countryCode, String asn, boolean allowed,
                              DecisionReason reason, boolean fromCache) {
            this.timestampMillis = timestampMillis;
            this.playerName = playerName;
            this.ip = ip;
            this.countryCode = countryCode;
            this.asn = asn;
            this.allowed = allowed;
            this.reason = reason == null ? DecisionReason.UNKNOWN : reason;
            this.fromCache = fromCache;
        }
    }

    private final Deque<RecentDecision> decisions = new ArrayDeque<>();
    private int capacity;

    public DecisionLog(int capacity) {
        this.capacity = Math.max(0, capacity);
    }

    public synchronized void setCapacity(int newCapacity) {
        capacity = Math.max(0, newCapacity);
        trim();
    }

    public synchronized int capacity() {
        return capacity;
    }

    public synchronized void record(RecentDecision decision) {
        if (capacity <= 0 || decision == null) return;
        decisions.addLast(decision);
        trim();
    }

    public synchronized List<RecentDecision> recent(int limit) {
        List<RecentDecision> out = new ArrayList<>();
        java.util.Iterator<RecentDecision> it = decisions.descendingIterator();
        while (it.hasNext() && out.size() < Math.max(0, limit)) {
            out.add(it.next());
        }
        return out;
    }

    public synchronized int size() {
        return decisions.size();
    }

    public synchronized void clear() {
        decisions.clear();
    }

    private void trim() {
        while (decisions.size() > capacity) {
            decisions.pollFirst();
        }
    }
}
