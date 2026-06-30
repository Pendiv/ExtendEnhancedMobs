package DIV.enhancedMobs.config;

import DIV.enhancedMobs.EnhancedMobs;
import DIV.enhancedMobs.item.ItemSkills;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.HashSet;
import java.util.Set;

/** 有効化時に一度だけ読み込む config.yml の値のスナップショット。 */
public final class MainConfig {

    public final boolean levelingEnabled;
    public final int maxMobLevel;
    /** 100 レベルごとの「壁」幅。特性数上限・ステータス倍率・上振れクランプが共有する帯の単位。 */
    public final int bandSize;
    public final double distanceFactor;
    public final double finalMultiplier;
    public final double rangedDamageFactor;

    public final boolean enhancementEnabled;
    public final double itemXpMultiplier;
    public final int coarseDraws;
    public final double enhHealth;
    public final double enhArmor;
    public final double enhAttack;
    public final double enhSpeed;
    public final double maxSpeedBonus;
    /** レベル帯ごとに per-step ステータスへ掛かる倍率の底。実倍率は {@code 倍率^帯番号}。 */
    public final double bandStatMultiplier;

    /** 個性（レベル非依存・隠匿・一様ランダムのモブ固有強化）を配布するか。 */
    public final boolean personalityEnabled;

    /** ゾンビ系・スケルトン系へ青染め革帽子を被せるか。 */
    public final boolean leatherCapEnabled;

    // ---- 探知範囲（全レベル付きモブの FOLLOW_RANGE を倍率ランダム抽選で拡張） ----
    public final boolean detectionEnabled;
    /** FOLLOW_RANGE 倍率の下限。 */
    public final double detectionMinMult;
    /** FOLLOW_RANGE 倍率の上限。各モブはこの範囲から一様抽選した倍率を得る。 */
    public final double detectionMaxMult;

    public final boolean traitsEnabled;
    public final int traitMaxCount;
    /** レベル帯が 1 つ上がるごとに特性数上限へ加算される個数。 */
    public final int traitBandBonus;
    public final double traitSuppression;
    public final int traitTickInterval;
    public final double traitCostFactor;
    public final int traitGlobalMaxRank;

    public final boolean logTraitedSpawns;
    public final int baseLevel;
    public final double variation;
    public final double netherValue;
    public final double endValue;
    public final double importanceHalfKills;

    // ---- 警戒システム（一か所での撃破の蓄積で警戒度が上がり、近傍モブのレベルを底上げ。時間で減衰） ----
    public final boolean alertEnabled;
    /** 撃破を蓄積するアンカー半径（ブロック）。これを超えて移動するとアンカーが移り蓄積はリセット。 */
    public final double alertRadius;
    /** アンカー内での敵対モブ 1 体撃破あたりの蓄積ポイント。 */
    public final double alertKillValue;
    /** 警戒度を 1 上げるのに必要な蓄積ポイント。 */
    public final double alertThreshold;
    /** 警戒度の上限。 */
    public final int alertMaxLevel;
    /** 撃破が無いままこの tick 数が経つごとに警戒度が 1 下がる（遅延減衰）。 */
    public final long alertDecayTicks;
    /** 警戒度 1 あたり、湧くモブのレベル（危険度）に加算する量（最終倍率の手前に乗る）。 */
    public final double alertLevelBonus;

    // ---- 脅威化（MOB ごとの個別強化） ----
    public final boolean threatEnabled;
    public final boolean threatCreeper;
    public final boolean threatEnderman;
    public final boolean threatPiglin;
    public final boolean threatSpider;
    public final boolean threatSlime;
    public final boolean threatWitch;
    public final boolean threatGhast;

    public final boolean glowEnabled;
    public final int glowStrongLevel;
    public final boolean headEnabled;
    public final double headViewDistance;

    // ---- デスペナルティ（単一ダイヤル -1〜4。死亡関連の罰をまとめて制御） ----
    /** death-penalty.level（-1〜4）。値が大きいほど罰が累積して重くなる。 */
    public final int deathPenaltyLevel;
    /** 事故救済（リスキルで危険度低下＝逆デスペナルティ）が有効か。level == -1 のときのみ。 */
    public final boolean reliefEnabled;
    /** リスポーン罰（満腹度を回復させず減少・HPを最大の75%にする）が有効か。level >= 1。 */
    public final boolean respawnPenalty;

