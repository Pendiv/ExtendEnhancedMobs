package DIV.enhancedMobs.siege;

import DIV.enhancedMobs.config.SiegeConfig;
import DIV.enhancedMobs.core.MobData;
import DIV.enhancedMobs.task.FastTick;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.EnumSet;
import java.util.Set;

/**
 * 1 体のモブの攻城AI（{@link FastTick} ハンドラ）。毎tick:
 * <ol>
 *   <li>採掘中なら硬度比例で進捗を進め、達したら破壊。</li>
 *   <li>消極的: 半径内に見通せる光源があれば近づいて壊す（遮蔽があれば認知しない）。</li>
 *   <li>能動: プレイヤー追跡中に詰まったら、進行方向の障害ブロックを掘る。</li>
 *   <li>足場: 対象が上なら柱、進路が落ちているなら橋を架ける。</li>
 * </ol>
 * 対象が消滅・遠ざかった・無効化されたら false を返して登録解除する。
 */
public final class SiegeBrain implements FastTick.Handler {

    public static final String KEY = "siege";

    /** 消極的破壊で狙う光源ブロック。 */
    private static final Set<Material> LIGHT_SOURCES = EnumSet.of(
            Material.TORCH, Material.WALL_TORCH, Material.SOUL_TORCH, Material.SOUL_WALL_TORCH,
            Material.REDSTONE_TORCH, Material.REDSTONE_WALL_TORCH, Material.LANTERN, Material.SOUL_LANTERN,
            Material.GLOWSTONE, Material.SEA_LANTERN, Material.JACK_O_LANTERN, Material.SHROOMLIGHT,
            Material.END_ROD, Material.OCHRE_FROGLIGHT, Material.VERDANT_FROGLIGHT, Material.PEARLESCENT_FROGLIGHT);

    private final Mob mob;
    private final SiegeManager manager;
    private final SiegeConfig config;

    // 採掘状態
    private Block miningBlock;
    private double miningProgress; // 経過秒
    private double miningNeeded;   // 必要秒

    // スタック検知
    private double lastX;
    private double lastZ;
    private int stuckCounter;

    // 柱積みの保留設置（跳躍後に足元へ設置する地点）
    private Block pendingPillar;
    private int pendingPillarTtl;

    public SiegeBrain(LivingEntity mob, SiegeManager manager) {
        this.mob = (Mob) mob;
        this.manager = manager;
        this.config = manager.config();
        this.lastX = mob.getLocation().getX();
        this.lastZ = mob.getLocation().getZ();
    }

    @Override
    public boolean tick() {
        if (!mob.isValid() || mob.isDead() || !MobData.of(mob).isProcessed()) {
            clearCrack();
            return false;
        }
        Player nearest = nearestPlayer();
        if (nearest == null) {
            clearCrack();
            return false; // r128 外 → 登録解除
        }

        // 1. 採掘継続
        if (miningBlock != null) {
            continueMining();
            return true;
        }

        // 2. 消極的: 見通せる光源を壊す
        Block light = findReachableLight();
        if (light != null) {
            if (adjacent(light)) {
                startMining(light);
            } else {
                mob.getPathfinder().moveTo(light.getLocation().add(0.5, 0.5, 0.5));
            }
            return true;
        }

        // 3/4. 能動掘削・足場（プレイヤーを狙っている時のみ）
        Player target = mob.getTarget() instanceof Player p ? p : null;
        if (target != null) {
            updateStuck();
            handlePillarPending();
            if (pendingPillar == null) {
                driveTowards(target);
            }
        } else {
            stuckCounter = 0;
        }
        return true;
    }

    // ---- 採掘 ----

    private void startMining(Block block) {
        if (!manager.canBreak(block)) {
            return;
        }
        miningBlock = block;
        miningProgress = 0;
        miningNeeded = breakSeconds(block);
    }

