package DIV.enhancedMobs.personality;

import DIV.enhancedMobs.EnhancedMobs;
import DIV.enhancedMobs.core.MobData;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** 個性の生成・適用・参照の窓口。特性の {@link DIV.enhancedMobs.trait.TraitService} に対応する個性版。 */
public final class PersonalityService {

    private final PersonalityRegistry registry = new PersonalityRegistry();

    public PersonalityService() {
        registry.registerDefaults();
    }

    public PersonalityRegistry registry() {
        return registry;
    }

    /**
     * 適用可能な個性から一様ランダムに 1 つ選び、PDC に保存して {@code initialize} を呼ぶ。
     * 配布できる個性が無ければ何もせず null を返す。
     */
    @Nullable
    public Personality assignAndApply(LivingEntity mob) {
        List<Personality> pool = new ArrayList<>();
        for (Personality p : registry.all()) {
            if (p.appliesTo(mob)) {
                pool.add(p);
            }
        }
        if (pool.isEmpty()) {
            return null;
        }
        Personality chosen = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        MobData.of(mob).setPersonalityRaw(chosen.id());
        chosen.initialize(mob);

        // 夢の思慮・頑強など最大HPを上げる個性のため、付与後に全回復させる（特性側と同様）。
        AttributeInstance maxHealth = mob.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealth != null) {
            mob.setHealth(maxHealth.getValue());
        }
        return chosen;
    }

    /** モブに保存された個性を返す（未設定・未知 id なら null）。 */
    @Nullable
    public Personality read(LivingEntity mob) {
        return registry.byId(MobData.of(mob).getPersonalityRaw());
    }

    /** このモブが対象にダメージを与えた際のディスパッチ（個性の能動効果）。 */
    public void onHurtTarget(LivingEntity mob, LivingEntity target, EntityDamageByEntityEvent event) {
        Personality p = read(mob);
        if (p == null || event.isCancelled()) {
            return;
        }
        try {
            p.onHurtTarget(mob, target, event);
        } catch (Exception e) {
            // 1 個性の例外で同イベントの他処理・他モブを巻き添えにしない（特性側 safe() と同方針）。
            EnhancedMobs.get().getLogger().warning("Personality '" + p.id() + "' threw on "
                    + mob.getType() + " (" + mob.getUniqueId() + "): " + e);
        }
    }
}
