package com.ultikits.docs.eventbus.complete;

import com.ultikits.ultitools.annotations.ModuleEventHandler;
import com.ultikits.ultitools.annotations.Service;
import org.bukkit.Bukkit;

import java.math.BigDecimal;

// In a separate audit module
@Service
public class AuditLogService {

    @ModuleEventHandler
    public void onBalanceChange(BalanceChangeEvent event) {
        // Cents to currency units, exactly: 1234 becomes 12.34.
        BigDecimal oldBalance = BigDecimal.valueOf(event.getOldBalanceCents(), 2);
        BigDecimal newBalance = BigDecimal.valueOf(event.getNewBalanceCents(), 2);
        Bukkit.getLogger().info(String.format(
            "[Audit] %s balance: %.2f -> %.2f (delta: %+.2f) from %s",
            event.getPlayer(), oldBalance, newBalance,
            newBalance.subtract(oldBalance), event.getSourceModule()
        ));
    }
}
