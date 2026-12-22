package cc.npwymetica.sync;
import cc.npwymetica.Npwymetica;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
public record CosmeticModelChunkPayload(int entityId, String transferId, int chunkIndex, int chunkCount, int totalBytes, String sha256, String data) implements CustomPayload {
    public static final Id<CosmeticModelChunkPayload> ID = new Id<>(Identifier.of(Npwymetica.MOD_ID, "cosmetic_model"));
    public static final PacketCodec<RegistryByteBuf, CosmeticModelChunkPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, CosmeticModelChunkPayload::entityId,
            PacketCodecs.STRING, CosmeticModelChunkPayload::transferId,
            PacketCodecs.VAR_INT, CosmeticModelChunkPayload::chunkIndex,
            PacketCodecs.VAR_INT, CosmeticModelChunkPayload::chunkCount,
            PacketCodecs.VAR_INT, CosmeticModelChunkPayload::totalBytes,
            PacketCodecs.STRING, CosmeticModelChunkPayload::sha256,
            PacketCodecs.STRING, CosmeticModelChunkPayload::data,
            CosmeticModelChunkPayload::new);
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
