package com.ultikits.docs.scheduled;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.Scheduled;
import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.entities.WhereCondition;
import com.ultikits.ultitools.interfaces.DataOperator;
import org.bukkit.Bukkit;

@Service
public class InterestService {

    @Autowired
    private UltiToolsPlugin plugin;

    @Scheduled(period = 36000, async = true) // Every 30 minutes, async
    public void distributeInterest() {
        DataOperator<AccountEntity> dataOperator =
            plugin.getDataOperator(AccountEntity.class);
        for (AccountEntity account : dataOperator.getAll()) {
            applyInterest(dataOperator, account.getId());
        }
    }

    private void applyInterest(DataOperator<AccountEntity> dataOperator, String accountId) {
        for (int attempt = 0; attempt < 3; attempt++) {
            AccountEntity current = dataOperator.getById(accountId);
            if (current == null) {
                return;
            }

            long balance = current.getBalanceCents();
            current.setBalanceCents(balance + balance / 100); // 1% interest; a fraction of a cent is dropped
            if (dataOperator.updateIf(current,
                    WhereCondition.builder().column("balance_cents").value(balance).build())) {
                return;
            }
        }

        Bukkit.getLogger().warning("Interest skipped after 3 conflicting updates for account " + accountId);
    }
}
