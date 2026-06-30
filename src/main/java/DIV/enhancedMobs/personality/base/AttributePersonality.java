package DIV.enhancedMobs.personality.base;

import DIV.enhancedMobs.EnhancedMobs;
import DIV.enhancedMobs.personality.Personality;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;

import java.util.List;

/**
 * 1 つ以上の属性モディファイアを付与する個性（筋骨隆々=攻撃+20% など）。
 * 特性側の {@link DIV.enhancedMobs.trait.base.AttributeTrait} のランクなし版。
 */
public class AttributePersonality extends Personality {

    public record Entry(Attribute attribute, double amount, AttributeModifier.Operation operation) {
    }

    private final List<Entry> entries;
    private final NamespacedKey[] keys;

    public AttributePersonality(String id, String jpName, List<Entry> entries) {
        super(id, jpName);
        this.entries = entries;
        this.keys = new NamespacedKey[entries.size()];
        for (int i = 0; i < entries.size(); i++) {
            this.keys[i] = new NamespacedKey(EnhancedMobs.get(), "personality_" + id + "_" + i);
        }
    }

    @Override
    public void initialize(LivingEntity mob) {
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            AttributeInstance inst = mob.getAttribute(entry.attribute());
            if (inst == null) {
                continue; // クリーパーや遠距離専用モブは ATTACK_DAMAGE を持たない
            }
            NamespacedKey key = keys[i];
            inst.getModifiers().stream()
                    .filter(m -> key.equals(m.getKey()))
                    .toList()
                    .forEach(inst::removeModifier);
            inst.addModifier(new AttributeModifier(key, entry.amount(), entry.operation()));
        }
    }
}
