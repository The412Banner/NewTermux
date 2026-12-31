package com.termux.shared.termux.extrakeys;

import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.stream.Collectors;

public class ExtraKeyButton {

    /** The key name for the name of the extra key if using a dict to define the extra key. {key: name, ...} */
    public static final String KEY_KEY_NAME = "key";

    /** The key name for the macro value of the extra key if using a dict to define the extra key. {macro: value, ...} */
    public static final String KEY_MACRO = "macro";

    /** The key name for the alternate display name of the extra key if using a dict to define the extra key. {display: name, ...} */
    public static final String KEY_DISPLAY_NAME = "display";

    /** The key name for the nested dict to define popup extra key info if using a dict to define the extra key. {popup: {key: name, ...}, ...} */
    public static final String KEY_POPUP = "popup";

    /** The key name for whether the extra key repeats while held. {repeat: true, ...} */
    public static final String KEY_REPEAT = "repeat";

    /** The key name for the time between repeats of the extra key, in milliseconds. {repeatDelay: 250, ...} */
    public static final String KEY_REPEAT_DELAY = "repeatDelay";


    /**
     * The key that will be sent to the terminal, either a control character, like defined in
     * {@link ExtraKeysConstants#PRIMARY_KEY_CODES_FOR_STRINGS} (LEFT, RIGHT, PGUP...) or some text.
     */
    private final String key;

    /**
     * If the key is a macro, i.e. a sequence of keys separated by space.
     */
    private final boolean macro;

    /**
     * The text that will be displayed on the button.
     */
    private final String display;

    /**
     * The {@link ExtraKeyButton} containing the information of the popup button (triggered by swipe up).
     */
    @Nullable
    private final ExtraKeyButton popup;

    /**
     * Whether the key repeats while held. {@code null} uses the default for the key, see
     * {@link ExtraKeysConstants#PRIMARY_REPETITIVE_KEYS}.
     */
    @Nullable
    private final Boolean repeat;

    /** Milliseconds between repeats while held. {@code null} uses the extra keys view default. */
    @Nullable
    private final Integer repeatDelay;


    /**
     * Initialize a {@link ExtraKeyButton}.
     *
     * @param config The {@link JSONObject} containing the info to create the {@link ExtraKeyButton}.
     * @param extraKeyDisplayMap The {@link ExtraKeysConstants.ExtraKeyDisplayMap} that defines the
     *                           display text mapping for the keys if a custom value is not defined
     *                           by {@link #KEY_DISPLAY_NAME}.
     * @param extraKeyAliasMap The {@link ExtraKeysConstants.ExtraKeyDisplayMap} that defines the
     *                           aliases for the actual key names.
     */
    public ExtraKeyButton(@NonNull JSONObject config,
                          @NonNull ExtraKeysConstants.ExtraKeyDisplayMap extraKeyDisplayMap,
                          @NonNull ExtraKeysConstants.ExtraKeyDisplayMap extraKeyAliasMap) throws JSONException {
        this(config, null, extraKeyDisplayMap, extraKeyAliasMap);
    }

