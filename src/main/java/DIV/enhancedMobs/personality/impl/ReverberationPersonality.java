package DIV.enhancedMobs.personality.impl;

import DIV.enhancedMobs.EnhancedMobs;
import DIV.enhancedMobs.personality.Personality;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/**
 * 残響: 攻撃するたびに自身の攻撃力が累積上昇する。通常ヒットで +1.5%、相手に防がれた場合は +4.5%。
 *
 * <p>累積は単一の {@code MULTIPLY_SCALAR_1} モディファイアの量を毎回読み直して積み増す方式。
 * モディファイアはエンティティ NBT に焼かれるため、再起動・アンロードを跨いでも積み上がりが残る。
 */
public final class ReverberationPersonality extends Personality {

    private final NamespacedKey key = new NamespacedKey(EnhancedMobs.get(), "personality_reverberation");

    /** 通常ヒット時の攻撃力上昇（割合）。 */
    private static final double PER_HIT = 0.015;
    /** 防がれた場合の攻撃力上昇（割合）。 */
    private static final double PER_BLOCKED = 0.045;

    public ReverberationPersonality() {
        super("reverberation", "残響");
    }

    @Override
    public void onHurtTarget(LivingEntity mob, LivingEntity target, EntityDamageByEntityEvent event) {
        AttributeInstance inst = mob.getAttribute(Attribute.ATTACK_DAMAGE);
        if (inst == null) {
            return; // ATTACK_DAMAGE を持たないモブ（クリーパー等）には乗らない
        }
        boolean blocked = target instanceof Player player && player.isBlocking();
        double increment = blocked ? PER_BLOCKED : PER_HIT;

        // 既存の残響モディファイアを読み取り、量を積み増して付け直す。
        double current = 0.0;
        for (AttributeModifier modifier : inst.getModifiers()) {
            if (key.equals(modifier.getKey())) {
                current = modifier.getAmount();
                inst.removeModifier(modifier);
            }
        }
        inst.addModifier(new AttributeModifier(
                key, current + increment, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
    }
}