    private void continueMining() {
        // 対象が消えた/変わった/モブが離れたら中断
        if (!mob.isValid() || miningBlock.getType().isAir() || !manager.canBreak(miningBlock)
                || miningBlock.getLocation().add(0.5, 0.5, 0.5).distanceSquared(mob.getLocation()) > 16.0) {
            clearCrack();
            miningBlock = null;
            return;
        }
        miningProgress += 0.05; // 1 tick = 0.05 秒
        float progress = (float) Math.min(1.0, miningProgress / Math.max(0.05, miningNeeded));
        showCrack(miningBlock, progress);
        if (miningProgress >= miningNeeded) {
            showCrack(miningBlock, 0f);
            manager.breakBlock(mob, miningBlock);
            miningBlock = null;
        }
    }

    private void clearCrack() {
        if (miningBlock != null && miningBlock.getWorld().isChunkLoaded(
                miningBlock.getX() >> 4, miningBlock.getZ() >> 4)) {
            showCrack(miningBlock, 0f);
        }
    }

    /** 採掘のひび割れ進捗を近傍プレイヤーへ送る（{@code sendBlockDamage} は Player のみのAPI）。 */
    private void showCrack(Block block, float progress) {
        Location loc = block.getLocation();
        for (Player p : block.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(loc) <= 32 * 32) {
                p.sendBlockDamage(loc, progress, mob);
            }
        }
    }

    /** 硬度比例の破壊時間（秒）。即破壊ブロックは 1 tick。 */
    private double breakSeconds(Block block) {
        float hardness = block.getType().getHardness();
        if (hardness <= 0f) {
            return 0.05;
        }
        return Math.max(0.05, hardness * 1.5 / Math.max(0.1, config.miningSpeed));
    }

    // ---- 消極的光源破壊 ----

    private Block findReachableLight() {
        int r = config.lightRadius;
        Location eye = mob.getEyeLocation();
        Block origin = mob.getLocation().getBlock();
        Block best = null;
        double bestSq = Double.MAX_VALUE;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    Block b = origin.getRelative(dx, dy, dz);
                    if (!LIGHT_SOURCES.contains(b.getType()) || !manager.canBreak(b)) {
                        continue;
                    }
                    double sq = b.getLocation().add(0.5, 0.5, 0.5).distanceSquared(eye);
                    if (sq < bestSq && hasLineOfSight(eye, b)) {
                        bestSq = sq;
                        best = b;
                    }
                }
            }
        }
        return best;
    }

    /** モブの目から光源まで遮蔽が無いか（途中に固体ブロックがあれば認知しない）。 */
    private boolean hasLineOfSight(Location eye, Block target) {
        Vector dir = target.getLocation().add(0.5, 0.5, 0.5).toVector().subtract(eye.toVector());
        double dist = dir.length();
        if (dist < 1e-4) {
            return true;
        }
        RayTraceResult hit = eye.getWorld().rayTraceBlocks(
                eye, dir.normalize(), dist, FluidCollisionMode.NEVER, true);
        if (hit == null || hit.getHitBlock() == null) {
            return true;
        }
        Block hb = hit.getHitBlock();
        return hb.getX() == target.getX() && hb.getY() == target.getY() && hb.getZ() == target.getZ();
    }

    private boolean adjacent(Block block) {
        return block.getLocation().add(0.5, 0.5, 0.5).distanceSquared(mob.getEyeLocation()) <= 9.0; // ~3m
    }

    // ---- 能動掘削・足場 ----

    private void updateStuck() {
        Location loc = mob.getLocation();
        double moved = Math.hypot(loc.getX() - lastX, loc.getZ() - lastZ);
        if (moved < 0.05) {
            stuckCounter++;
        } else {
            stuckCounter = 0;
        }
        lastX = loc.getX();
        lastZ = loc.getZ();
    }

    private void driveTowards(Player target) {
        boolean stuck = stuckCounter >= config.stuckTicks;
        double dy = target.getLocation().getY() - mob.getLocation().getY();
        double horiz = horizontalDistance(target);

        // 掘削は「詰まった時のみ」: 進行方向の障害を掘る。
        if (stuck) {
            Block obstacle = obstacleInFront(target);
            if (obstacle != null) {
                startMining(obstacle);
                return;
            }
        }
        // 足場づくりは積極的に（詰まりを待たない）。対象が上にいれば柱を積む。
        if (dy > 1.0 && horiz < 6.0 && mob.isOnGround()) {
            startPillar();
            return;
        }
        // 進路の足元が落ちていれば常に橋を架ける（穴が無ければ tryBridge は何もしない）。
        tryBridge(target);
    }

    /** 進行方向 1 マス先の足元/頭の高さにある破壊可能ブロック（足元優先）。 */
    private Block obstacleInFront(Player target) {
        Vector dir = horizontalDir(target);
        Location loc = mob.getLocation();
        int ax = loc.getBlockX() + (int) Math.round(dir.getX());
        int az = loc.getBlockZ() + (int) Math.round(dir.getZ());
        int fy = loc.getBlockY();
        Block foot = loc.getWorld().getBlockAt(ax, fy, az);
        if (manager.canBreak(foot)) {
            return foot;
        }
        Block head = loc.getWorld().getBlockAt(ax, fy + 1, az);
        return manager.canBreak(head) ? head : null;
    }

    private void startPillar() {
        Location loc = mob.getLocation();
        Block feet = loc.getWorld().getBlockAt(loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
        // 跳躍して、浮いた隙にこの足元へ設置する。
        mob.setVelocity(mob.getVelocity().setY(0.42));
        pendingPillar = feet;
        pendingPillarTtl = 10;
    }

    private void handlePillarPending() {
        if (pendingPillar == null) {
            return;
        }
        if (pendingPillarTtl-- <= 0) {
            pendingPillar = null;
            return;
        }
        // モブが 1 マス分浮き、足元が空いたら設置。
        if (mob.getLocation().getY() >= pendingPillar.getY() + 0.9 && pendingPillar.getType().isAir()) {
            manager.placeBlock(mob, pendingPillar);
            pendingPillar = null;
        }
    }

    /** 進行方向の足場（足元の 1 つ下）が無く落ちているなら、そこへ橋ブロックを置く。 */
    private void tryBridge(Player target) {
        Vector dir = horizontalDir(target);
        Location loc = mob.getLocation();
        int ax = loc.getBlockX() + (int) Math.round(dir.getX());
        int az = loc.getBlockZ() + (int) Math.round(dir.getZ());
        Block aheadFloor = loc.getWorld().getBlockAt(ax, loc.getBlockY() - 1, az);
        Block aheadFeet = loc.getWorld().getBlockAt(ax, loc.getBlockY(), az);
        // 進む先の足場が空 かつ さらに下も空（＝落下する）なら橋を架ける。頭上の通路は塞がっていないこと。
        if (passable(aheadFloor) && aheadFeet.getType().isAir()
                && passable(loc.getWorld().getBlockAt(ax, loc.getBlockY() - 2, az))) {
            manager.placeBlock(mob, aheadFloor);
        }
    }

    private static boolean passable(Block b) {
        return b.getType().isAir() || (!b.getType().isSolid() && !b.isLiquid());
    }

    // ---- 共通 ----

    private Player nearestPlayer() {
        double rSq = config.radius * config.radius;
        Player best = null;
        double bestSq = rSq;
        for (Player p : mob.getWorld().getPlayers()) {
            if (p.isDead() || !p.isOnline()) {
                continue;
            }
            double sq = p.getLocation().distanceSquared(mob.getLocation());
            if (sq <= bestSq) {
                bestSq = sq;
                best = p;
            }
        }
        return best;
    }

    private Vector horizontalDir(Player target) {
        Vector d = target.getLocation().toVector().subtract(mob.getLocation().toVector()).setY(0);
        if (d.lengthSquared() < 1e-6) {
            return mob.getLocation().getDirection().setY(0).normalize();
        }
        return d.normalize();
    }

    private double horizontalDistance(Player target) {
        double dx = target.getLocation().getX() - mob.getLocation().getX();
        double dz = target.getLocation().getZ() - mob.getLocation().getZ();
        return Math.hypot(dx, dz);
    }
}
