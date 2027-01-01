package com.ultikits.docs.spawn;

import com.ultikits.ultitools.abstracts.ReloadReport;
import com.ultikits.ultitools.annotations.OnConfigChange;
import com.ultikits.ultitools.annotations.OnReload;
import com.ultikits.ultitools.annotations.PostConstruct;
import com.ultikits.ultitools.annotations.Service;

import java.util.HashMap;
import java.util.Map;

/** Finds a reply by keyword without searching the whole configuration. */
@Service
public class ReplyIndex {
    private final AutoReplyConfig config;
    private final Map<String, AutoReply> byKeyword = new HashMap<>();
    private int reloads;

    public ReplyIndex(AutoReplyConfig config) {
        this.config = config;
    }

    // #region hooks
    @PostConstruct
    @OnConfigChange(AutoReplyConfig.class)
    void rebuild() {
        byKeyword.clear();
        for (AutoReply reply : config.getReplies().values()) {
            reply.keywords().forEach(word -> byKeyword.put(word, reply));
        }
    }

    @OnReload
    void afterReload(ReloadReport report) {
        reloads++;
    }
    // #endregion hooks

    public AutoReply find(String keyword) {
        return byKeyword.get(keyword);
    }

    public int reloads() {
        return reloads;
    }
}
