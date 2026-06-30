package DIV.enhancedMobs.core;

import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;

import java.util.Set;

/** モブの既定装備（ゾンビ系・スケルトン系へ青染めの革帽子を被せる）。 */
public final class MobGear {

    private MobGear() {
    }

    /** 革帽子を必ず被せる対象（ゾンビ系・スケルトン系）。 */
    private static final Set<EntityType> CAP_WEARERS = Set.of(
            EntityType.ZOMBIE, EntityType.ZOMBIE_VILLAGER, EntityType.HUSK, EntityType.DROWNED,
            EntityType.ZOMBIFIED_PIGLIN, EntityType.SKELETON, EntityType.STRAY,
            EntityType.WITHER_SKELETON, EntityType.BOGGED);

    /** 青染め革帽子の色。 */
    private static final Color CAP_COLOR = Color.fromRGB(45, 90, 200);

    /**
     * 対象モブに青染め革帽子を被せる。既にヘルメットを装備していれば何もしない
     * （自然湧きの防具持ちや他プラグイン付与を尊重）。スポーン直後ではなく
     * 1tick 遅延後に呼ぶこと（湧き直後に付く自然装備を取りこぼさないため）。
     */
    public static void applyDefaultHelmet(LivingEntity mob) {
        if (!CAP_WEARERS.contains(mob.getType())) {
            return;
        }
        EntityEquipment equipment = mob.getEquipment();
        if (equipment == null) {
            return;
        }
        ItemStack existing = equipment.getHelmet();
        if (existing != null && !existing.getType().isAir()) {
            return; // 既に装備あり → 上書きしない
        }
        ItemStack cap = new ItemStack(Material.LEATHER_HELMET);
        if (cap.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(CAP_COLOR);
            cap.setItemMeta(meta);
        }
        equipment.setHelmet(cap);
        equipment.setHelmetDropChance(0f); // ドロップ防止（湧き潰し帽子が散らばらない）
    }
}
