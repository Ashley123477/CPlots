package com.ashley.cplots.client;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/** Identity-scoped to a client level; never keeps entries from another connection/dimension. */
public final class LevelScopedBoundaryCache<L, K, V> {
    private L level;
    private final Map<K, V> entries = new HashMap<>();
    public void bind(L next) {
        if (level != next) { entries.clear(); level = next; }
    }
    public void put(L owner, K key, V value) {
        bind(owner);
        entries.put(key, value);
    }
    public void remove(L owner, K key, V value) {
        if (level == owner && entries.get(key) == value) entries.remove(key);
    }
    public Collection<V> values(L owner) { bind(owner); return entries.values(); }
    public void clear(L owner) { if (level == owner) bind(null); }
    public void clear() { bind(null); }
}
