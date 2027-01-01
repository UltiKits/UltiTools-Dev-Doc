package com.ultikits.docs.mail;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.ConfigText;
import com.ultikits.ultitools.text.Messages;
import com.ultikits.ultitools.text.Text;
import org.bukkit.entity.Player;

import java.util.Set;

@Service
public class Greeting {
    private final GreetingConfig config;
    private final Messages messages;

    public Greeting(GreetingConfig config, Messages messages) {
        this.config = config;
        this.messages = messages;
    }

    // #region send
    public void greet(Player player, int days) {
        messages.send(player, config.getJoinMessage().orMessage(
                messages.key("join.welcome"),
                Arg.string("player", player.getName()),
                Arg.number("days", days)));
    }
    // #endregion send

    // #region shipped
    /** Every default that was ever released, in every language. */
    private static final Set<String> SHIPPED = Set.of(
            "&aWelcome, {player}!",
            "&a欢迎，{player}！");

    public Text welcome(Player player) {
        ConfigText text = config.getJoinMessage();
        Arg name = Arg.string("player", player.getName());
        return SHIPPED.contains(text.raw())
                ? messages.text("join.welcome", name)
                : text.orMessage(messages.key("join.welcome"), name);
    }
    // #endregion shipped
}
