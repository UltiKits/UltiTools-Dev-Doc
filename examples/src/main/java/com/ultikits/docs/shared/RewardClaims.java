package com.ultikits.docs.shared;

import com.ultikits.ultitools.entities.WhereCondition;
import com.ultikits.ultitools.interfaces.DataOperator;

import java.util.List;

public class RewardClaims {
    private final DataOperator<PendingReward> rewards;
    private final String serverId;

    public RewardClaims(DataOperator<PendingReward> rewards, String serverId) {
        this.rewards = rewards;
        this.serverId = serverId;
    }

    /** Runs the delivery on the one server that gets the row. */
    public boolean deliver(String rewardId, Runnable delivery) {
        PendingReward reward = rewards.getById(rewardId);
        if (reward == null || reward.getClaimedBy() != null) {
            return false;
        }
        reward.setClaimedBy(serverId);
        // The database writes only if the column is still empty. Of all servers, one gets true.
        if (!rewards.updateIf(reward, WhereCondition.builder().column("claimed_by").value(null).build())) {
            return false;
        }
        delivery.run();
        rewards.update("delivered", true, rewardId);
        return true;
    }

    /** Rows this server took but never finished, for example because it crashed. */
    public List<PendingReward> unfinished() {
        return rewards.query().where("claimed_by").eq(serverId).and("delivered").eq(false).list();
    }
}
