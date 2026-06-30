package DIV.enhancedMobs.threat.impl;

import DIV.enhancedMobs.EnhancedMobs;
import DIV.enhancedMobs.core.EntityState;
import DIV.enhancedMobs.core.Mobs;
import DIV.enhancedMobs.threat.ThreatBehavior;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.entity.Witch;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;
import org.bukkit.util.Vector;

import java.util.concurrent.ThreadLocalRandom;

/**
 * 支援魔女: 毒は残留（リンガリング）で投擲し、回復・俊敏のスプラッシュは「1.2 秒溜めてから足元へ」
 * 投げる（俊敏は近くの敵対モブへ投げて群れを強化することも）。群れの司令塔として機能させる。
 */
public final class WitchThreat extends ThreatBehavior {

    private static final double RANGE = 24.0;
    private static final double ACT_CHANCE_PER_TICK = 0.06;
    private static final long WINDUP_TICKS = 24L;       // 溜め（1.2 秒）
    private static final double ALLY_RANGE = 12.0;

    @Override
    public void tick(LivingEntity mob) {
        if (!(mob instanceof Witch witch) || EntityState.hasFlag(witch, "witch_windup")) {
            return;
        }
        Player target = Mobs.nearestPlayer(witch, RANGE);
        if (target == null || !Mobs.chancePerTick(ACT_CHANCE_PER_TICK)) {
            return;
        }
        if (ThreadLocalRandom.current().nextBoolean()) {
            throwLingeringPoison(witch, target);   // 攻撃: 残留毒
        } else {
            startSupportWindup(witch);             // 支援: 溜めてから足元へ回復/俊敏
        }
    }

    /** 残留する毒（リンガリングポーション）をプレイヤーへ投擲。 */
    private void throwLingeringPoison(Witch witch, Player target) {
        ItemStack item = potion(Material.LINGERING_POTION, PotionType.POISON);
        ThrownPotion pot = witch.launchProjectile(ThrownPotion.class);
        pot.setItem(item);
        Vector dir = target.getEyeLocation().toVector().subtract(witch.getEyeLocation().toVector());
        if (dir.lengthSquared() > 1e-6) {
            pot.setVelocity(dir.normalize().multiply(0.8));
        }
    }

    /** 溜めモーション（1.2 秒）。その後、足元へ回復、または足元/味方へ俊敏を投げる。 */
    private void startSupportWindup(Witch witch) {
        EntityState.setFlag(witch, "witch_windup", (int) WINDUP_TICKS + 5);
        // 溜めの予兆（音＋魔女パーティクルの一吹き）。即使用だと分かりづらいので 1.2 秒見せる。
        witch.getWorld().playSound(witch.getLocation(), Sound.ENTITY_WITCH_DRINK, 1f, 0.8f);
        witch.getWorld().spawnParticle(Particle.WITCH, witch.getEyeLocation(), 30, 0.3, 0.5, 0.3, 0.02);
        EnhancedMobs plugin = EnhancedMobs.get();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!witch.isValid() || witch.isDead()) {
                return;
            }
            if (ThreadLocalRandom.current().nextBoolean()) {
                throwSplashDown(witch, PotionType.HEALING);  // 足元へ回復
            } else {
                Mob ally = nearestAlly(witch);
                if (ally != null) {
                    throwSplashAt(witch, ally.getEyeLocation(), PotionType.SWIFTNESS); // 味方へ俊敏
                } else {
                    throwSplashDown(witch, PotionType.SWIFTNESS);                       // 足元へ俊敏
                }
            }
        }, WINDUP_TICKS);
    }

    private void throwSplashDown(Witch witch, PotionType type) {
        ThrownPotion pot = witch.launchProjectile(ThrownPotion.class);
        pot.setItem(potion(Material.SPLASH_POTION, type));
        pot.setVelocity(new Vector(0, -0.6, 0)); // 足元へ落とす
    }

    private void throwSplashAt(Witch witch, Location to, PotionType type) {
        ThrownPotion pot = witch.launchProjectile(ThrownPotion.class);
        pot.setItem(potion(Material.SPLASH_POTION, type));
        Vector dir = to.toVector().subtract(witch.getEyeLocation().toVector());
        if (dir.lengthSquared() > 1e-6) {
            pot.setVelocity(dir.normalize().multiply(0.7));
        }
    }

    private ItemStack potion(Material material, PotionType type) {
        ItemStack item = new ItemStack(material);
        if (item.getItemMeta() instanceof PotionMeta meta) {
            meta.setBasePotionType(type);
            item.setItemMeta(meta);
        }
        return item;
    }

    /** 俊敏を分け与える近くの敵対モブ（自分以外）。 */
    private Mob nearestAlly(Witch witch) {
        Mob best = null;
        double bestSq = ALLY_RANGE * ALLY_RANGE;
        for (var e : witch.getNearbyEntities(ALLY_RANGE, ALLY_RANGE, ALLY_RANGE)) {
            if (e instanceof Mob other && other != witch && !other.isDead()
                    && other instanceof org.bukkit.entity.Monster) {
                double sq = other.getLocation().distanceSquared(witch.getLocation());
                if (sq < bestSq) {
                    bestSq = sq;
                    best = other;
                }
            }
        }
        return best;
    }
}
