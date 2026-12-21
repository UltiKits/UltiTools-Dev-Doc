package com.ultikits.docs.data;

import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Index;
import com.ultikits.ultitools.annotations.Table;

@Table("travel_homes")
@Index("owner_id")
@Index(value = {"world", "owner_id"}, name = "travel_world_owner")
public class Home extends BaseDataEntity<String> {
    @Column("owner_id") public String owner;
    @Column("world") public String world;
}
