package DIV.enhancedMobs.personality.base;

import DIV.enhancedMobs.personality.Personality;
import org.bukkit.entity.LivingEntity;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * モブに永続ポーションエフェクトを自己付与する個性（薄い存在感=常時透明 など）。
 * 特性側の {@link DIV.enhancedMobs.trait.base.SelfEffectTrait} の個性版（ランクなし・常に増幅0）。
 */
public class SelfEffectPersonality extends Personality {

    // 有限だが十分に長い値。Paper の "infinite duration" 定数に依存しないための措置。
    private static final int LONG_DURATION = 1_000_000;

    private final PotionEffectType type;

    public SelfEffectPersonality(String id, String jpName, PotionEffectType type) {
        super(id, jpName);
        this.type = type;
    }

    @Override
    public void initialize(LivingEntity mob) {
        // ambient=true, particles=false, icon=false: 隠匿のためパーティクル・アイコンを出さない。
        mob.addPotionEffect(new PotionEffect(type, LONG_DURATION, 0, true, false, false));
    }
}
