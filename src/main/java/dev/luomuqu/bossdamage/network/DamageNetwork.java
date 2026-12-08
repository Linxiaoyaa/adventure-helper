package dev.luomuqu.bossdamage.network;

import dev.luomuqu.bossdamage.BossDamageCompat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;

public final class DamageNetwork {
    private static final Map<ServerPlayer, Long> LAST_SENT = new WeakHashMap<>();
    private static SimpleChannel channel;
    // The physical client installs this receiver; the common packet handler has no client class references.
    private static Consumer<ConversionNotice> receiver = notice -> {};

    public static void init() {
        channel = NetworkRegistry.newSimpleChannel(new ResourceLocation(BossDamageCompat.MOD_ID, "hud"),
                () -> "1", NetworkRegistry.acceptMissingOr("1"), NetworkRegistry.acceptMissingOr("1"));
        channel.messageBuilder(ConversionNotice.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DamageNetwork::encode).decoder(DamageNetwork::decode)
                .consumerMainThread((notice, context) -> receiver.accept(notice)).add();
    }

    public static void setReceiver(Consumer<ConversionNotice> clientReceiver) { receiver = clientReceiver; }

    public static void report(ServerPlayer player, LivingEntity target, DamageSource original) {
        if (channel == null || !channel.isRemotePresent(player.f_8906_.f_9742_)) return;
        long tick = target.m_9236_().m_46467_();
        Long last = LAST_SENT.get(player);
        if (last != null && tick >= last && tick - last < 4) return; // At most five notices/sec/player.
        LAST_SENT.put(player, tick);
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(target.m_6095_());
        if (id == null) return;
        String type = original.m_269150_().m_203543_().map(k -> k.m_135782_().toString()).orElse(original.m_19385_());
        ConversionNotice notice = new ConversionNotice(target.m_19879_(), target.m_20148_(),
                target.m_9236_().m_46472_().m_135782_().toString(), id.toString(), target.m_5446_().getString(), type);
        channel.send(PacketDistributor.PLAYER.with(() -> player), notice);
    }

    public static void encode(ConversionNotice notice, FriendlyByteBuf buffer) {
        buffer.writeInt(notice.entityId());
        buffer.m_130077_(notice.uuid());
        writeText(buffer, notice.dimension());
        writeText(buffer, notice.entityType());
        writeText(buffer, notice.displayName());
        writeText(buffer, notice.originalType());
    }

    public static ConversionNotice decode(FriendlyByteBuf buffer) {
        return new ConversionNotice(buffer.readInt(), buffer.m_130259_(), buffer.m_130136_(256),
                buffer.m_130136_(256), buffer.m_130136_(256), buffer.m_130136_(256));
    }

    private static void writeText(FriendlyByteBuf buffer, String value) {
        buffer.m_130072_(value.substring(0, Math.min(256, value.length())), 256);
    }
}