    /**
     * Initialize a {@link ExtraKeyButton}.
     *
     * @param config The {@link JSONObject} containing the info to create the {@link ExtraKeyButton}.
     * @param popup The {@link ExtraKeyButton} optional {@link #popup} button.
     * @param extraKeyDisplayMap The {@link ExtraKeysConstants.ExtraKeyDisplayMap} that defines the
     *                           display text mapping for the keys if a custom value is not defined
     *                           by {@link #KEY_DISPLAY_NAME}.
     * @param extraKeyAliasMap The {@link ExtraKeysConstants.ExtraKeyDisplayMap} that defines the
     *                           aliases for the actual key names.
     */
    public ExtraKeyButton(@NonNull JSONObject config, @Nullable ExtraKeyButton popup,
                          @NonNull ExtraKeysConstants.ExtraKeyDisplayMap extraKeyDisplayMap,
                          @NonNull ExtraKeysConstants.ExtraKeyDisplayMap extraKeyAliasMap) throws JSONException {
        String keyFromConfig = getStringFromJson(config, KEY_KEY_NAME);
        String macroFromConfig = getStringFromJson(config, KEY_MACRO);
        String[] keys;
        if (keyFromConfig != null && macroFromConfig != null) {
            throw new JSONException("Both key and macro can't be set for the same key. key: \"" + keyFromConfig + "\", macro: \"" + macroFromConfig + "\"");
        } else if (keyFromConfig != null) {
            keys = new String[]{keyFromConfig};
            this.macro = false;
        } else if (macroFromConfig != null) {
            keys = macroFromConfig.split(" ");
            this.macro = true;
        } else {
            throw new JSONException("All keys have to specify either key or macro");
        }

        for (int i = 0; i < keys.length; i++) {
            keys[i] = replaceAlias(extraKeyAliasMap, keys[i]);
        }

        this.key = TextUtils.join(" ", keys);

        String displayFromConfig = getStringFromJson(config, KEY_DISPLAY_NAME);
        if (displayFromConfig != null) {
            this.display = displayFromConfig;
        } else {
            this.display = Arrays.stream(keys)
                .map(key -> extraKeyDisplayMap.get(key, key))
                .collect(Collectors.joining(" "));
        }

        this.popup = popup;

        Object repeatFromConfig = config.opt(KEY_REPEAT);
        if (repeatFromConfig == null) {
            this.repeat = null;
        } else if (repeatFromConfig instanceof Boolean) {
            this.repeat = (Boolean) repeatFromConfig;
        } else if ("true".equals(repeatFromConfig.toString()) || "false".equals(repeatFromConfig.toString())) {
            this.repeat = Boolean.valueOf(repeatFromConfig.toString());
        } else {
            throw new JSONException("The repeat value must be true or false. repeat: \"" + repeatFromConfig + "\"");
        }

        Object delayFromConfig = config.opt(KEY_REPEAT_DELAY);
        if (delayFromConfig == null) {
            this.repeatDelay = null;
        } else {
            int delay;
            try {
                delay = Integer.parseInt(delayFromConfig.toString().trim());
            } catch (NumberFormatException e) {
                delay = -1;
            }
            if (delay < ExtraKeysView.MIN_LONG_PRESS__REPEAT_DELAY || delay > ExtraKeysView.MAX_LONG_PRESS__REPEAT_DELAY)
                throw new JSONException("The repeatDelay value must be a whole number from " +
                    ExtraKeysView.MIN_LONG_PRESS__REPEAT_DELAY + " to " + ExtraKeysView.MAX_LONG_PRESS__REPEAT_DELAY +
                    ". repeatDelay: \"" + delayFromConfig + "\"");
            this.repeatDelay = delay;
        }
    }

    public String getStringFromJson(@NonNull JSONObject config, @NonNull String key) {
        try {
            return config.getString(key);
        } catch (JSONException e) {
            return null;
        }
    }

    /** Get {@link #key}. */
    public String getKey() {
        return key;
    }

    /** Check whether a {@link #macro} is defined or not. */
    public boolean isMacro() {
        return macro;
    }

    /** Get {@link #display}. */
    public String getDisplay() {
        return display;
    }

    /** Get {@link #popup}. */
    @Nullable
    public ExtraKeyButton getPopup() {
        return popup;
    }

    /** Get {@link #repeat}. {@code null} means the default for the key is used. */
    @Nullable
    public Boolean getRepeat() {
        return repeat;
    }

    /** Get {@link #repeatDelay}. {@code null} means the extra keys view default is used. */
    @Nullable
    public Integer getRepeatDelay() {
        return repeatDelay;
    }

    /**
     * Replace the alias with its actual key name if found in extraKeyAliasMap.
     */
    public static String replaceAlias(@NonNull ExtraKeysConstants.ExtraKeyDisplayMap extraKeyAliasMap, String key) {
        return extraKeyAliasMap.get(key, key);
    }

}
