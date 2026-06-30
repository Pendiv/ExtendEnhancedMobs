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
 * クモ系脅威化: 時折プレイヤーへ粘糸を射出する。命中地点にクモの巣を生成して足止めする
 * （洞窟グモは追加で毒。着弾処理は {@link DIV.enhancedMobs.listener.ThreatListener}）。
 */
public final class SpiderThreat extends ThreatBehavior {

    private static final double SHOOT_CHANCE_PER_TICK = 0.025;
    private static final double RANGE = 20.0;
    private static final double SPEED = 1.6;

    private final boolean cave;

    public SpiderThreat(boolean cave) {
        this.cave = cave;
    }

    @Override
    public void tick(LivingEntity mob) {
        Player target = Mobs.nearestPlayer(mob, RANGE);
        if (target == null || !Mobs.chancePerTick(SHOOT_CHANCE_PER_TICK)) {
            return;
        }
        Snowball ball = mob.getWorld().spawn(mob.getEyeLocation(), Snowball.class);
        ball.setShooter(mob);
        ball.setItem(new ItemStack(Material.COBWEB));
        ball.getPersistentDataContainer().set(ThreatKeys.WEB, PersistentDataType.BYTE, (byte) 1);
        if (cave) {
            ball.getPersistentDataContainer().set(ThreatKeys.WEB_CAVE, PersistentDataType.BYTE, (byte) 1);
        }
        Vector dir = target.getLocation().toVector().subtract(mob.getEyeLocation().toVector());
        if (dir.lengthSquared() > 1e-6) {
            ball.setVelocity(dir.normalize().multiply(SPEED));
        }
        mob.getWorld().playSound(mob.getLocation(), Sound.ENTITY_SPIDER_AMBIENT, 1f, 1.4f);
    }
}
