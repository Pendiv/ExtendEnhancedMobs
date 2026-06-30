package DIV.enhancedMobs.personality.impl;

import DIV.enhancedMobs.personality.Personality;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * 健忘症: プレイヤーを攻撃すると、その相手に衰弱 Lv2 を付与する。
 */
public final class AmnesiaPersonality extends Personality {

    /** 衰弱の持続（tick）。被弾のたびにリフレッシュされる。 */
    private static final int WEAKNESS_DURATION = 100;
    /** amplifier 1 = 衰弱 Lv2。 */
    private static final int WEAKNESS_AMPLIFIER = 1;

    public AmnesiaPersonality() {
        super("amnesia", "健忘症");
    }

    @Override
    public void onHurtTarget(LivingEntity mob, LivingEntity target, EntityDamageByEntityEvent event) {
        if (target instanceof Player) {
            target.addPotionEffect(new PotionEffect(
                    PotionEffectType.WEAKNESS, WEAKNESS_DURATION, WEAKNESS_AMPLIFIER, true, true, true));
        }
    }
}
