package com.ultikits.docs.transactions;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.annotations.Transactional;
import com.ultikits.ultitools.interfaces.DataOperator;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.UUID;

// #region service
@Service
public class FriendService {
    @Autowired
    private UltiToolsPlugin plugin;

    @Transactional
    public void befriend(UUID one, UUID two) {
        DataOperator<Friend> friends = plugin.getDataOperator(Friend.class);
        friends.insertIfAbsent(new Friend(one, two));
        friends.insertIfAbsent(new Friend(two, one));
    }
    // #endregion service

    // #region rollback-for
    /** Reads one player ID per line. */
    @Transactional(rollbackFor = IOException.class)
    public void importFriends(UUID player, BufferedReader lines)
            throws IOException {
        String line;
        while ((line = lines.readLine()) != null) {
            befriend(player, UUID.fromString(line));
        }
    }
    // #endregion rollback-for
}
