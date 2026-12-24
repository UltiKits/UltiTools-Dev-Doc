package com.ultikits.docs.shared;

import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Table("pending_rewards")
public class PendingReward extends BaseDataEntity<String> {
    @Column("player_id")
    private String playerId;

    /** The server that took this row, or null while nobody has. */
    @Column("claimed_by")
    private String claimedBy;

    @Column(value = "delivered", type = "BOOLEAN")
    private boolean delivered;
}
