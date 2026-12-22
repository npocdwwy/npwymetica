package cc.npwymetica.sync;
import cc.npwymetica.Npwymetica;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
public record CosmeticStatePayload(int entityId, String stateJson) implements CustomPayload {
    public static final Id<CosmeticStatePayload> ID = new Id<>(Identifier.of(Npwymetica.MOD_ID, "cosmetic_state"));
    public static final PacketCodec<RegistryByteBuf, CosmeticStatePayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, CosmeticStatePayload::entityId,
            PacketCodecs.STRING, CosmeticStatePayload::stateJson, CosmeticStatePayload::new);
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
