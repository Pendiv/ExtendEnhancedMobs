package DIV.enhancedMobs.siege;

import DIV.enhancedMobs.EnhancedMobs;
import DIV.enhancedMobs.config.SiegeConfig;
import DIV.enhancedMobs.core.MobData;
import DIV.enhancedMobs.task.FastTick;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 攻城AIの中核。設置ブロックの追跡・崩壊・復元と、破壊/設置の実行ポリシー（軽量=直接書き換え／
 * 非軽量=EntityChangeBlockEvent 発火で保護尊重）を担う。個々のモブの挙動は {@link SiegeBrain}。
 */
public final class SiegeManager {

    /** 設置ブロックの全体上限（超過時は最古から復元・破棄）。 */
    private static final int MAX_PLACED = 4096;

    private final EnhancedMobs plugin;
    private final SiegeConfig config;

    /** 鉄ピッケル相当（「壊せるか」判定用）。 */
    private final ItemStack ironPick = new ItemStack(Material.IRON_PICKAXE);

    /** 設置ブロック（挿入順＝設置順）。崩壊・復元で管理する。キーは {@code world;x;y;z}。 */
    private final Map<String, Placed> placed = new LinkedHashMap<>();

    private static final class Placed {
        final World world;
        final int x;
        final int y;
        final int z;
        final BlockData original;
        final Material material;
        final boolean sunRule;  // true=太陽露出ルール（OW丸石）／false=時間制（ネザー/エンド）
        final long placeMillis;
        long sunStart = -1L;    // 太陽露出が始まった時刻（-1=未露出）

        Placed(Block block, BlockData original, Material material, boolean sunRule, long placeMillis) {
            this.world = block.getWorld();
            this.x = block.getX();
            this.y = block.getY();
            this.z = block.getZ();
            this.original = original;
            this.material = material;
            this.sunRule = sunRule;
            this.placeMillis = placeMillis;
        }
    }

    public SiegeManager(EnhancedMobs plugin, SiegeConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    public SiegeConfig config() {
        return config;
    }

    private static String key(World world, int x, int y, int z) {
        return world.getName() + ";" + x + ";" + y + ";" + z;
    }

    // ---- 破壊 ----

    /** 鉄ピッケルで壊せる（＝攻城AIが破壊対象にできる）ブロックか。 */
    public boolean canBreak(Block block) {
        Material m = block.getType();
        if (m.isAir() || block.isLiquid()) {
            return false;
        }
        float hardness = m.getHardness();
        if (hardness < 0) {
            return false; // 黒曜石より硬い不可破壊（bedrock/barrier 等は hardness<0）
        }
        if (isPreserved(block, m)) {
            return false; // 鉱石・機能ブロック・ブロックエンティティは壊さない
        }
        // 即破壊（松明・草など hardness 0）か、鉄ピッケルでドロップが得られる＝適正ティアで採掘可能。
        return hardness == 0f || !block.getDrops(ironPick).isEmpty();
    }

    /**
     * 攻城AIが破壊してはいけないブロックか。保護対象は次の3種:
     * <ul>
     *   <li>鉱石（{@code *_ORE} ＋古代の残骸）— 自動採掘の悪用防止。</li>
     *   <li>スポナー・試練のスポナー・宝物庫 — 貴重で取り返しがつかない。</li>
     *   <li>中身ありコンテナ（チェスト・かまど・シュルカー・ホッパー等＝{@link Container}）
     *       — ドロップ無し破壊で中身が消えるのを防ぐ。</li>
     * </ul>
     * ピストン・金床・作業台・扉・看板など、その他のブロックは破壊してよい。
     */
    public boolean isPreserved(Block block, Material m) {
        if (m.name().endsWith("_ORE") || m == Material.ANCIENT_DEBRIS
                || m == Material.SPAWNER || m == Material.TRIAL_SPAWNER || m == Material.VAULT) {
            return true;
        }
        return block.getState(false) instanceof Container; // 中身ありコンテナ（軽量・スナップショット無し）
    }

    /** プレイヤー近傍のホワイトリストモブに攻城AIハンドラを登録する（周期スキャン）。 */
    public void scan() {
        if (!config.enabled) {
            return;
        }
        double r = config.radius;
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            for (Entity e : player.getNearbyEntities(r, r, r)) {
                if (e instanceof Mob mob && config.isWhitelisted(mob.getType())
                        && MobData.of(mob).isProcessed()
                        && !FastTick.isRegistered(mob, SiegeBrain.KEY)) {
                    FastTick.register(mob, SiegeBrain.KEY, new SiegeBrain(mob, this));
                }
            }
        }
    }

    /**
     * ブロックを破壊する。軽量モードは直接 AIR 化（イベント無し・保護無視）。
     * 非軽量は {@link EntityChangeBlockEvent} を発火し、キャンセルされたら破壊しない。
     * ドロップはしない（大量採掘によるアイテム氾濫を避ける軽量化方針）。
     *
     * @return 破壊できたら true
     */
    public boolean breakBlock(Entity mob, Block block) {
        if (!config.lightweightBreaking && isProtected(mob, block, Material.AIR.createBlockData())) {
            return false;
        }
        forget(block); // 万一その地点が過去の設置ブロックなら追跡解除
        block.setType(Material.AIR, false);
        return true;
    }

