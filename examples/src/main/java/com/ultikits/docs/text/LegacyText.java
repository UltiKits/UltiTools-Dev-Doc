package com.ultikits.docs.text;

import com.ultikits.ultitools.text.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.Map;
import java.util.regex.Pattern;

/** Renders operator texts such as "&aWelcome, {PLAYER}!". */
public final class LegacyText {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([A-Za-z0-9_]+)}");

    private LegacyText() {
    }

    /** Values are keyed by name without braces and are always shown as plain text. */
    public static Text of(String template, Map<String, String> values) {
        // First the colours of the template, then the values: a value is never read as colour codes.
        Component colored = LegacyComponentSerializer.legacyAmpersand().deserialize(template);
        return Text.literal(colored.replaceText(config -> config
                .match(PLACEHOLDER)
                .replacement((match, original) -> {
                    String value = values.get(match.group(1));
                    return value == null ? original : Component.text(value.replace("§", ""));
                })));
    }
}
