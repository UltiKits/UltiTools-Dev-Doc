package com.ultikits.docs.town;

import com.ultikits.ultitools.abstracts.command.parser.TypeParseException;
import com.ultikits.ultitools.abstracts.command.parser.TypeParser;
import com.ultikits.ultitools.annotations.Component;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.command.CommandSender;

import java.util.Collection;
import java.util.List;

@Component
public class WarpParser implements TypeParser<Warp> {
    private final WarpService warps;
    private final Messages messages;

    public WarpParser(WarpService warps, Messages messages) {
        this.warps = warps;
        this.messages = messages;
    }

    @Override
    public Class<Warp> getPrimaryType() {
        return Warp.class;
    }

    @Override
    public List<Class<?>> getSupportedTypes() {
        return List.of(Warp.class);
    }

    @Override
    public Warp parse(String value) throws TypeParseException {
        return warps.find(value).orElseThrow(
                () -> TypeParseException.localized(messages.text(
                        "warp.not_found", Arg.string("warp", value))));
    }

    @Override
    public Collection<String> suggestions(CommandSender sender) {
        return warps.names();
    }
}
