package DIV.enhancedMobs.threat;

import DIV.enhancedMobs.EnhancedMobs;
import DIV.enhancedMobs.config.MainConfig;
import DIV.enhancedMobs.threat.impl.CreeperThreat;
import DIV.enhancedMobs.threat.impl.EndermanThreat;
import DIV.enhancedMobs.threat.impl.PiglinThreat;
import DIV.enhancedMobs.threat.impl.SlimeThreat;
import DIV.enhancedMobs.threat.impl.SpiderThreat;
import DIV.enhancedMobs.threat.impl.WitchThreat;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;

import java.util.EnumMap;
import java.util.Map;

/**
 * 脅威化挙動を MOB 種別で振り分けるディスパッチャ。ガストの誘導弾だけは飛翔体側の処理が要るため
 * {@link DIV.enhancedMobs.listener.ThreatListener} が担い、ここには登録しない。
 */
public final class ThreatService {

    private final MainConfig config;
    private final Map<EntityType, ThreatBehavior> byType = new EnumMap<>(EntityType.class);

    public ThreatService(MainConfig config) {
        this.config = config;
        if (config.threatCreeper) {
            byType.put(EntityType.CREEPER, new CreeperThreat());
        }
        if (config.threatEnderman) {
            byType.put(EntityType.ENDERMAN, new EndermanThreat());
        }
        if (config.threatPiglin) {
            byType.put(EntityType.ZOMBIFIED_PIGLIN, new PiglinThreat());
        }
        if (config.threatSpider) {
            byType.put(EntityType.SPIDER, new SpiderThreat(false));
            byType.put(EntityType.CAVE_SPIDER, new SpiderThreat(true));
        }
        if (config.threatSlime) {
            SlimeThreat slime = new SlimeThreat();
            byType.put(EntityType.SLIME, slime);
            byType.put(EntityType.MAGMA_CUBE, slime);
        }
        if (config.threatWitch) {
            byType.put(EntityType.WITCH, new WitchThreat());
        }
    }

    private ThreatBehavior of(LivingEntity mob) {
        return config.threatEnabled ? byType.get(mob.getType()) : null;
    }

    public void onSpawn(LivingEntity mob, int level) {
        ThreatBehavior b = of(mob);
        if (b != null) {
            run(b, mob, () -> b.onSpawn(mob, level));
        }
    }

    public void tick(LivingEntity mob) {
        ThreatBehavior b = of(mob);
        if (b != null) {
            run(b, mob, () -> b.tick(mob));
        }
    }

    public void onHurtTarget(LivingEntity mob, LivingEntity target, EntityDamageByEntityEvent event) {
        ThreatBehavior b = of(mob);
        if (b != null) {
            run(b, mob, () -> b.onHurtTarget(mob, target, event));
        }
    }

    public void onDeath(LivingEntity mob, EntityDeathEvent event) {
        ThreatBehavior b = of(mob);
        if (b != null) {
            run(b, mob, () -> b.onDeath(mob, event));
        }
    }

    public void onExplosionPrime(LivingEntity mob, ExplosionPrimeEvent event) {
        ThreatBehavior b = of(mob);
        if (b != null) {
            run(b, mob, () -> b.onExplosionPrime(mob, event));
        }
    }

    /** 1 種の脅威化挙動の例外を隔離する（特性/個性の safe と同方針）。 */
    private void run(ThreatBehavior b, LivingEntity mob, Runnable action) {
        try {
            action.run();
        } catch (Exception e) {
            EnhancedMobs.get().getLogger().warning("Threat '" + b.getClass().getSimpleName()
                    + "' threw on " + mob.getType() + " (" + mob.getUniqueId() + "): " + e);
        }
    }
}
