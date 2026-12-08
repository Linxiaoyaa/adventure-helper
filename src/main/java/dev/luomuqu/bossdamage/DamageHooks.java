package dev.luomuqu.bossdamage;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import dev.luomuqu.bossdamage.network.DamageNetwork;
import net.minecraft.server.level.ServerPlayer;

/** Called before entity-specific rejection, without recursively calling hurt or changing health. */
public final class DamageHooks {
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();
    private DamageHooks() {}

    public static DamageSource normalize(Object instance, DamageSource incoming) {
        if (incoming == null) return null;
        DamageSource original = incoming instanceof ConvertedSource converted ? converted.original : incoming;
        LivingEntity target = livingTarget(instance);
        DamageConfig config = DamageConfig.current();
        if (target == null || !config.enabled || target instanceof Player || target.m_9236_().f_46443_) return original;
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(target.m_6095_());
        if (key == null) return original;
        String id = key.toString();
        // Hard exclusion runs before auto-detection, explicit inclusions, and idempotence.
        if (EntityRules.isTrainingDummy(id) || EntityRules.matches(config.excludedEntities, id)) return original;
        boolean detected = !EntityRules.matches(config.includedEntities, id)
                && config.autoDetectBossBars && BossDetector.isBoss(target);
        if (!EntityRules.eligible(id, config.enabled, config.includedEntities, config.excludedEntities, detected)) return original;
        if (incoming instanceof ConvertedSource converted && converted.target == target) return incoming;
        if (original.m_269533_(DamageTypeTags.f_268738_)) return original; // BYPASSES_INVULNERABILITY

        Entity attacker = original.m_7639_();
        if (!(attacker instanceof LivingEntity)) {
            Entity direct = original.m_7640_();
            if (direct instanceof Projectile projectile) attacker = projectile.m_19749_();
        }
        if (!(attacker instanceof LivingEntity living) || attacker == target) return original;
        if (config.playerAttacksOnly && !(attacker instanceof Player)) return original;
        String type = original.m_269150_().m_203543_().map(k -> k.m_135782_().toString()).orElse("");
        if (type.equals("minecraft:player_attack") || type.equals("minecraft:mob_attack")
                || type.equals("minecraft:mob_attack_no_aggro")) return original;

        DamageSource melee = attacker instanceof Player player
                ? target.m_269291_().m_269075_(player) : target.m_269291_().m_269333_(living);
        if (config.debugLogging && LOGGED.size() < 2048 && LOGGED.add(id + " <- " + type)) {
            BossDamageCompat.LOGGER.info("{} <- {} converted to attributed melee; incoming amount unchanged", id, type);
        }
        return new ConvertedSource(melee, original, target);
    }

    /** Adjust only a long-range rejection threshold, never the entity's actual distance or AI. */
    public static double rangeLimit(double originalLimit, Object instance, DamageSource source) {
        if (DamageConfig.current().enabled && DamageConfig.current().ignoreCataclysmRangeLimit
                && source instanceof ConvertedSource converted && converted.target == livingTarget(instance)) {
            return Double.POSITIVE_INFINITY;
        }
        return originalLimit;
    }

    /** Only real attack entry points report; invulnerability queries do not generate notifications. */
    public static void reportAttack(Object instance, DamageSource source) {
        if (source instanceof ConvertedSource converted && !converted.reported
                && converted.target == livingTarget(instance)
                && source.m_7639_() instanceof ServerPlayer player) {
            converted.reported = true;
            DamageNetwork.report(player, converted.target, converted.original);
        }
    }

    private static LivingEntity livingTarget(Object instance) {
        if (instance instanceof LivingEntity living) return living;
        if (instance instanceof PartEntity<?> part && part.getParent() instanceof LivingEntity living) return living;
        return null;
    }

    private static final class ConvertedSource extends DamageSource {
        final DamageSource original;
        final LivingEntity target;
        boolean reported;
        ConvertedSource(DamageSource melee, DamageSource original, LivingEntity target) {
            super(melee.m_269150_(), melee.m_7640_(), melee.m_7639_());
            this.original = original;
            this.target = target;
        }
        @Override public float m_19377_() { return original.m_19377_(); }
        @Override public boolean m_7986_() { return original.m_7986_(); }
        @Override public boolean m_19390_() { return original.m_19390_(); }
        @Override public Vec3 m_7270_() { return original.m_7270_(); }
        @Override public Vec3 m_269181_() { return original.m_269181_(); }
        @Override public Component m_6157_(LivingEntity victim) { return original.m_6157_(victim); }
    }
}
