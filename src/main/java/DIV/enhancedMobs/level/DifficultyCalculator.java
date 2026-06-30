package DIV.enhancedMobs.level;

import DIV.enhancedMobs.config.DimensionConfig;
import DIV.enhancedMobs.config.LocationConfig;
import DIV.enhancedMobs.config.MainConfig;
import DIV.enhancedMobs.core.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 多層的な「危険度」モデルからモブのレベルを算出する。
 *
 * <pre>
 * danger = (D_global + D_personal) * T + offset(reference)      [モブはクランプあり]
 *
 * D_global   = base
 *            + distanceFactor * ワールドスポーンからの距離
 *            + floor( cbrt( 全オンラインプレイヤーの MOB_KILLS 合計 ) )
 *            + netherValue * (ネザー訪問者数 / 全オンライン数)
 *            + endValue    * (エンド訪問者数  / 全オンライン数)
 *            + gaussian * variation                              (モブスポーン時のみ)
 *
 * D_personal = cbrt( sum_i  X_i / N_i^1.6 ) * I                 (重力 + 重要度)
 *   X_i = プレイヤー i の MOB_KILLS、N_i = プレイヤー i → モブのチャンク距離 (最小1)、
 *   対象はモブと同じワールドのプレイヤーのみ。
 *   I   = K0 / (K0 + c)、K0 = 基準プレイヤーの MOB_KILLS。
 *
 * T          = round1( 1 + sqrt(Y) / 12 )、Y = プライマリワールドの経過日数。
 * offset     = 基準プレイヤーの手動難易度調整値（OP が設定）。
 * </pre>
 *
 * <p>スポーン時の基準は最近傍プレイヤー、プレイヤー自身の表示時は本人。
 * 双方で同じメソッドを使うため、プレイヤーが見る数値とモブに適用される数値が一致する。
 */
public final class DifficultyCalculator {

    private static final double CHUNK = 16.0;
    private static final double GRAVITY_EXP = 1.6;

    private final MainConfig config;
    private final DimensionConfig dimensions;
    private final LocationConfig locations;

    public DifficultyCalculator(MainConfig config, DimensionConfig dimensions, LocationConfig locations) {
        this.config = config;
        this.dimensions = dimensions;
        this.locations = locations;
    }

    /**
     * スポーン時のレベルを算出（揺らぎあり）。[0, maxMobLevel] にクランプ。
     *
     * <p>帯クランプ（上振れの壁越え抑制）は行わない。召喚・分裂など、難易度から
     * 意図的に乖離させる個体はこちらを使う。通常スポーンは {@link #computeBandLimited} を使う。
     */
    public int compute(Location loc) {
        Player reference = nearestPlayer(loc);
        return applyPipeline(rawDanger(loc, reference, true), loc, reference, true);
    }

    /**
     * 通常スポーン用のレベル算出。{@link #compute} に「帯クランプ」を加える。
     *
     * <p>揺らぎなしの中心難易度が属する {@code band-size}（既定 100）レベル帯の上限を
     * 上振れが超えないよう頭打ちにする（例: 中心 290 → 上振れても 299）。下振れは帯を下回ってよい。
     *
     * <p>ボス例外・per-mob ボーナス持ち・召喚/分裂など、難易度から意図的に乖離する個体には
     * 用いない（壁を越える強化を潰さないため）。それらは {@link #compute} を使う。
     */
    public int computeBandLimited(Location loc) {
        Player reference = nearestPlayer(loc);
        int center = applyPipeline(rawDanger(loc, reference, false), loc, reference, false);
        int wobbled = applyPipeline(rawDanger(loc, reference, true), loc, reference, false);
        int ceiling = (Math.max(0, center) / config.bandSize) * config.bandSize + (config.bandSize - 1);
        int level = Math.min(wobbled, ceiling); // 上限のみ頭打ち（下振れは帯を割ってよい）
        if (level < 0) {
            level = 0;
        }
        if (level > config.maxMobLevel) {
            level = config.maxMobLevel;
        }
        return level;
    }

    /** プレイヤーの難易度表示値を算出（揺らぎなし・帯クランプなし。検証用の素の難易度）。 */
    public int playerDifficulty(Player player) {
        int value = applyPipeline(rawDanger(player.getLocation(), player, false),
                player.getLocation(), player, false);
        return Math.max(0, value);
    }

    /**
     * rawDanger に次元/地点スケール・最終倍率・事故救済を適用する共通パイプライン。
     * {@code clampMax} が true のときのみ [0, maxMobLevel] にクランプ（下限のみの調整は呼び出し側）。
     */
    private int applyPipeline(double rawDanger, Location loc, Player reference, boolean clampMax) {
        int value = (int) Math.round(rawDanger);
        value = dimensions.scaleLevel(loc.getWorld(), value);
        value = (int) Math.round(value * locations.multiplier(loc));
        value = (int) Math.round(value * config.finalMultiplier);
        value = (int) Math.round(applyAccidentRelief(value, reference)); // 連続死亡による事故救済
        if (clampMax) {
            if (value < 0) {
                value = 0;
            }
            if (value > config.maxMobLevel) {
                value = config.maxMobLevel;
            }
        }
        return value;
    }