    public final boolean graveEnabled;
    public final Set<String> graveDisabledWorlds;
    /** 墓が失効するか。false なら永続（回収するまで残る）。level <= 1 で永続。 */
    public final boolean graveExpires;
    /** 墓の失効までの実時間（ミリ秒）。{@link #graveExpires} が true のときのみ意味を持つ。 */
    public final long graveExpiryMillis;
    public final double graveRange;
    public final int graveSearchRadius;
    public final boolean graveCommandEnabled;
    /** 墓へ回収される割合（0.0〜1.0）。残りは死亡地点に散らばる。デスペナルティ値が常に 1.0 に固定。 */
    public final double graveRecoveryRate;
    /** 墓入りする耐久ありアイテムが失う耐久の最大割合（%）。デスペナルティ値が常に 0 に固定。 */
    public final double graveDurabilityLossMax;
    /** 墓入りする強化品が失う総経験値の割合（%）。デスペナルティ値が常に 0 に固定。 */
    public final double graveXpLoss;

    /** config の skills.* で無効化されたレベリングスキル id。抽選も発動も行われない。 */
    private final Set<String> disabledSkills;

    public MainConfig(EnhancedMobs plugin) {
        FileConfiguration c = plugin.getConfig();
        this.levelingEnabled = c.getBoolean("leveling.enabled", true);
        this.maxMobLevel = c.getInt("leveling.max-mob-level", 500);
        this.bandSize = Math.max(1, c.getInt("leveling.band-size", 100));
        this.distanceFactor = c.getDouble("leveling.distance-factor", 0.02);
        this.finalMultiplier = c.getDouble("leveling.final-multiplier", 0.72);
        this.rangedDamageFactor = c.getDouble("leveling.ranged-damage-factor", 0.4);
        this.enhancementEnabled = c.getBoolean("enhancement.enabled", true);
        this.itemXpMultiplier = c.getDouble("enhancement.xp-multiplier", 1.0);
        this.coarseDraws = c.getInt("enhancement.coarse-draws", 10);
        this.enhHealth = c.getDouble("enhancement.per-step.health", 1.0);
        this.enhArmor = c.getDouble("enhancement.per-step.armor", 0.5);
        this.enhAttack = c.getDouble("enhancement.per-step.attack-damage", 0.25);
        this.enhSpeed = c.getDouble("enhancement.per-step.movement-speed", 0.005);
        this.maxSpeedBonus = c.getDouble("enhancement.max-speed-bonus", 0.3);
        this.bandStatMultiplier = c.getDouble("enhancement.band-stat-multiplier", 1.5);
        this.personalityEnabled = c.getBoolean("personality.enabled", true);
        this.leatherCapEnabled = c.getBoolean("mob-gear.leather-cap", true);
        this.detectionEnabled = c.getBoolean("detection.enabled", true);
        this.detectionMinMult = c.getDouble("detection.min-multiplier", 2.0);
        this.detectionMaxMult = c.getDouble("detection.max-multiplier", 15.0);
        this.traitsEnabled = c.getBoolean("traits.enabled", true);
        this.traitMaxCount = c.getInt("traits.max-count", 4);
        this.traitBandBonus = c.getInt("traits.band-bonus", 2);
        this.traitSuppression = c.getDouble("traits.suppression", 0.1);
        this.traitTickInterval = c.getInt("traits.tick-interval", 20);
        this.traitCostFactor = c.getDouble("traits.cost-factor", 1.0);
        this.traitGlobalMaxRank = c.getInt("traits.global-max-rank", 5);
        this.logTraitedSpawns = c.getBoolean("logging.traited-spawns", false);
        this.baseLevel = c.getInt("default-difficulty.base", 1);
        this.variation = c.getDouble("default-difficulty.variation", 2.0);
        this.netherValue = c.getDouble("danger.nether-value", 16.0);
        this.endValue = c.getDouble("danger.end-value", 25.0);
        this.importanceHalfKills = c.getDouble("danger.importance-half-kills", 100.0);
        this.alertEnabled = c.getBoolean("alert.enabled", true);
        this.alertRadius = c.getDouble("alert.radius", 24.0);
        this.alertKillValue = c.getDouble("alert.kill-value", 1.0);
        this.alertThreshold = c.getDouble("alert.threshold", 20.0);
        this.alertMaxLevel = c.getInt("alert.max-level", 10);
        this.alertDecayTicks = c.getLong("alert.decay-ticks", 2400L);
        this.alertLevelBonus = c.getDouble("alert.level-bonus", 10.0);
        this.threatEnabled = c.getBoolean("threat.enabled", true);
        this.threatCreeper = c.getBoolean("threat.creeper", true);
        this.threatEnderman = c.getBoolean("threat.enderman", true);
        this.threatPiglin = c.getBoolean("threat.zombified-piglin", true);
        this.threatSpider = c.getBoolean("threat.spider", true);
        this.threatSlime = c.getBoolean("threat.slime", true);
        this.threatWitch = c.getBoolean("threat.witch", true);
        this.threatGhast = c.getBoolean("threat.ghast", true);
        this.glowEnabled = c.getBoolean("display.glow.enabled", true);
        this.glowStrongLevel = c.getInt("display.glow.strong-level", 100);
        this.headEnabled = c.getBoolean("display.head.enabled", true);
        this.headViewDistance = c.getDouble("display.head.view-distance", 32.0);
        // デスペナルティの単一ダイヤル。墓の損失系（回収率・耐久・XP・失効）を全上書きする。
        this.deathPenaltyLevel = Math.clamp(c.getInt("death-penalty.level", 1), -1, 4);
        this.reliefEnabled = deathPenaltyLevel == -1;
        this.respawnPenalty = deathPenaltyLevel >= 1;

        boolean rawGraveEnabled = c.getBoolean("grave.enabled", true);
        this.graveEnabled = rawGraveEnabled && deathPenaltyLevel <= 3; // 4 = 墓機能 OFF
        this.graveDisabledWorlds = Set.copyOf(c.getStringList("grave.disabled-worlds"));
        this.graveRange = c.getDouble("grave.range", 32.0);
        this.graveSearchRadius = c.getInt("grave.search-radius", 196);
        this.graveCommandEnabled = c.getBoolean("grave.command-enabled", true);
        // 損失系はデスペナルティ値が固定上書き（ナーフ軸は失効時間のみ）。
        this.graveRecoveryRate = 1.0;
        this.graveDurabilityLossMax = 0.0;
        this.graveXpLoss = 0.0;
        // 失効: -1/0/1 = 永続, 2 = 1時間, 3 = 10分（いずれも現実時間）。
        switch (deathPenaltyLevel) {
            case 2 -> {
                this.graveExpires = true;
                this.graveExpiryMillis = 60L * 60L * 1000L;
            }
            case 3 -> {
                this.graveExpires = true;
                this.graveExpiryMillis = 10L * 60L * 1000L;
            }
            default -> {
                this.graveExpires = false;
                this.graveExpiryMillis = 0L;
            }
        }
        this.disabledSkills = loadDisabledSkills(c);
    }

    /**
     * skills.&lt;id&gt; を読み、無効化されたスキル id の集合を作る。
     * 既定は全て有効。範囲破壊(area_break)のみ既定で無効。
     */
    private static Set<String> loadDisabledSkills(FileConfiguration c) {
        Set<String> disabled = new HashSet<>();
        for (String id : ItemSkills.SKILL_IDS) {
            boolean defaultEnabled = !id.equals(ItemSkills.SKILL_AREA_BREAK);
            if (!c.getBoolean("skills." + id, defaultEnabled)) {
                disabled.add(id);
            }
        }
        return Set.copyOf(disabled);
    }

    /** レベリングスキルが config で有効か（抽選・発動の可否）。 */
    public boolean skillEnabled(String id) {
        return !disabledSkills.contains(id);
    }
}
