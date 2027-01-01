package com.ultikits.docs.storage;

import com.ultikits.ultitools.entities.WhereCondition;
import com.ultikits.ultitools.interfaces.DataOperator;

import java.util.UUID;

public class GiftCodes {
    private final DataOperator<GiftCode> codes;

    public GiftCodes(DataOperator<GiftCode> codes) {
        this.codes = codes;
    }

    // #region claim
    /** Of all players who enter the code, exactly one gets true. */
    public boolean claim(String code, UUID playerId) {
        GiftCode gift = codes.getById(code);
        if (gift == null) {
            return false;
        }
        gift.setClaimedBy(playerId.toString());
        // Writes only while claimed_by is still empty.
        return codes.updateIf(gift, WhereCondition.eq("claimed_by", null));
    }
    // #endregion claim
}
