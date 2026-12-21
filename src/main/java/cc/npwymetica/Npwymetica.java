package cc.npwymetica;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Npwymetica implements ModInitializer {
    public static final String MOD_ID = "npwymetica";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        // Client-only mod – most logic lives in NpwymeticaClient
        LOGGER.info("Npwymetica loaded (client-only)");
    }
}
