package com.ultikits.docs.mine;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.text.PlaceholderApiText;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;

/** Reads the placeholders of other plugins. */
@Service
public class RankLine {
    // #region read
    public String rank(Player player) {
        return PlaceholderApiText.resolve(player, "%vault_rank%");
    }
    // #endregion read

    // #region tag
    /** The server owner writes, for example, "Rank: <papi:vault_rank>". */
    public Component render(Player player, String ownerText) {
        TagResolver papi = TagResolver.resolver("papi", (arguments, context) -> {
            String name = arguments.popOr("placeholder name").value();
            return Tag.selfClosingInserting(Component.text(
                    PlaceholderApiText.resolve(player, "%" + name + "%")));
        });
        return MiniMessage.miniMessage().deserialize(ownerText, papi);
    }
    // #endregion tag
}
