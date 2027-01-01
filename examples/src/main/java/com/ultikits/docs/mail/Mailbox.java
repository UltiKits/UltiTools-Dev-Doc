package com.ultikits.docs.mail;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.ChatPage;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

@Service
public class Mailbox {
    private final Messages messages;

    public Mailbox(Messages messages) {
        this.messages = messages;
    }

    // #region received
    public void deliver(Player sender, Player receiver, String text) {
        messages.sendPath(receiver, "mail.received",
                Arg.string("player", sender.getName()),
                Arg.string("text", text));
    }
    // #endregion received

    // #region formats
    public void describe(Player reader, LocalDate sent, Duration wait) {
        messages.sendPath(reader, "mail.sent_at",
                Arg.time("when", sent),
                Arg.duration("wait", wait));
    }
    // #endregion formats

    // #region log
    public String summary(int count) {
        return messages.plain(messages.text("mail.loaded",
                Arg.number("count", count)));
    }
    // #endregion log

    // #region shared
    public void label(TextDisplay display) {
        display.text(messages.shared(messages.text("mail.loaded",
                Arg.number("count", 0))));
    }
    // #endregion shared

    // #region pages
    /** Shows one page of "/mail list 2", eight letters each. */
    public void list(Player reader, List<String> subjects, int number) {
        ChatPage<String> page = ChatPage.of(subjects, 8, number);
        int position = page.first();
        for (String subject : page.entries()) {
            messages.sendPath(reader, "mail.line",
                    Arg.number("position", position++),
                    Arg.string("subject", subject));
        }
        messages.sendPath(reader, "mail.footer", Arg.component("pages",
                page.turner(target -> "/mail list " + target)));
    }
    // #endregion pages
}
