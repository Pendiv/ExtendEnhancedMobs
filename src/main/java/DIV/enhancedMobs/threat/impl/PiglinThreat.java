package DIV.enhancedMobs.threat.impl;

import DIV.enhancedMobs.core.Mobs;
import DIV.enhancedMobs.threat.ThreatBehavior;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.PigZombie;
import org.bukkit.entity.Player;

/**
 * ゾンビピグリン常時敵対: 中立を解除し、周囲のプレイヤーを常に狙う。
 */
public final class PiglinThreat extends ThreatBehavior {

    /** 索敵範囲（ブロック）。検知範囲拡張とは別の、常時敵対化のための索敵。 */
    private static final double SEEK_RANGE = 40.0;

    @Override
    public void onSpawn(LivingEntity mob, int level) {
        aggravate(mob);
    }

    @Override
    public void tick(LivingEntity mob) {
        aggravate(mob);
    }

    private void aggravate(LivingEntity mob) {
        if (!(mob instanceof PigZombie pig)) {
            return;
        }
        pig.setAngry(true);
        if (pig.getTarget() == null) {
            Player target = Mobs.nearestPlayer(pig, SEEK_RANGE);
            if (target != null) {
                pig.setTarget(target);
            }
        }
    }
}
