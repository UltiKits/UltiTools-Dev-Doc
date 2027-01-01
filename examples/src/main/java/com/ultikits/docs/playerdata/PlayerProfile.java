package com.ultikits.docs.playerdata;

import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Table;
import lombok.Getter;
import lombok.Setter;

// The ID of a row is player.getUniqueId().toString().
@Getter
@Setter
@Table("my_module_profiles")
public class PlayerProfile extends BaseDataEntity<String> {
    @Column("title")
    private String title;

    @Column("points")
    private int points;
}
