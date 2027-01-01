package com.ultikits.docs.storage;

import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Table;
import lombok.Getter;
import lombok.Setter;

/** The ID is the code. */
@Getter
@Setter
@Table("my_module_gift_codes")
public class GiftCode extends BaseDataEntity<String> {
    /** Null until a player claims the code. */
    @Column("claimed_by")
    private String claimedBy;
}
