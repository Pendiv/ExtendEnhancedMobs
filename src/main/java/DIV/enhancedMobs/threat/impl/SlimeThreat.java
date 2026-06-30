package DIV.enhancedMobs.threat.impl;

import DIV.enhancedMobs.threat.ThreatBehavior;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Slime;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * スライム系（スライム・マグマキューブ）脅威化:
 * <ul>
 *   <li>接触（攻撃ヒット）でプレイヤーに鈍足を付与。</li>
 *   <li>撃破（＝分裂）時に爆発し、周囲へダメージ＋鈍足。ダメージは大きさに比例し、
 *       小さすぎる個体（{@link #MIN_DAMAGE_SIZE} 未満）はダメージが入らない（鈍足のみ）。</li>
 * </ul>
 * 地形は破壊しない（マグマキューブの接触炎上はバニラ任せ）。
 */
public final class SlimeThreat extends ThreatBehavior {

    private static final int SLOW_DURATION = 80;       // 鈍足の持続（tick, 4秒）
    private static final int SLOW_AMPLIFIER = 1;        // 鈍足 II
    private static final int MIN_DAMAGE_SIZE = 2;       // これ未満の大きさはダメージ無し
    private static final double DAMAGE_PER_SIZE = 2.0;  // 爆発ダメージ = size × これ
    private static final double RADIUS_BASE = 1.5;      // 爆発半径 = base + size × per
    private static final double RADIUS_PER_SIZE = 0.7;

    @Override
    public void onHurtTarget(LivingEntity mob, LivingEntity target, EntityDamageByEntityEvent event) {
        if (target instanceof Player) {
            target.addPotionEffect(new PotionEffect(
                    PotionEffectType.SLOWNESS, SLOW_DURATION, SLOW_AMPLIFIER, true, true, true));
        }
    }

    @Override
    public void onDeath(LivingEntity mob, EntityDeathEvent event) {
        if (!(mob instanceof Slime slime)) {
            return;
        }
        int size = slime.getSize();
        Location center = slime.getLocation();
        double radius = RADIUS_BASE + size * RADIUS_PER_SIZE;
        boolean dealDamage = size >= MIN_DAMAGE_SIZE;
        double damage = size * DAMAGE_PER_SIZE;

        center.getWorld().spawnParticle(Particle.EXPLOSION, center.add(0, 0.5, 0), 1 + size);
        center.getWorld().playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 1.4f);

        double radiusSq = radius * radius;
        for (LivingEntity nearby : center.getWorld().getLivingEntities()) {
            if (nearby == slime || nearby.isDead()
                    || nearby.getLocation().distanceSquared(center) > radiusSq) {
                continue;
            }
            nearby.addPotionEffect(new PotionEffect(
                    PotionEffectType.SLOWNESS, SLOW_DURATION, SLOW_AMPLIFIER, true, true, true));
            if (dealDamage) {
                nearby.damage(damage, slime);
            }
        }
    }
}
