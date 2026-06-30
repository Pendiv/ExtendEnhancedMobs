package DIV.enhancedMobs.personality.impl;

import DIV.enhancedMobs.personality.Personality;

/**
 * 五等星: レベル由来の発光（危険度キュー）を無効化する個性。
 * 強さを視覚的に悟らせない。それ以外のステータス効果は持たない。
 */
public final class FifthMagnitudePersonality extends Personality {

    public FifthMagnitudePersonality() {
        super("fifth_star", "五等星");
    }

    @Override
    public boolean suppressesLevelGlow() {
        return true;
    }
}
