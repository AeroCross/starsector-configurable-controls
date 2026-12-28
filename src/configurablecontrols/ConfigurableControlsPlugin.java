package configurablecontrols;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.CoreUITabId;
import lunalib.lunaSettings.LunaSettings;
import lunalib.lunaSettings.LunaSettingsListener;
import org.lwjgl.input.Keyboard;

import java.util.EnumMap;
import java.util.Map;

public final class ConfigurableControlsPlugin extends BaseModPlugin implements LunaSettingsListener {
    private static final String MOD_ID = "configurable_controls";

    private CampaignBindings bindings;
    private boolean bindingsUnavailable;

    @Override
    public void onApplicationLoad() {
        LunaSettings.addSettingsListener(this);
    }

    @Override
    public void onGameLoad(boolean newGame) {
        applySettings();
        if (!bindingsUnavailable) {
            Global.getSector().addTransientScript(new SettingsMenuWatcher(Global.getSector().getCampaignUI()));
        }
    }

    @Override
    public void settingsChanged(String modId) {
        if (MOD_ID.equals(modId) && Global.getSector() != null) {
            applySettings();
        }
    }

    private void applySettings() {
        if (bindingsUnavailable) {
            return;
        }
        try {
            Map<CoreUITabId, Integer> keys = new EnumMap<>(CoreUITabId.class);
            for (CoreUITabId tab : CoreUITabId.values()) {
                Integer key = LunaSettings.getInt(MOD_ID, tab.name());
                boolean validKey = key != null && key > Keyboard.KEY_NONE
                        && key < Keyboard.KEYBOARD_SIZE && Keyboard.getKeyName(key) != null;
                keys.put(tab, validKey ? key : Keyboard.KEY_NONE);
            }
            if (bindings == null) {
                bindings = new CampaignBindings();
            }
            bindings.apply(keys);
        } catch (Throwable failure) {
            if (failure instanceof Error && !(failure instanceof LinkageError)) {
                throw (Error) failure;
            }
            bindingsUnavailable = true;
            Global.getLogger(getClass()).error("Could not apply Configurable Controls campaign bindings", failure);
        }
    }

    private final class SettingsMenuWatcher implements EveryFrameScript {
        private final CampaignUIAPI ui;
        private boolean menuWasOpen;

        private SettingsMenuWatcher(CampaignUIAPI ui) {
            this.ui = ui;
        }

        @Override
        public boolean isDone() {
            return bindingsUnavailable;
        }

        @Override
        public boolean runWhilePaused() {
            return true;
        }

        @Override
        public void advance(float amount) {
            boolean menuOpen = ui.isShowingMenu();
            if (menuWasOpen && !menuOpen) {
                applySettings();
            }
            menuWasOpen = menuOpen;
        }
    }
}
