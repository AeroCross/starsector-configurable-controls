# Contributing to Configurable Controls

Configurable Controls lets players change Starsector's seven campaign tab shortcuts in LunaLib. A setting changes the game's own binding for that action. This lets a single Crew/Cargo setting cover opening the tab and dismissing cargo panels that share its control.

The current build targets **Starsector 0.98.5a-RC10**, with **LunaLib 2.1.0** and the **Java 17** tools included with that game installation. LunaLib also requires LazyLib at runtime.

## Build and run locally

1. Install Starsector and put LunaLib and LazyLib in its `mods` directory.
2. Open PowerShell in the repository root and run the build script.

   ```powershell
   .\build.ps1
   ```

   The script uses the standard Windows installation path by default. For another installation, pass `-GameDir`. If the script finds multiple LunaLib copies, pass the specific mod folder with `-LunaLibDir`.

   ```powershell
   .\build.ps1 -GameDir 'D:\Games\Starsector' -LunaLibDir 'D:\Games\Starsector\mods\LunaLib-2.1.0'
   ```

3. Close Starsector. Copy the built `mod/ConfigurableControls` folder into the game's `mods` directory, or extract the ZIP from `dist/` there. Check that the result is `mods/ConfigurableControls/mod_info.json`.
4. Enable **Configurable Controls**, **LunaLib**, and **LazyLib** in the launcher. Load a campaign and press **Shift+F2** from the campaign map. Select **Configurable Controls** to edit keys and use **Save All** to apply them.

The script compiles `src/` against the JARs in your local game installation and LunaLib folder. It writes `mod/ConfigurableControls/jars/ConfigurableControls.jar` and `dist/ConfigurableControls-0.1.0.zip`. Repeat the build and copy after Java changes, then relaunch the game to load the new classes.

## Where to make changes

| File | Responsibility |
| --- | --- |
| [`mod_info.json`](mod/ConfigurableControls/mod_info.json) | Mod identity, version, game version, JAR, entry point, and LunaLib dependency. |
| [`LunaSettings.csv`](mod/ConfigurableControls/data/config/LunaSettings.csv) | The names, types, defaults, and descriptions of the settings in LunaLib. |
| [`ConfigurableControlsPlugin.java`](src/configurablecontrols/ConfigurableControlsPlugin.java) | Starsector and LunaLib callbacks, keycode validation, and the campaign script that detects when the pause menu closes. |
| [`CampaignBindings.java`](src/configurablecontrols/CampaignBindings.java) | Resolves the game controls, owns the active overrides, restores original bindings, and rebuilds the native lookup. |
| [`build.ps1`](build.ps1) | Builds the Java 17 JAR and creates the installable ZIP. |

The same ID connects three parts of the current implementation. The CSV setting ID `CARGO` matches `CoreUITabId.CARGO` in Starsector's public API. `CampaignBindings` adds the `CORE_` prefix to find the internal `CORE_CARGO` action. Likewise, the **Command** label uses `OUTPOSTS` and maps to `CORE_OUTPOSTS`.

### Edit a label, tooltip, or default

Change `fieldName` or `fieldDescription` in `LunaSettings.csv` to update the visible text. Keep `fieldID` stable for existing settings. LunaLib saves player values by mod ID and field ID in `saves/common/LunaSettings/configurable_controls.json.data`. A renamed field needs a migration if it should retain players' saved choices.

`Keycode` fields store LWJGL keycodes as integers. On this installation, `Keyboard.KEY_I` is `23` and `Keyboard.KEY_K` is `37`. The project uses `0` to inherit the game's current binding. LunaLib displays this as **Key: None** and sets it when a player presses **Esc** while editing a field. Text such as `Standard game key is I` is a tooltip. The original binding itself comes from the game's live table.

An explicit nonzero CSV default would make the mod override that action for fresh settings. Consider existing LunaLib settings when testing a change to a default. Use a separate profile or a backed-up copy of the settings file to test fresh settings, and edit or move the file only with Starsector closed.

### Change how a setting is applied

`ConfigurableControlsPlugin` registers a `LunaSettingsListener` during application load. It reads the saved values when a campaign loads and again when LunaLib reports a save for this mod. The transient campaign script also reapplies settings when the pause menu closes, since the game's settings can rebuild its control entries. The script checks the menu state once per frame and applies settings on the open-to-closed transition.

`CampaignBindings` installs one unmodified key as the primary binding and clears the secondary binding while the override is active. It retains the whole original pair for restoration. It checks object identity to tell whether its own pair is still installed. If the game has replaced the entry, the new game pair becomes the baseline for the next override. The native lookup rebuild runs once after a batch that changed at least one entry.

Keep settings parsing and callbacks in the plugin. Keep version-specific game access in `CampaignBindings`. When changing the write path, exercise changing a key twice, clearing a key, and restoring after the game replaces the underlying entry. Those cases depend on retaining the correct original pair.

### Extend the set of controls or add richer bindings

