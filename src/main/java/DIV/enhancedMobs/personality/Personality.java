package DIV.enhancedMobs.personality;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/**
 * モブの「個性」基底クラス。特性（{@link DIV.enhancedMobs.trait.Trait}）とは別系統。
 *
 * <p>特性との違い:
 * <ul>
 *   <li>レベルに依らず、全てのレベル付きモブが必ず 1 つ持つ。</li>
 *   <li>一様ランダムに配布される（重み・コスト・最低レベルの概念を持たない）。</li>
 *   <li>プレイヤーには隠匿される（頭上表示・ログに出さない）。管理者のデバッグ表示にのみ出る。</li>
 * </ul>
 *
 * <p>効果は {@link #initialize} で属性モディファイアや永続ポーションとして適用され、
 * エンティティ NBT に焼かれるため、再起動・チャンクアンロードを跨いでも再適用は不要。
 * シングルトン（1 インスタンスを多数のモブに適用）。
 */
public abstract class Personality {

    private final String id;
    private final String jpName;

    protected Personality(String id, String jpName) {
        this.id = id;
        this.jpName = jpName;
    }

    public final String id() {
        return id;
    }

    /** 管理者向けの日本語名（デバッグ表示用。プレイヤーには出さない）。 */
    public final String jpName() {
        return jpName;
    }

    /** 付与時に 1 度だけ呼ばれる（属性値追加・永続エフェクト適用など）。 */
    public void initialize(LivingEntity mob) {
    }

    /** このモブが {@code target} にダメージを与えた（健忘症・残響などの能動個性用）。 */
    public void onHurtTarget(LivingEntity mob, LivingEntity target, EntityDamageByEntityEvent event) {
    }

    /** この個性を指定モブに配布できるか（種別制限など）。既定は全モブ可。 */
    public boolean appliesTo(LivingEntity mob) {
        return true;
    }

    /**
     * レベル由来の発光（危険度の視覚キュー）を抑止するか。
     * 五等星のように「強さを悟らせない」個性が true を返す。
     */
    public boolean suppressesLevelGlow() {
        return false;
    }
}
