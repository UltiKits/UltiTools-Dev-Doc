package com.ultikits.docs.cache;

import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Table;
import lombok.Getter;
import lombok.Setter;

// One row for each finished visit to this server.
@Getter
@Setter
@Table("my_module_sessions")
public class PlaySessionEntity extends BaseDataEntity<String> {
    @Column("player_id")
    private String playerId;

    @Column(value = "duration_millis", type = "BIGINT")
    private long durationMillis;
}
