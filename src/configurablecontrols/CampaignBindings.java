package configurablecontrols;

import com.fs.starfarer.api.campaign.CoreUITabId;
import com.fs.util.container.Pair;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.EnumMap;
import java.util.Map;

/** Access to Starsector 0.98.5a-RC10's native control table. */
final class CampaignBindings {
    // The game API exposes lookup by action name but has no method to change a binding.
    private static final String CONTROLS_CLASS = "com.fs.starfarer.title.Oo" + "O".repeat(254) + ".B";
    private static final String REBUILD_METHOD = "\u00d200000";

    private final Map<Enum<?>, Pair<Object, Object>> mappings;
    private final MethodHandle newKeyMapping;
    private final MethodHandle rebuildLookup;
    private final Map<CoreUITabId, Binding> tabs = new EnumMap<>(CoreUITabId.class);

    @SuppressWarnings("unchecked")
    CampaignBindings() throws Throwable {
        Class<?> controls = Class.forName(CONTROLS_CLASS);
        Class<?> actionType = Class.forName(CONTROLS_CLASS + "$oo");
        Class<?> mappingType = Class.forName(CONTROLS_CLASS + "$Oo");
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        MethodHandle getMappings = lookup.findStatic(controls, "\u00d800000", MethodType.methodType(Map.class));
        newKeyMapping = lookup.findConstructor(mappingType,
                MethodType.methodType(void.class, actionType, int.class, boolean.class, boolean.class, boolean.class));
        rebuildLookup = lookup.findStatic(controls, REBUILD_METHOD, MethodType.methodType(void.class));
        mappings = (Map<Enum<?>, Pair<Object, Object>>) getMappings.invokeExact();

        for (Object constant : actionType.getEnumConstants()) {
            Enum<?> action = (Enum<?>) constant;
            for (CoreUITabId tab : CoreUITabId.values()) {
                if (action.name().equals("CORE_" + tab.name())) {
                    tabs.put(tab, new Binding(action));
                }
            }
        }
        if (tabs.size() != CoreUITabId.values().length || !tabs.values().stream()
                .allMatch(binding -> mappings.containsKey(binding.action))) {
            throw new IllegalStateException("Starsector's campaign control table is incomplete");
        }
    }

    void apply(Map<CoreUITabId, Integer> keys) throws Throwable {
        boolean changed = false;
        for (CoreUITabId tab : CoreUITabId.values()) {
            changed |= apply(tabs.get(tab), keys.get(tab));
        }
        if (changed) {
            rebuildLookup.invokeExact();
        }
    }

    private boolean apply(Binding binding, int key) throws Throwable {
        Pair<Object, Object> current = mappings.get(binding.action);
        boolean hasOverride = binding.override != null && current == binding.override;
        if (key == 0) {
            if (hasOverride) {
                mappings.put(binding.action, binding.original);
            }
            binding.override = null;
            binding.original = null;
            return hasOverride;
        }
        if (hasOverride && key == binding.key) {
            return false;
        }

        Object mapping = newKeyMapping.invoke(binding.action, key, false, false, false);
        if (!hasOverride) {
            // A game settings reset can replace entries while the campaign is running.
            binding.original = current;
        }
        binding.override = new Pair<>(mapping, null);
        binding.key = key;
        mappings.put(binding.action, binding.override);
        return true;
    }

    private static final class Binding {
        private final Enum<?> action;
        private Pair<Object, Object> original;
        private Pair<Object, Object> override;
        private int key;

        private Binding(Enum<?> action) {
            this.action = action;
        }
    }
}
