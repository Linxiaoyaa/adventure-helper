package dev.luomuqu.bossdamage.client;

import dev.luomuqu.bossdamage.network.ConversionNotice;

/** Client-thread state with an injectable clock for bounded lifetime and world-change tests. */
public final class HudState {
    private ConversionNotice latest;
    private long receivedAt;

    public void accept(ConversionNotice notice, long now) { latest = notice; receivedAt = now; }
    public ConversionNotice recent(long now, long durationMillis, String dimension) {
        if (latest == null || now < receivedAt || now - receivedAt >= durationMillis
                || !latest.dimension().equals(dimension)) return null;
        return latest;
    }
    public void clear() { latest = null; receivedAt = 0; }
}
