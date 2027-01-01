package com.ultikits.docs.spawn;

import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntry;
import com.ultikits.ultitools.annotations.config.OnViolation;
import com.ultikits.ultitools.annotations.config.Range;
import com.ultikits.ultitools.annotations.config.Size;
import com.ultikits.ultitools.config.ConfigProblems;

import java.util.List;
import java.util.Map;

@ConfigEntity("config/auto-reply.yml")
public class AutoReplyConfig extends AbstractConfigEntity {
    @ConfigEntry(path = "enabled")
    private boolean enabled = true;

    // #region constraints
    @Range(min = 1, max = 10)
    @ConfigEntry(path = "max-per-minute",
            comment = "Replies per player and minute, 1 to 10")
    private int maxPerMinute = 3;

    @Size(max = 16, onViolation = OnViolation.USE_DEFAULT)
    @ConfigEntry(path = "prefix", comment = "At most 16 characters")
    private String prefix = "[Bot]";
    // #endregion constraints

    // #region replies
    @ConfigEntry(path = "replies")
    private Map<String, AutoReply> replies = Map.of(
            "ip", new AutoReply(
                    List.of("ip", "address"), "play.example.com", 100, null));
    // #endregion replies

    @ConfigEntry(path = "default-reply", comment = "A name from the list above, or empty")
    private String defaultReply = "";

    public AutoReplyConfig(String configFilePath) {
        super(configFilePath);
    }

    // #region check
    @Override
    protected void check(ConfigProblems problems) {
        if (getReplies().isEmpty()) {
            problems.warn("replies is empty, so nobody gets an answer");
        }
        if (defaultReply != null && !defaultReply.isEmpty()
                && !getReplies().containsKey(defaultReply)) {
            problems.refuse("default-reply '" + defaultReply
                    + "' is not in replies");
        }
    }

    /** The field is null when nothing follows "replies:" in the file. */
    public Map<String, AutoReply> getReplies() {
        return replies == null ? Map.of() : replies;
    }
    // #endregion check

    public boolean isEnabled() {
        return enabled;
    }

    public int getMaxPerMinute() {
        return maxPerMinute;
    }

    public void setMaxPerMinute(int maxPerMinute) {
        this.maxPerMinute = maxPerMinute;
    }

    public String getPrefix() {
        return prefix;
    }
}
