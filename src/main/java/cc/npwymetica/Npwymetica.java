package cc.npwymetica;

import cc.npwymetica.emote.EmoteLibrary;
import cc.npwymetica.emote.EmotePayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Npwymetica implements ModInitializer {
    public static final String MOD_ID = "npwymetica";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(EmotePayload.ID, EmotePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(EmotePayload.ID, EmotePayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(EmotePayload.ID, (payload, context) -> {
            ServerPlayerEntity sender = context.player();
            if (payload.entityId() != sender.getId()) return;

            String emoteId = payload.emoteId();
            if (!"stop".equals(emoteId) && !EmoteLibrary.isValid(emoteId)) return;

            EmotePayload update = new EmotePayload(sender.getId(), emoteId);
            for (ServerPlayerEntity viewer : PlayerLookup.tracking(sender)) {
                ServerPlayNetworking.send(viewer, update);
            }
            ServerPlayNetworking.send(sender, update);
        });

        LOGGER.info("Npwymetica networking initialized.");
    }
}
