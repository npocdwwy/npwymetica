package cc.npwymetica.sync;

import cc.npwymetica.Npwymetica;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record CosmeticModelChunkPayload(int entityId, String transferId, String metadata, String data)
        implements CustomPayload {
    public static final Id<CosmeticModelChunkPayload> ID =
            new Id<>(Identifier.of(Npwymetica.MOD_ID, "cosmetic_model"));
    public static final PacketCodec<RegistryByteBuf, CosmeticModelChunkPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, CosmeticModelChunkPayload::entityId,
            PacketCodecs.STRING, CosmeticModelChunkPayload::transferId,
            PacketCodecs.STRING, CosmeticModelChunkPayload::metadata,
            PacketCodecs.STRING, CosmeticModelChunkPayload::data,
            CosmeticModelChunkPayload::new);

    public CosmeticModelChunkPayload(int entityId, String transferId, int chunkIndex, int chunkCount,
                                      int totalBytes, String sha256, String data) {
        this(entityId, transferId, chunkIndex + ":" + chunkCount + ":" + totalBytes + ":" + sha256, data);
    }

    private String[] fields() {
        return metadata == null ? new String[0] : metadata.split(":", 4);
    }

    public int chunkIndex() { return parseInt(0); }
    public int chunkCount() { return parseInt(1); }
    public int totalBytes() { return parseInt(2); }
    public String sha256() {
        String[] values = fields();
        return values.length == 4 ? values[3] : "";
    }

    private int parseInt(int index) {
        try {
            String[] values = fields();
            return values.length == 4 ? Integer.parseInt(values[index]) : -1;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