- **Add another action.** Trace the game behavior to its native control ID first. The current loops enumerate `CoreUITabId`, so adding a CSV row by itself only creates a setting. To support actions outside those seven tabs, extend the action list in Java to associate each setting ID with the verified native control ID. Check every screen that shares the action, including other game modes if the action is used there.
- **Detect conflicts.** The current implementation accepts overlapping keys and lets the game handle dispatch. A conflict check for the campaign tabs should use their *effective* bindings, including game bindings inherited by fields set to `0`. Check a two-key swap as well as a duplicate so a valid swap can be applied together. Conflicts with unrelated controls depend on which screen has focus.
- **Support modifiers or a second shortcut.** LunaLib's existing `Keycode` field captures one keycode. A richer binding needs a settings representation for the extra information and a corresponding change to how `CampaignBindings` constructs the native mapping pair. Preserve the existing single-key values and the meaning of `0` when reading saved settings.

## Trace a native action or port to a new game build

The public Starsector API exposes the tab IDs and input queries by control name. This mod uses an internal game class to write the mappings, so the names and method signatures below are specific to RC10. Verify the game-side behavior before updating `gameVersion` in the manifest.

1. **Find the UI reference.** In RC10, `com.fs.starfarer.ui.newui.oOOo` loads the visible string `Crew/Cargo`, `CoreUITabId.CARGO`, and the action enum field `B$oo."null.String"` when creating the button. Search by a label or a public API reference when internal class names change.
2. **Resolve the action name.** The initializer of `B$oo` constructs the enum value named `CORE_CARGO` and stores it in the field named `null.String`. Use the enum value's name to identify the control. Its ordinal (`57` here) is the enum position. The stock keycode (`23` here) comes from the defaults code in `B`.
3. **Verify the mapping operations.** In RC10, `B.Ø00000()` returns the map of action enums to pairs of mapping objects. `B$Oo` has a constructor that takes the action, a keycode, and three modifier flags. The no-argument `B.Ò00000()` rebuilds the input lookup. There is also an overload of `Ò00000` with parameters that sets a primary binding in the defaults code. Match the method signatures as well as the names.
4. **Check other callers.** The campaign button uses the same action that `com.fs.starfarer.coreui.p.processInputImpl` checks before dismissing an open Cargo dialog. That shared action is why the same override handles opening the tab and returning from the dialog. Trace the button logic and the relevant sub-screen before assuming that another shortcut is shared.
5. **Update and test the adapter.** In `CampaignBindings`, review the internal class names, method handles, and map and constructor signatures. The plugin logs `Could not apply Configurable Controls campaign bindings` in `starsector-core/starsector.log` if it cannot initialize or apply the bindings. A successful compile establishes that the Java source builds. Test campaign input on the target version to verify that the runtime mappings still work.

The following commands inspect an installed game without launching it. Adjust `$game` for your installation. `$controls` is the RC10 class name, expressed with a repeated `O` to keep the command readable.

```powershell
$game = 'C:\Program Files (x86)\Fractal Softworks\Starsector'
$javap = Join-Path $game 'jre\bin\javap.exe'
$classpath = Join-Path $game 'starsector-core\*'
$controls = 'com.fs.starfarer.title.Oo' + ('O' * 254) + '.B'

& $javap -p -c -classpath $classpath 'com.fs.starfarer.ui.newui.oOOo' |
    Select-String -SimpleMatch 'String Crew/Cargo' -Context 0,8
& $javap -p -c -classpath $classpath ($controls + '$oo') |
    Select-String -SimpleMatch 'String CORE_CARGO' -Context 0,12
& $javap -p -c -classpath $classpath $controls |
    Select-String -SimpleMatch '"null.String"' -Context 0,6
& $javap -constants -classpath $classpath org.lwjgl.input.Keyboard |
    Select-String ' KEY_I =| KEY_K ='
```

## Test your change

Use a disposable campaign or a copy of a save for playtesting. With Configurable Controls, LunaLib, and LazyLib enabled, check the cases relevant to your change.

| Scenario | Expected result |
| --- | --- |
| Fresh settings | Crew/Cargo opens with **I** on a stock installation. Character, Fleet, Refit, Map, Intel, and Command open with **C**, **F**, **R**, **Tab**, **E**, and **D** respectively. |
| Change Crew/Cargo to an unused key such as **K**, then click **Save All** | The replacement works immediately. **I** stops invoking Crew/Cargo. |
| Open a cargo panel where **I** dismissed it before the change | The new key performs that same return or dismiss action. A colony trade screen is a useful place to check. |
| Change the setting to a second key | The second key works and the previous override stops invoking Crew/Cargo. |
| Reload the campaign or restart the game | The last saved override still applies. |
| Open the game's Settings, change a regular setting, and return to the campaign | The LunaLib override still applies. |
| Press **Esc** in the selected LunaLib key field and click **Save All** | The original binding works again and the override stops invoking the tab. |
| Change a second campaign tab and check combat | Each configured campaign tab uses its own setting. Regular combat controls still work as configured. |

If a shortcut fails, check for another action using the same key on that screen. Record the game and LunaLib versions, the exact screen, the old and new keys, and what each key did. For startup or binding errors, include the relevant lines from `starsector.log`.

## Share a patch or release

Keep a patch focused on one behavior and describe the result from a player's perspective. Include the game and LunaLib versions you tested and the steps that verify the change, especially if it affects both opening and closing a screen. For compatibility patches, note the game build and the internal class or method signatures you verified.

Keep game JARs, dependency copies, saves, logs, and local settings out of public commits. Treat the generated mod JAR and ZIP as release artifacts. When preparing a release, update both `version` in `mod_info.json` and the ZIP name in `build.ps1`, then build and test the ZIP from a clean install. Choose a project license before inviting public contributions.
