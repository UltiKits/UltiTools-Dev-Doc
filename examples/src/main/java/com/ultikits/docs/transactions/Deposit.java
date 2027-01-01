package com.ultikits.docs.transactions;

import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One row per finished deposit. The ID is chosen before the deposit starts. */
@Getter
@Setter
@NoArgsConstructor
@Table("my_module_deposits")
public class Deposit extends BaseDataEntity<String> {
    @Column(value = "cents", type = "BIGINT")
    private long cents;

    public Deposit(String id, long cents) {
        setId(id);
        this.cents = cents;
    }
}
