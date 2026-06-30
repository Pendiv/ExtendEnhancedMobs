package DIV.enhancedMobs.personality.impl;

import DIV.attributelib.api.Attributes;
import DIV.attributelib.api.Operation;
import DIV.attributelib.api.StandardAttributes;
import DIV.enhancedMobs.personality.Personality;
import org.bukkit.entity.LivingEntity;

/**
 * 足腰を鍛える: 環境ダメージ（落下・激突・溺水・窒息・溶岩・凍結など世界由来のハザード）を無効化する。
 *
 * <p>自前で {@code DamageCause} を列挙せず、attributelib の環境耐性
 * （{@link StandardAttributes#ENVIRONMENTAL_RESIST}、1.0 = 完全無効）に委ねる。
 * 対象判定は attributelib の {@code DamageTypes.isEnvironmental} が一括で受け持つため、
 * 燃焼スリップ（on_fire）など別チャンネルの扱いも原典仕様に従う。
 */
public final class ConditioningPersonality extends Personality {

    private static final String SOURCE = "enhancedmobs:personality/conditioning";

    public ConditioningPersonality() {
        super("conditioning", "足腰を鍛える");
    }

    @Override
    public void initialize(LivingEntity mob) {
        // ADD 1.0 → 環境耐性 100%（上限 1.0 にクランプ）＝環境ダメージ完全無効。永続モディファイア。
        Attributes.removeAll(mob, SOURCE);
        Attributes.add(mob, StandardAttributes.ENVIRONMENTAL_RESIST, SOURCE, Operation.ADD, 1.0);
    }
}
