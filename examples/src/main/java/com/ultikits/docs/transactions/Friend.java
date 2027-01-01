package com.ultikits.docs.transactions;

import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** One direction of a friendship. A friendship is two rows. */
@Getter
@Setter
@NoArgsConstructor
@Table("my_module_friends")
public class Friend extends BaseDataEntity<String> {
    @Column("player_id")
    private String playerId;

    @Column("friend_id")
    private String friendId;

    public Friend(UUID playerId, UUID friendId) {
        setId(playerId + "_" + friendId);
        this.playerId = playerId.toString();
        this.friendId = friendId.toString();
    }
}
