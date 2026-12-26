package com.unsa.gs.globalstore.client;

import com.unsa.gs.globalstore.economy.ItemQuote;
import java.util.LinkedHashMap;

/** Main-thread hover requests. A serial is never reused, even after joining another world. */
final class HoverQuotes {
    private static final int LIMIT = 64;
    private static final long INTERVAL = 1_000, EXPIRY = 3_000, MIN_GAP = 120;
    private static final class Entry {
        long serial, sent, received;
        ItemQuote quote;
    }
    private final LinkedHashMap<String, Entry> entries = new LinkedHashMap<>(LIMIT, 0.75f, true);
    private long serial;
    private long earliest = Long.MIN_VALUE;

    long request(String item, long now) {
        if (now < earliest) return 0;
        Entry entry = entries.computeIfAbsent(item, key -> new Entry());
        if (entry.serial != 0 && now - entry.sent < EXPIRY) return 0;
        if (entry.quote != null && now - entry.received < INTERVAL) return 0;
        if (entries.size() > LIMIT) entries.remove(entries.keySet().iterator().next());
        earliest = now + MIN_GAP;
        entry.sent = now;
        entry.serial = ++serial;
        return entry.serial;
    }

    void accept(long id, ItemQuote quote, long now) {
        if (id == 0) return;
        for (Entry entry : entries.values()) {
            if (entry.serial != id) continue;
            entry.serial = 0;
            if (now - entry.sent < EXPIRY) {
                entry.quote = quote;
                entry.received = now;
            }
            return;
        }
    }

    ItemQuote get(String item, long now) {
        Entry entry = entries.get(item);
        return entry == null || now - entry.received >= EXPIRY ? null : entry.quote;
    }

    void clear() {
        entries.clear();
        earliest = Long.MIN_VALUE;
    }
}