package DIV.enhancedMobs.threat.impl;

import DIV.enhancedMobs.core.Mobs;
import DIV.enhancedMobs.threat.ThreatBehavior;
import DIV.enhancedMobs.threat.ThreatKeys;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

/**
 * エンダーマン脅威化: 時折プレイヤーへコーラスフルーツを投擲する。被弾すると強制的に
 * コーラスフルーツのランダムテレポートが発動し、安置から引き摺り出される（着弾処理は
 * {@link DIV.enhancedMobs.listener.ThreatListener}）。
 */
public final class EndermanThreat extends ThreatBehavior {

    /** tick あたりの投擲確率（{@code Mobs.chancePerTick} 経由で間隔に換算）。 */
    private static final double THROW_CHANCE_PER_TICK = 0.02;
    private static final double RANGE = 24.0;
    private static final double SPEED = 1.4;

    @Override
    public void tick(LivingEntity mob) {
        Player target = Mobs.nearestPlayer(mob, RANGE);
        if (target == null || !Mobs.chancePerTick(THROW_CHANCE_PER_TICK)) {
            return;
        }
        Snowball ball = mob.getWorld().spawn(mob.getEyeLocation(), Snowball.class);
        ball.setShooter(mob);
        ball.setItem(new ItemStack(Material.CHORUS_FRUIT));
        ball.getPersistentDataContainer().set(ThreatKeys.CHORUS, PersistentDataType.BYTE, (byte) 1);
        Vector dir = target.getEyeLocation().toVector().subtract(mob.getEyeLocation().toVector());
        if (dir.lengthSquared() > 1e-6) {
            ball.setVelocity(dir.normalize().multiply(SPEED));
        }
        mob.getWorld().playSound(mob.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.6f);
    }
}
