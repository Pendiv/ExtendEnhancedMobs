package DIV.enhancedMobs.threat.impl;

import DIV.enhancedMobs.EnhancedMobs;
import DIV.enhancedMobs.threat.ThreatBehavior;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.persistence.PersistentDataType;

/**
 * クリーパー再生爆破: 爆発しても死なず、状態をリセットして再点火・再爆発を繰り返す。
 * 残チャージ = {@code 1 + level/100}（Lv500 で 6 回）。最後の 1 回は通常爆発で死亡する。
 *
 * <p>地形破壊はバニラ準拠（{@code createExplosion(..., breakBlocks=true)}）。手動爆発も
 * {@code EntityExplodeEvent} を発火するため、既存の爆発系特性（爆弾魔派遣業の blockList 操作等）と共存する。
 * 既に他特性がこの起爆をキャンセル済みなら干渉しない。
 */
public final class CreeperThreat extends ThreatBehavior {

    private static final NamespacedKey CHARGES = new NamespacedKey(EnhancedMobs.get(), "threat_creeper_charges");

    @Override
    public void onSpawn(LivingEntity mob, int level) {
        if (!(mob instanceof Creeper)) {
            return;
        }
        int charges = 1 + level / 100;
        mob.getPersistentDataContainer().set(CHARGES, PersistentDataType.INTEGER, charges);
    }

    @Override
    public void onExplosionPrime(LivingEntity mob, ExplosionPrimeEvent event) {
        if (event.isCancelled() || !(mob instanceof Creeper creeper)) {
            return; // 別特性が既に起爆を処理した場合は干渉しない
        }
        Integer stored = creeper.getPersistentDataContainer().get(CHARGES, PersistentDataType.INTEGER);
        int charges = stored == null ? 1 : stored;
        if (charges <= 1) {
            return; // 最後の 1 回 → バニラどおり爆発して死亡
        }
        // 生存させる: バニラ爆発をキャンセルし、同威力の爆発を手動生成してから状態をリセット。
        event.setCancelled(true);
        creeper.getWorld().createExplosion(creeper.getLocation(), event.getRadius(), event.getFire(), true, creeper);
        creeper.setIgnited(false);
        creeper.setFuseTicks(creeper.getMaxFuseTicks());
        creeper.getPersistentDataContainer().set(CHARGES, PersistentDataType.INTEGER, charges - 1);
    }
}
