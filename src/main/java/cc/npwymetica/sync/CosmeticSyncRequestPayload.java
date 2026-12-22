package cc.npwymetica.sync;
import cc.npwymetica.Npwymetica;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
public record CosmeticSyncRequestPayload(String reason) implements CustomPayload {
    public static final Id<CosmeticSyncRequestPayload> ID = new Id<>(Identifier.of(Npwymetica.MOD_ID, "cosmetic_sync_request"));
    public static final PacketCodec<RegistryByteBuf, CosmeticSyncRequestPayload> CODEC =
            PacketCodec.tuple(PacketCodecs.STRING, CosmeticSyncRequestPayload::reason, CosmeticSyncRequestPayload::new);
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