    /**
     * 事故救済: 基準プレイヤーの連続死亡に応じて危険度を下げる。
     * {@code value × (1 - 永続軽減) × (1 - 臨時軽減) − 臨時実数軽減}。臨時分は MC1日で失効する。
     */
    private double applyAccidentRelief(double value, Player reference) {
        if (reference == null || !config.reliefEnabled) { // 逆デスペナルティは death-penalty.level == -1 のみ
            return value;
        }
        PlayerData pd = PlayerData.of(reference);
        long day = Bukkit.getWorlds().get(0).getGameTime() / 24000L;
        double mult = (1.0 - pd.reliefPermanentPct()) * (1.0 - pd.reliefTempPct(day));
        return value * mult - pd.reliefTempFlat(day);
    }

    private double rawDanger(Location loc, Player reference, boolean wobble) {
        double core = (globalDanger(loc, reference, wobble) + personalDanger(loc, reference)) * dayFactor();
        double offset = reference == null ? 0.0 : PlayerData.of(reference).getDifficultyOffset();
        // 警戒システム: 基準プレイヤーの警戒度に応じて危険度を底上げ（一か所での撃破蓄積、時間減衰）。
        double alert = (reference == null || !config.alertEnabled) ? 0.0
                : PlayerData.of(reference).effectiveAlertLevel(
                        Bukkit.getWorlds().get(0).getGameTime()) * config.alertLevelBonus;
        return core + offset + alert;
    }

    private double globalDanger(Location loc, Player reference, boolean wobble) {
        double danger = config.baseLevel;

        // 距離: ワールドスポーン 75% + 基準プレイヤーのリスポーン地点 25% で加重平均。
        double worldDist = horizontalDistance(loc, loc.getWorld().getSpawnLocation());
        double respawnDist = worldDist;
        if (reference != null) {
            Location respawn = reference.getRespawnLocation();
            if (respawn != null && respawn.getWorld() == loc.getWorld()) {
                respawnDist = horizontalDistance(loc, respawn);
            }
        }
        danger += config.distanceFactor * (0.75 * worldDist + 0.25 * respawnDist);

        Collection<? extends Player> online = Bukkit.getOnlinePlayers();

        long totalKills = 0;
        for (Player p : online) {
            totalKills += p.getStatistic(Statistic.MOB_KILLS);
        }
        danger += Math.floor(Math.cbrt((double) totalKills));

        int total = online.size();
        if (total > 0) {
            int netherVisitors = 0;
            int endVisitors = 0;
            for (Player p : online) {
                PlayerData pd = PlayerData.of(p);
                if (pd.hasVisitedNether()) {
                    netherVisitors++;
                }
                if (pd.hasVisitedEnd()) {
                    endVisitors++;
                }
            }
            danger += config.netherValue * ((double) netherVisitors / total);
            danger += config.endValue * ((double) endVisitors / total);
        }

        if (wobble && config.variation > 0) {
            danger += ThreadLocalRandom.current().nextGaussian() * config.variation;
        }
        return danger;
    }

    private double personalDanger(Location loc, Player reference) {
        if (reference == null) {
            return 0;
        }
        double pull = 0;
        for (Player p : loc.getWorld().getPlayers()) {
            double blockDist = Math.sqrt(sqDistXZ(loc, p.getLocation()));
            double chunkDist = Math.max(1.0, blockDist / CHUNK);
            pull += p.getStatistic(Statistic.MOB_KILLS) / Math.pow(chunkDist, GRAVITY_EXP);
        }
        if (pull <= 0) {
            return 0;
        }
        int k0 = reference.getStatistic(Statistic.MOB_KILLS);
        double importance = (double) k0 / (k0 + config.importanceHalfKills);
        return Math.cbrt(pull) * importance;
    }

    private double dayFactor() {
        long days = Bukkit.getWorlds().get(0).getGameTime() / 24000L;
        double raw = 1.0 + Math.sqrt((double) days) / 12.0;
        return Math.round(raw * 10.0) / 10.0; // 小数点第2位で四捨五入 → 小数1桁
    }

    public Player nearestPlayer(Location loc) {
        Player nearest = null;
        double best = Double.MAX_VALUE;
        for (Player p : loc.getWorld().getPlayers()) {
            double sq = sqDistXZ(loc, p.getLocation());
            if (sq < best) {
                best = sq;
                nearest = p;
            }
        }
        return nearest;
    }

    private static double horizontalDistance(Location a, Location b) {
        return Math.sqrt(sqDistXZ(a, b));
    }

    private static double sqDistXZ(Location a, Location b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }
}
