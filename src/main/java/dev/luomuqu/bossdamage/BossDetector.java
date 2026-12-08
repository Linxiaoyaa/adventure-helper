package dev.luomuqu.bossdamage;

import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

final class BossDetector {
    private record Probe(Method hasBossBar, List<Field> bars) {
        boolean test(LivingEntity entity) {
            try {
                // MowzieEntity owns a bossInfo field even for ordinary mobs.
                // Respect its explicit classification instead of guessing from that field.
                if (hasBossBar != null) return Boolean.TRUE.equals(hasBossBar.invoke(entity));
                for (Field bar : bars) if (bar.get(entity) instanceof BossEvent) return true;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Explicit registry IDs remain available for unusual implementations.
            }
            return false;
        }
    }

    private static final ClassValue<Probe> PROBES = new ClassValue<>() {
        @Override protected Probe computeValue(Class<?> type) {
            Method predicate = null;
            List<Field> fields = new ArrayList<>();
            try {
                Method candidate = type.getMethod("hasBossBar");
                if (candidate.getReturnType() == boolean.class && !Modifier.isStatic(candidate.getModifiers())) {
                    predicate = candidate;
                }
            } catch (NoSuchMethodException | LinkageError ignored) {}
            for (Class<?> c = type; c != null && c != LivingEntity.class; c = c.getSuperclass()) {
                try {
                    for (Field field : c.getDeclaredFields()) {
                        if (!Modifier.isStatic(field.getModifiers()) && BossEvent.class.isAssignableFrom(field.getType())
                                && field.trySetAccessible()) fields.add(field);
                    }
                } catch (LinkageError | RuntimeException ignored) {}
            }
            return new Probe(predicate, List.copyOf(fields));
        }
    };

    static boolean isBoss(LivingEntity entity) { return PROBES.get(entity.getClass()).test(entity); }
}
