package com.ultikits.docs.transactions;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.annotations.Transactional;
import com.ultikits.ultitools.interfaces.DataOperator;

@Service
public class AccountService {

    @Autowired
    private UltiToolsPlugin plugin;

    @Transactional
    public void transfer(String fromPlayerId, String toPlayerId, long amountCents) {
        if (fromPlayerId.equals(toPlayerId) || amountCents <= 0) {
            throw new IllegalArgumentException("Invalid transfer");
        }
        DataOperator<AccountEntity> dataOperator =
            plugin.getDataOperator(AccountEntity.class);

        AccountEntity from = dataOperator.query()
            .where("player_id").eq(fromPlayerId).first();
        AccountEntity to = dataOperator.query()
            .where("player_id").eq(toPlayerId).first();

        from.setBalanceCents(from.getBalanceCents() - amountCents);
        to.setBalanceCents(to.getBalanceCents() + amountCents);

        try {
            dataOperator.update(from);
            dataOperator.update(to);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }
}
