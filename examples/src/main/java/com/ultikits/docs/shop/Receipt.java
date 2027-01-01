package com.ultikits.docs.shop;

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
@Table("shop_receipts")
public class Receipt extends BaseDataEntity<String> {
    @Column("player_id")
    private String playerId;
    @Column("item")
    private String item;
    @Column("price")
    private int price;

    Receipt(UUID buyer, Product product) {
        setId(UUID.randomUUID().toString());
        playerId = buyer.toString();
        item = product.name();
        price = product.price;
    }
}
