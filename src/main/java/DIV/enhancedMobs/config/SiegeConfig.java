package DIV.enhancedMobs.config;

import DIV.enhancedMobs.EnhancedMobs;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.EntityType;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 攻城AI（モブの包括的強化: 進路障害破壊・光源破壊・足場設置・検知範囲増加）の設定。
 *
 * <p>処理は各プレイヤーの {@link #radius} 内に居るホワイトリスト種別のレベル付きモブにのみ働く。
 */
public final class SiegeConfig {

    public final boolean enabled;
    /** 各プレイヤーからこの距離内のモブだけが攻城AIを回す。 */
    public final double radius;
    /** true=直接書き換え（イベント無し・保護無視・軽量）／false=EntityChangeBlockEvent発火（保護尊重）。 */
    public final boolean lightweightBreaking;
    /** 光源狙い（消極的破壊）の探索半径。 */
    public final int lightRadius;
    /** 採掘速度の倍率（バニラ鉄ピッケル相当の破壊時間に対する係数。大きいほど速い）。 */
    public final double miningSpeed;
    /** プレイヤー追跡中、この tick 数だけ移動できなければ「詰まった」とみなし掘削を始める。 */
    public final int stuckTicks;
    /** 設置丸石が太陽露出後に崩壊するまでの秒数（オーバーワールド）。 */
    public final double cobbleSunDecaySeconds;
    /** 設置ブロックが崩壊するまでの秒数（ネザー/エンド、太陽が無いため時間制）。 */
    public final double netherEndDecaySeconds;

    private final Set<EntityType> whitelist;

    /** 既定ホワイトリスト（二足歩行の人型＋変わり種ウォーデン）。 */
    private static final List<String> DEFAULT_WHITELIST = List.of(
            "ZOMBIE", "ZOMBIE_VILLAGER", "HUSK", "DROWNED", "ZOMBIFIED_PIGLIN",
            "PIGLIN", "PIGLIN_BRUTE", "SKELETON", "STRAY", "WITHER_SKELETON", "BOGGED",
            "PILLAGER", "VINDICATOR", "EVOKER", "ILLUSIONER", "WITCH", "WARDEN");

    public SiegeConfig(EnhancedMobs plugin) {
        FileConfiguration c = plugin.getConfig();
        this.enabled = c.getBoolean("siege.enabled", true);
        this.radius = c.getDouble("siege.radius", 128.0);
        this.lightweightBreaking = c.getBoolean("siege.lightweight-breaking", true);
        this.lightRadius = c.getInt("siege.light-radius", 4);
        this.miningSpeed = c.getDouble("siege.mining-speed", 1.0);
        this.stuckTicks = c.getInt("siege.stuck-ticks", 20);
        this.cobbleSunDecaySeconds = c.getDouble("siege.cobble-sun-decay-seconds", 10.0);
        this.netherEndDecaySeconds = c.getDouble("siege.nether-end-decay-seconds", 30.0);

        List<String> names = c.getStringList("siege.whitelist");
        if (names.isEmpty()) {
            names = DEFAULT_WHITELIST;
        }
        Set<EntityType> set = EnumSet.noneOf(EntityType.class);
        for (String name : names) {
            try {
                set.add(EntityType.valueOf(name.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("[siege] 不明なエンティティ種別をスキップ: " + name);
            }
        }
        this.whitelist = set;
    }

    public boolean isWhitelisted(EntityType type) {
        return whitelist.contains(type);
    }

    /** その次元で足場に設置するブロック。OW=丸石 / ネザー=ネザーラック / エンド=エンドストーン。 */
    public Material placedBlock(World world) {
        return switch (world.getEnvironment()) {
            case NETHER -> Material.NETHERRACK;
            case THE_END -> Material.END_STONE;
            default -> Material.COBBLESTONE;
        };
    }
}
