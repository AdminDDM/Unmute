package io.github.adminddm.unmute;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
public final class UnmuteModMenu implements ModMenuApi {public ConfigScreenFactory<?> getModConfigScreenFactory(){return UnmuteScreen::new;}}
