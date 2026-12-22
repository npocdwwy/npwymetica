package cc.npwymetica.compat;

import cc.npwymetica.gui.CosmeticsScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Optional Mod Menu integration. Mod Menu itself is not a required dependency. */
public final class NpwymeticaModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> new CosmeticsScreen();
    }
}
