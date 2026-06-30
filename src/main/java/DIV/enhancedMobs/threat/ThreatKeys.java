package DIV.enhancedMobs.threat;

import DIV.enhancedMobs.EnhancedMobs;
import org.bukkit.NamespacedKey;

/** 脅威化が飛翔体に付ける PDC タグ。投擲側（impl）と着弾処理側（ThreatListener）で共有する。 */
public final class ThreatKeys {

    private ThreatKeys() {
    }

    /** エンダーマンのコーラス投擲（命中で強制ランダムTP）。 */
    public static final NamespacedKey CHORUS = key("threat_chorus");
    /** クモの粘糸（命中地点にクモの巣を生成）。 */
    public static final NamespacedKey WEB = key("threat_web");
    /** 粘糸が洞窟グモ由来（命中したプレイヤーに追加で毒）。 */
    public static final NamespacedKey WEB_CAVE = key("threat_web_cave");

    private static NamespacedKey key(String name) {
        return new NamespacedKey(EnhancedMobs.get(), name);
    }
}
