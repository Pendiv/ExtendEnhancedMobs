package DIV.enhancedMobs.listener;

import DIV.enhancedMobs.siege.SiegeManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.world.ChunkUnloadEvent;

/** 攻城AIの設置ブロック管理に関わるイベント（破壊での追跡解除・アンロード復元）。 */
public final class SiegeListener implements Listener {

    private final SiegeManager manager;

    public SiegeListener(SiegeManager manager) {
        this.manager = manager;
    }

    /** プレイヤー等が設置ブロックを壊したら追跡から外す（復元対象から除く）。 */
    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (manager.isPlacedMaterial(event.getBlock().getType())) {
            manager.forget(event.getBlock());
        }
    }

    /** チャンクアンロード時に、そのチャンクの設置ブロックを元へ復元する（永続グリーフ防止）。 */
    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent event) {
        manager.onChunkUnload(event.getChunk().getX(), event.getChunk().getZ(),
                event.getWorld().getName());
    }
}
