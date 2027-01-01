package com.ultikits.docs.transactions;

import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Table("my_module_purchases")
public class Purchase extends BaseDataEntity<String> {
    @Column("player_id")
    private String playerId;

    @Column("item")
    private String item;

    @Column(value = "price_cents", type = "BIGINT")
    private long priceCents;

    public Purchase(UUID playerId, String item, long priceCents) {
        this.playerId = playerId.toString();
        this.item = item;
        this.priceCents = priceCents;
    }
}
