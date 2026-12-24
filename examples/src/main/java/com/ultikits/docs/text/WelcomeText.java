package com.ultikits.docs.text;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import com.ultikits.ultitools.text.Text;

import java.util.Map;
import java.util.Set;

@Service
public class WelcomeText {
    // Every default this setting was ever released with, in every language.
    private static final Set<String> SHIPPED = Set.of(
            "&aWelcome, {PLAYER}!",
            "&a欢迎，{PLAYER}！");

    private final WelcomeConfig config;
    private final Messages messages;

    public WelcomeText(WelcomeConfig config, Messages messages) {
        this.config = config;
        this.messages = messages;
    }

    public Text welcome(String playerName) {
        String text = config.getJoinMessage();
        if (text == null || text.isBlank() || SHIPPED.contains(text)) {
            return messages.text("join.welcome", Arg.string("player", playerName));
        }
        return LegacyText.of(text, Map.of("PLAYER", playerName));
    }
}
