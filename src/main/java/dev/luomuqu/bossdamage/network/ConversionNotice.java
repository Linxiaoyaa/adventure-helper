package dev.luomuqu.bossdamage.network;

import java.util.UUID;

/** A source conversion, not proof that the boss accepted the hit or lost health. */
public record ConversionNotice(int entityId, UUID uuid, String dimension, String entityType,
                               String displayName, String originalType) {}
