package com.ultikits.docs.ui;

import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Table;
import lombok.Getter;
import lombok.Setter;

/** One stored backpack. The ID is the owner's UUID. */
@Getter
@Setter
@Table("my_module_backpacks")
public class Backpack extends BaseDataEntity<String> {
    @Column(value = "contents", type = "MEDIUMTEXT")
    private String contents;
}
