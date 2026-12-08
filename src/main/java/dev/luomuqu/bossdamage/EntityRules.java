package dev.luomuqu.bossdamage;

import java.util.List;

/** Registry IDs only: translated names and custom name tags never control exclusions. */
public final class EntityRules {
    private EntityRules() {}

    public static boolean isTrainingDummy(String id) {
        int colon = id.indexOf(':');
        String namespace = colon < 0 ? "" : id.substring(0, colon);
        String path = id.substring(colon + 1);
        return namespace.equals("dummmmmmy") || namespace.equals("dummy")
                || path.equals("target_dummy") || path.equals("training_dummy")
                || path.equals("test_dummy") || path.equals("dummy");
    }

    public static boolean matches(List<String> patterns, String id) {
        for (String pattern : patterns) {
            if (pattern.equals(id)) return true;
            if (pattern.endsWith(":*") && id.startsWith(pattern.substring(0, pattern.length() - 1))) {
                return true;
            }
        }
        return false;
    }

    public static boolean eligible(String id, boolean enabled, List<String> included,
                                   List<String> excluded, boolean detectedBoss) {
        return enabled && !isTrainingDummy(id) && !matches(excluded, id)
                && (matches(included, id) || detectedBoss);
    }
}
