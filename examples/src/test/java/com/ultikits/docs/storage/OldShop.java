package com.ultikits.docs.storage;

import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Table;
import lombok.Getter;
import lombok.Setter;

/** {@link Shop} as version 1 of the plugin declared it. */
@Getter
@Setter
@Table("my_module_shops")
public class OldShop extends BaseDataEntity<String> {
    public enum State { OPEN, SHUT }

    @Column("state")
    private State state;

    @Column(value = "trades", type = "INT")
    private int trades;
}
