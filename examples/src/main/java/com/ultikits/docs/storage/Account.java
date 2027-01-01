package com.ultikits.docs.storage;

import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Table;
import lombok.Getter;
import lombok.Setter;

/** One row per player. The ID is the player's UUID. */
@Getter
@Setter
@Table("my_module_accounts")
public class Account extends BaseDataEntity<String> {
    @Column("player_name")
    private String playerName;

    // Whole cents: 1234 is 12.34.
    @Column(value = "balance_cents", type = "BIGINT")
    private long balanceCents;
}
