package com.ultikits.docs.storage;

import com.google.gson.annotations.SerializedName;
import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Table;
import lombok.Getter;
import lombok.Setter;

// #region renamed
@Getter
@Setter
@Table("my_module_shops")
public class Shop extends BaseDataEntity<String> {
    public enum State {
        OPEN,
        // Was called SHUT in version 1.
        @SerializedName(value = "CLOSED", alternate = "SHUT")
        CLOSED
    }

    @Column("state")
    private State state;

    // The field was called trades in version 1. The column name stays the same.
    @Column(value = "trades", type = "INT")
    @SerializedName(value = "tradeCount", alternate = "trades")
    private int tradeCount;
}
// #endregion renamed
