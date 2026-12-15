package tasfiq.syxlorstudio.friendshield.client.compat;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import tasfiq.syxlorstudio.friendshield.client.gui.FriendShieldScreen;

/**
 * Optional Mod Menu integration exposing FriendShield's configuration screen.
 */
public final class FriendShieldModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return FriendShieldScreen::new;
    }
}
