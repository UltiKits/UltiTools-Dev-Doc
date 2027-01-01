package com.ultikits.docs.items;

import com.ultikits.ultitools.exceptions.CommitOutcomeUnknownException;
import com.ultikits.ultitools.services.OwedItems;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;

public class Prizes {
    /** What to tell the organizer. */
    public enum Result { GIVEN, LATER, ASK_AN_ADMINISTRATOR, NOT_STORED }

    private final OwedItems owed;

    public Prizes(OwedItems owed) {
        this.owed = owed;
    }

    // #region award
    public CompletionStage<Result> award(UUID winner, List<ItemStack> prizes) {
        return owed.give(winner, prizes, "tournament prize").handle((outcome, failure) -> {
            if (failure != null) {
                Throwable cause = failure instanceof CompletionException && failure.getCause() != null
                        ? failure.getCause() : failure;
                return cause instanceof CommitOutcomeUnknownException
                        ? Result.ASK_AN_ADMINISTRATOR // May be stored. Do not give it again.
                        : Result.NOT_STORED;
            }
            return switch (outcome) {
                case DELIVERED -> Result.GIVEN;
                case WAITING -> Result.LATER;
                default -> Result.ASK_AN_ADMINISTRATOR; // Do not give it again.
            };
        });
    }
    // #endregion award
}
