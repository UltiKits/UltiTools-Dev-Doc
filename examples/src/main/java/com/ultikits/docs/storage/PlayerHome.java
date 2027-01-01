package com.ultikits.docs.storage;

import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Index;
import com.ultikits.ultitools.annotations.Table;
import com.ultikits.ultitools.annotations.Unique;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Table("my_module_homes")
@Unique({"player_id", "name"})
@Index("world")
public class PlayerHome extends BaseDataEntity<String> {
    @Column(value = "player_id", type = "VARCHAR(36)")
    private String playerId;

    @Column(value = "name", type = "VARCHAR(64)")
    private String name;

    @Column("world")
    private String world;

    @Column(value = "level", type = "INT")
    private int level;
}
