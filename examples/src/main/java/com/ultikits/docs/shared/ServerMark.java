package com.ultikits.docs.shared;

import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Table;
import lombok.Getter;
import lombok.Setter;

/** One row per server ID, holding a random value of the latest start. */
@Getter
@Setter
@Table("server_marks")
public class ServerMark extends BaseDataEntity<String> {
    @Column("boot")
    private String boot;
}
