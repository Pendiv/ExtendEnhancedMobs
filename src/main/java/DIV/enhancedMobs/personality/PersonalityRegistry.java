package DIV.enhancedMobs.personality;

import DIV.enhancedMobs.personality.base.AttributePersonality;
import DIV.enhancedMobs.personality.base.SelfEffectPersonality;
import DIV.enhancedMobs.personality.impl.AmnesiaPersonality;
import DIV.enhancedMobs.personality.impl.ConditioningPersonality;
import DIV.enhancedMobs.personality.impl.FifthMagnitudePersonality;
import DIV.enhancedMobs.personality.impl.ReverberationPersonality;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 全登録個性を保持する。一様抽選のため挿入順のリストも併せて持つ。ハードコード。 */
public final class PersonalityRegistry {

    private final Map<String, Personality> byId = new LinkedHashMap<>();
    private final List<Personality> list = new ArrayList<>();

    public void registerDefaults() {
        // 薄い存在感: 常時透明。
        register(new SelfEffectPersonality("faint_presence", "薄い存在感", PotionEffectType.INVISIBILITY));
        // 五等星: レベル由来の発光を無効化（強さを悟らせない）。
        register(new FifthMagnitudePersonality());
        // 筋骨隆々: 近接攻撃力 +20%。
        register(new AttributePersonality("muscular", "筋骨隆々", List.of(
                new AttributePersonality.Entry(Attribute.ATTACK_DAMAGE, 0.2,
                        AttributeModifier.Operation.MULTIPLY_SCALAR_1))));
        // 夢の思慮: 攻撃力 -30% / 最大HP +30%。
        register(new AttributePersonality("dream_prudence", "夢の思慮", List.of(
                new AttributePersonality.Entry(Attribute.ATTACK_DAMAGE, -0.3,
                        AttributeModifier.Operation.MULTIPLY_SCALAR_1),
                new AttributePersonality.Entry(Attribute.MAX_HEALTH, 0.3,
                        AttributeModifier.Operation.MULTIPLY_SCALAR_1))));
        // 頑強: 最大HP +15%。
        register(new AttributePersonality("sturdy", "頑強", List.of(
                new AttributePersonality.Entry(Attribute.MAX_HEALTH, 0.15,
                        AttributeModifier.Operation.MULTIPLY_SCALAR_1))));
        // 鋭利: 攻撃力 +15%。
        register(new AttributePersonality("sharp", "鋭利", List.of(
                new AttributePersonality.Entry(Attribute.ATTACK_DAMAGE, 0.15,
                        AttributeModifier.Operation.MULTIPLY_SCALAR_1))));
        // 健忘症: プレイヤーを攻撃すると衰弱Lv2を付与。
        register(new AmnesiaPersonality());
        // 足腰を鍛える: 環境ダメージ無効（attributelib 環境耐性）。
        register(new ConditioningPersonality());
        // 残響: 攻撃ごとに攻撃力 +1.5%（防がれたら +4.5%）累積。
        register(new ReverberationPersonality());
    }

    public void register(Personality personality) {
        byId.put(personality.id(), personality);
        list.add(personality);
    }

    public Personality byId(String id) {
        return id == null ? null : byId.get(id);
    }

    /** 一様抽選用の登録順リスト。 */
    public List<Personality> all() {
        return list;
    }
}
