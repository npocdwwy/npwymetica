package cc.npwymetica;

import cc.npwymetica.emote.EmoteLibrary;
import cc.npwymetica.emote.EmotePayload;
import cc.npwymetica.sync.CosmeticModelChunkPayload;
import cc.npwymetica.sync.CosmeticStatePayload;
import cc.npwymetica.sync.CosmeticSyncRequestPayload;
import com.google.gson.JsonParser;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Npwymetica implements ModInitializer {
    private static final java.util.Map<java.util.UUID, RateWindow> COSMETIC_RATE = new java.util.HashMap<>();
    private static final long RATE_WINDOW_MS = 10_000L;
    private static final long MAX_BYTES_PER_WINDOW = 2L * 1024 * 1024;
    private static final class RateWindow {
        long startedAt;
        long bytes;
        RateWindow(long now) { startedAt = now; }
    }
    public static final String MOD_ID = "npwymetica";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(EmotePayload.ID, EmotePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(EmotePayload.ID, EmotePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(CosmeticStatePayload.ID, CosmeticStatePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CosmeticStatePayload.ID, CosmeticStatePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(CosmeticModelChunkPayload.ID, CosmeticModelChunkPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CosmeticModelChunkPayload.ID, CosmeticModelChunkPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CosmeticSyncRequestPayload.ID, CosmeticSyncRequestPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(EmotePayload.ID, (payload, context) -> {
            ServerPlayerEntity sender = context.player();
            if (payload.entityId() != sender.getId()) return;
            String emoteId = payload.emoteId();
            if (emoteId == null || emoteId.length() > 64) return;
            if (!"stop".equals(emoteId) && !EmoteLibrary.isValid(emoteId)
                    && !emoteId.matches("custom_[a-z0-9_-]{1,57}")) return;
            EmotePayload update = new EmotePayload(sender.getId(), emoteId);
            for (ServerPlayerEntity viewer : PlayerLookup.tracking(sender))
                if (ServerPlayNetworking.canSend(viewer, EmotePayload.ID)) ServerPlayNetworking.send(viewer, update);
            if (ServerPlayNetworking.canSend(sender, EmotePayload.ID)) ServerPlayNetworking.send(sender, update);
        });

        ServerPlayNetworking.registerGlobalReceiver(CosmeticStatePayload.ID, (payload, context) -> {
            ServerPlayerEntity sender = context.player();
            if (payload.entityId() != sender.getId() || payload.stateJson() == null
                    || payload.stateJson().length() > 24000) return;
            try {
                var state = JsonParser.parseString(payload.stateJson());
                if (!state.isJsonArray() || state.getAsJsonArray().size() > 16) return;
            } catch (Exception ignored) { return; }
            CosmeticStatePayload update = new CosmeticStatePayload(sender.getId(), payload.stateJson());
            for (ServerPlayerEntity viewer : PlayerLookup.tracking(sender))
                if (ServerPlayNetworking.canSend(viewer, CosmeticStatePayload.ID)) ServerPlayNetworking.send(viewer, update);
        });

        ServerPlayNetworking.registerGlobalReceiver(CosmeticModelChunkPayload.ID, (payload, context) -> {
            ServerPlayerEntity sender = context.player();
            if (payload.entityId() != sender.getId() || payload.transferId() == null
                    || !payload.transferId().matches("remote_" + sender.getId() + "_[a-zA-Z0-9_-]{1,64}")
                    || payload.transferId().length() > 128 || payload.totalBytes() < 1
                    || payload.totalBytes() > 2 * 1024 * 1024 || payload.sha256() == null
                    || !payload.sha256().matches("[a-fA-F0-9]{64}") || payload.chunkCount() < 1
                    || payload.chunkCount() > 256 || payload.chunkIndex() < 0
                    || payload.chunkIndex() >= payload.chunkCount() || payload.data() == null
                    || payload.data().length() > 12000) return;
            long now = System.currentTimeMillis();
            RateWindow window = COSMETIC_RATE.computeIfAbsent(sender.getUuid(), ignored -> new RateWindow(now));
            if (now - window.startedAt >= RATE_WINDOW_MS) {
                window.startedAt = now;
                window.bytes = 0;
            }
            long incomingBytes = payload.data().length();
            if (window.bytes + incomingBytes > MAX_BYTES_PER_WINDOW) return;
            window.bytes += incomingBytes;
            for (ServerPlayerEntity viewer : PlayerLookup.tracking(sender))
                if (ServerPlayNetworking.canSend(viewer, CosmeticModelChunkPayload.ID))
                    ServerPlayNetworking.send(viewer, payload);
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            for (ServerPlayerEntity viewer : server.getPlayerManager().getPlayerList())
                if (viewer != handler.player && ServerPlayNetworking.canSend(viewer, CosmeticSyncRequestPayload.ID))
                    ServerPlayNetworking.send(viewer, new CosmeticSyncRequestPayload("player_joined"));
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            int entityId = handler.player.getId();
            COSMETIC_RATE.remove(handler.player.getUuid());
            CosmeticStatePayload clear = new CosmeticStatePayload(entityId, "[]");
            EmotePayload stop = new EmotePayload(entityId, "stop");
            for (ServerPlayerEntity viewer : server.getPlayerManager().getPlayerList()) {
                if (ServerPlayNetworking.canSend(viewer, CosmeticStatePayload.ID))
                    ServerPlayNetworking.send(viewer, clear);
                if (ServerPlayNetworking.canSend(viewer, EmotePayload.ID))
                    ServerPlayNetworking.send(viewer, stop);
            }
        });
        LOGGER.info("Npwymetica LAN cosmetics and emote relay initialized.");
    }
}
