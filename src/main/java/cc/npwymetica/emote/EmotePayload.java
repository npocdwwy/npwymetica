package cc.npwymetica.emote;

import cc.npwymetica.Npwymetica;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Small, validated emote state update sent between clients and a modded server. */
public record EmotePayload(int entityId, String emoteId) implements CustomPayload {
    public static final CustomPayload.Id<EmotePayload> ID =
            new CustomPayload.Id<>(Identifier.of(Npwymetica.MOD_ID, "emote"));
    public static final PacketCodec<RegistryByteBuf, EmotePayload> CODEC =
            PacketCodec.tuple(
                    PacketCodecs.VAR_INT, EmotePayload::entityId,
                    PacketCodecs.STRING, EmotePayload::emoteId,
                    EmotePayload::new
            );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
