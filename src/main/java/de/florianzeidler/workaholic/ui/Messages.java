package de.florianzeidler.workaholic.ui;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/** Access to the UI texts in messages.properties (German base version, independent of the system language). */
public final class Messages {

    private static final String BUNDLE = "de.florianzeidler.workaholic.ui.messages";
    private static final ResourceBundle RESOURCES = ResourceBundle.getBundle(BUNDLE, Locale.ROOT);

    private Messages() {
    }

    /** Returns the text for the key with placeholders filled in; numbers appear without separators. */
    public static String get(String key, Object... args) {
        String pattern;
        try {
            pattern = RESOURCES.getString(key);
        } catch (MissingResourceException e) {
            throw new IllegalArgumentException("Missing UI text: " + key, e);
        }
        Object[] plain = new Object[args.length];
        for (int i = 0; i < args.length; i++) {
            plain[i] = args[i] instanceof Number ? String.valueOf(args[i]) : args[i];
        }
        return new MessageFormat(pattern, Locale.ROOT).format(plain);
    }
}
