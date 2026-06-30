package DIV.enhancedMobs.threat;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;

/**
 * MOB 種別ごとの「脅威化」挙動の基底（クリーパー再生爆破・エンダーマンのコーラス投擲など）。
 * 個性/特性と違い、種別に固定で結び付く常時挙動。{@link ThreatService} が種別で振り分ける。
 * 全フックは no-op 既定で、必要なものだけ override する。
 */
public abstract class ThreatBehavior {

    /** スポーン直後（レベル確定後）に 1 度。チャージ初期化・常時敵対化など。 */
    public void onSpawn(LivingEntity mob, int level) {
    }

    /** 周期処理（{@code traits.tick-interval} 間隔）。投擲・索敵など。 */
    public void tick(LivingEntity mob) {
    }

    /** このモブが対象にダメージを与えた（スライムの接触鈍足など）。 */
    public void onHurtTarget(LivingEntity mob, LivingEntity target, EntityDamageByEntityEvent event) {
    }

    /** このモブが死亡した（スライムの分裂爆発など）。 */
    public void onDeath(LivingEntity mob, EntityDeathEvent event) {
    }

    /** このモブの爆発が起爆しようとしている（クリーパー再生爆破）。 */
    public void onExplosionPrime(LivingEntity mob, ExplosionPrimeEvent event) {
    }
}