    // ---- 設置 ----

    /**
     * 足場ブロックを設置する。非軽量モードでは保護を尊重する。設置できたら崩壊管理に登録。
     *
     * @return 設置できたら true
     */
    public boolean placeBlock(Entity mob, Block block) {
        World world = block.getWorld();
        Material material = config.placedBlock(world);
        BlockData newData = material.createBlockData();
        if (!config.lightweightBreaking && isProtected(mob, block, newData)) {
            return false;
        }
        BlockData original = block.getBlockData();
        block.setBlockData(newData, false);
        record(block, original, material);
        return true;
    }

    /** EntityChangeBlockEvent を発火し、キャンセルされた（保護された）かを返す。 */
    private boolean isProtected(Entity mob, Block block, BlockData to) {
        EntityChangeBlockEvent event = new EntityChangeBlockEvent(mob, block, to);
        plugin.getServer().getPluginManager().callEvent(event);
        return event.isCancelled();
    }

    // ---- 設置ブロックの追跡・崩壊・復元 ----

    private void record(Block block, BlockData original, Material material) {
        boolean sunRule = material == Material.COBBLESTONE;
        placed.put(key(block.getWorld(), block.getX(), block.getY(), block.getZ()),
                new Placed(block, original, material, sunRule, now()));
        if (placed.size() > MAX_PLACED) {
            Iterator<Map.Entry<String, Placed>> it = placed.entrySet().iterator();
            if (it.hasNext()) {
                Placed oldest = it.next().getValue();
                it.remove();
                restore(oldest);
            }
        }
    }

    /** その地点を追跡から外す（復元しない）。プレイヤーが設置ブロックを壊した時など。 */
    public void forget(Block block) {
        placed.remove(key(block.getWorld(), block.getX(), block.getY(), block.getZ()));
    }

    public boolean isPlacedMaterial(Material m) {
        return m == Material.COBBLESTONE || m == Material.NETHERRACK || m == Material.END_STONE;
    }

    /** 周期タスク（1秒間隔想定）: 崩壊条件を満たした設置ブロックを元へ戻す。 */
    public void tickDecay() {
        if (placed.isEmpty()) {
            return;
        }
        long now = now();
        Iterator<Map.Entry<String, Placed>> it = placed.entrySet().iterator();
        while (it.hasNext()) {
            Placed p = it.next().getValue();
            if (!p.world.isChunkLoaded(p.x >> 4, p.z >> 4)) {
                continue; // 未ロードは触らない（アンロード時に復元済み）
            }
            if (shouldDecay(p, now)) {
                Block block = p.world.getBlockAt(p.x, p.y, p.z);
                if (block.getType() == p.material) { // まだ設置ブロックのままなら元へ戻す
                    block.setBlockData(p.original, false);
                }
                it.remove();
            }
        }
    }

    private boolean shouldDecay(Placed p, long now) {
        if (!p.sunRule) {
            // ネザー/エンド: 太陽が無いので設置からの経過時間で崩壊。
            return now - p.placeMillis >= (long) (config.netherEndDecaySeconds * 1000);
        }
        // OW丸石: 「太陽に当たって」累積 N 秒で崩壊。空が見えていて昼の間だけ露出時間を数える。
        boolean skyExposed = p.world.getHighestBlockYAt(p.x, p.z) <= p.y;
        if (skyExposed && p.world.isDayTime()) {
            if (p.sunStart < 0) {
                p.sunStart = now;
            }
            return now - p.sunStart >= (long) (config.cobbleSunDecaySeconds * 1000);
        }
        p.sunStart = -1L; // 夜・遮蔽で露出が途切れたらリセット
        return false;
    }

    /** チャンクアンロード時: そのチャンクの設置ブロックを復元して追跡から外す（永続グリーフ防止）。 */
    public void onChunkUnload(int chunkX, int chunkZ, String worldName) {
        Iterator<Map.Entry<String, Placed>> it = placed.entrySet().iterator();
        while (it.hasNext()) {
            Placed p = it.next().getValue();
            if (!p.world.getName().equals(worldName) || (p.x >> 4) != chunkX || (p.z >> 4) != chunkZ) {
                continue;
            }
            Block block = p.world.getBlockAt(p.x, p.y, p.z);
            if (block.getType() == p.material) {
                block.setBlockData(p.original, false);
            }
            it.remove();
        }
    }

    /** 無効化時: 全設置ブロックを復元する。 */
    public void restoreAll() {
        for (Placed p : new ArrayList<>(placed.values())) {
            restore(p);
        }
        placed.clear();
    }

    private void restore(Placed p) {
        if (!p.world.isChunkLoaded(p.x >> 4, p.z >> 4)) {
            return;
        }
        Block block = p.world.getBlockAt(p.x, p.y, p.z);
        if (block.getType() == p.material) {
            block.setBlockData(p.original, false);
        }
    }

    private long now() {
        return plugin.getServer().getWorlds().get(0).getGameTime() * 50L; // gameTime(tick)→ms 近似
    }
}
