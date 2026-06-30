package DIV.enhancedMobs.listener;

import DIV.enhancedMobs.EnhancedMobs;
import DIV.enhancedMobs.core.MobData;
import DIV.enhancedMobs.task.FastTick;
import DIV.enhancedMobs.threat.ThreatKeys;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.Ghast;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.util.Vector;

import java.util.concurrent.ThreadLocalRandom;

/**
 * 脅威化の飛翔体処理: ガスト火球の誘導、エンダーマンのコーラス命中（強制ランダムTP）、
 * クモの粘糸命中（クモの巣生成）。
 */
public final class ThreatListener implements Listener {

    private static final double HOMING_RANGE = 64.0;
    private static final double HOMING_STEER = 0.12;     // 緩く誘導
    private static final int WEB_DURATION = 100;          // 設置クモの巣の寿命（tick, 5秒）
    private static final int CHORUS_TRIES = 16;
    private static final int CHORUS_SPREAD = 8;

    private final EnhancedMobs plugin;

    public ThreatListener(EnhancedMobs plugin) {
        this.plugin = plugin;
    }

    /** ガストが撃った火球を緩く誘導させる。 */
    @EventHandler(ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent event) {
        if (!plugin.mainConfig().threatEnabled || !plugin.mainConfig().threatGhast) {
            return;
        }
        if (!(event.getEntity() instanceof Fireball fireball)) {
            return;
        }
        ProjectileSource shooter = fireball.getShooter();
        if (!(shooter instanceof Ghast ghast) || !MobData.of(ghast).isProcessed()) {
            return;
        }
        FastTick.register(fireball, "ghast_homing", () -> steerFireball(fireball));
    }

    private boolean steerFireball(Fireball fireball) {
        if (!fireball.isValid() || fireball.isDead()) {
            return false;
        }
        Player target = nearestPlayer(fireball.getLocation(), HOMING_RANGE);
        if (target != null) {
            Vector to = target.getEyeLocation().toVector().subtract(fireball.getLocation().toVector());
            if (to.lengthSquared() > 1e-6) {
                Vector dir = fireball.getDirection().multiply(1.0 - HOMING_STEER)
                        .add(to.normalize().multiply(HOMING_STEER));
                if (dir.lengthSquared() > 1e-6) {
                    fireball.setDirection(dir.normalize());
                }
            }
        }
        return true;
    }

    /** コーラス命中＝強制ランダムTP、粘糸命中＝クモの巣生成。 */
    @EventHandler(ignoreCancelled = true)
    public void onHit(ProjectileHitEvent event) {
        Projectile proj = event.getEntity();
        var pdc = proj.getPersistentDataContainer();
        if (pdc.has(ThreatKeys.CHORUS, PersistentDataType.BYTE)) {
            if (event.getHitEntity() instanceof Player player) {
                chorusTeleport(player);
            }
            proj.remove();
        } else if (pdc.has(ThreatKeys.WEB, PersistentDataType.BYTE)) {
            handleWebHit(event, pdc.has(ThreatKeys.WEB_CAVE, PersistentDataType.BYTE));
            proj.remove();
        }
    }

    private void handleWebHit(ProjectileHitEvent event, boolean cave) {
        Block target = null;
        if (event.getHitEntity() instanceof LivingEntity victim) {
            target = victim.getLocation().getBlock();
            if (cave && victim instanceof Player) {
                victim.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 100, 0, true, true, true));
            }
        } else if (event.getHitBlock() != null && event.getHitBlockFace() != null) {
            target = event.getHitBlock().getRelative(event.getHitBlockFace());
        }
        placeTempWeb(target);
    }

    /** 命中地点に一時的なクモの巣を置き、寿命後に元（空気想定）へ戻す。空きマスのみ。 */
    private void placeTempWeb(Block block) {
        if (block == null || !(block.getType().isAir() || block.isReplaceable())) {
            return;
        }
        block.setType(Material.COBWEB, false);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (block.getType() == Material.COBWEB) {
                block.setType(Material.AIR, false);
            }
        }, WEB_DURATION);
    }

    /** コーラスフルーツ相当の強制ランダムテレポート（±8 ブロックの安全地点を探す）。 */
    private void chorusTeleport(Player player) {
        World world = player.getWorld();
        Location from = player.getLocation();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < CHORUS_TRIES; i++) {
            int dx = rng.nextInt(-CHORUS_SPREAD, CHORUS_SPREAD + 1);
            int dz = rng.nextInt(-CHORUS_SPREAD, CHORUS_SPREAD + 1);
            int dy = rng.nextInt(-CHORUS_SPREAD, CHORUS_SPREAD + 1);
            int x = from.getBlockX() + dx;
            int y = Math.max(world.getMinHeight() + 1, Math.min(world.getMaxHeight() - 2, from.getBlockY() + dy));
            int z = from.getBlockZ() + dz;
            Block ground = world.getBlockAt(x, y - 1, z);
            Block feet = world.getBlockAt(x, y, z);
            Block head = world.getBlockAt(x, y + 1, z);
            if (ground.getType().isSolid() && passable(feet) && passable(head)) {
                world.playSound(from, Sound.ITEM_CHORUS_FRUIT_TELEPORT, 1f, 1f);
                player.teleport(new Location(world, x + 0.5, y, z + 0.5, from.getYaw(), from.getPitch()));
                world.playSound(player.getLocation(), Sound.ITEM_CHORUS_FRUIT_TELEPORT, 1f, 1f);
                world.spawnParticle(Particle.PORTAL, player.getLocation().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0.5);
                return;
            }
        }
    }

    private static boolean passable(Block b) {
        return b.getType().isAir() || (!b.getType().isSolid() && !b.isLiquid());
    }

    private Player nearestPlayer(Location loc, double range) {
        Player best = null;
        double bestSq = range * range;
        for (Player p : loc.getWorld().getPlayers()) {
            if (p.isDead() || !p.isOnline()) {
                continue;
            }
            double sq = p.getLocation().distanceSquared(loc);
            if (sq <= bestSq) {
                bestSq = sq;
                best = p;
            }
        }
        return best;
    }
}
