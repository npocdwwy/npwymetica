package cc.npwymetica.emote;

import cc.npwymetica.Npwymetica;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Small, validated emote state update sent between clients and a modded server. */
public record EmotePayload(int entityId, String emoteId) implements CustomPayload {
    public static final CustomPayload.Id<EmotePayload> ID =
            new CustomPayload.Id<>(Identifier.of(Npwymetica.MOD_ID, "emote"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EmotePayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, EmotePayload::entityId,
                    ByteBufCodecs.stringUtf8(32), EmotePayload::emoteId,
                    EmotePayload::new
            );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
