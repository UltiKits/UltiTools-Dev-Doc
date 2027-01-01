package com.example.welcome;

import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Table("visits")
public class Visit extends BaseDataEntity<String> {
    @Column("player_name")
    private String playerName;

    public Visit(String id, String playerName) {
        setId(id);
        this.playerName = playerName;
    }
}
