package com.ashley.cplots.api.util.helper;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Optional;
public final class ModCompat {
    private static final Map<String, Optional<Class<?>>> TYPES = new ConcurrentHashMap<>();
    public static boolean isInstance(Object object, String name) {
        if (object == null) return false;
        return TYPES.computeIfAbsent(name, key -> {
            try { return Optional.of(Class.forName(key, false, ModCompat.class.getClassLoader())); }
            catch (ClassNotFoundException | LinkageError ignored) { return Optional.empty(); }
        }).map(type -> type.isInstance(object)).orElse(false);
    }
}
