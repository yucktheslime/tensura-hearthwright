package dev.yucktheslime.tensurahearthwright.client.dragon;

/** Pure client visual clock. Existing 2.4 s VFX clip samples, retimed to Claude's actual renderer switch. */
final class DragonTransformVfxTiming {
    static final float TOTAL_TICKS = 48f;
    static final float TO_HUMAN_SWAP = 32f, TO_DRAGON_SWAP = 8f;
    private static final float[] SCALE = {0.0050f, 0.0669f, 0.1458f, 0.2348f, 0.3334f, 0.4505f, 0.5703f, 0.6595f, 0.7139f, 0.7570f, 0.8072f, 0.8670f, 0.9305f, 0.9905f, 1.0403f, 1.0769f, 1.1054f, 1.1372f, 1.1816f, 1.2396f, 1.3054f, 1.3704f, 1.4257f, 1.4616f, 1.4678f, 1.4374f, 1.3726f, 1.2860f, 1.1966f, 1.1224f, 1.0716f, 1.0375f, 1.0056f, 0.9658f, 0.9174f, 0.8653f, 0.8162f, 0.7774f, 0.7533f, 0.7371f, 0.7093f, 0.6501f, 0.5562f, 0.4407f, 0.3208f, 0.2099f, 0.1181f, 0.0506f, 0.0050f};
    private static final float[] OUTER = {0.0000f, 0.9567f, 1.2031f, 0.1452f, -0.9359f, 0.7592f, 5.3995f, 10.3099f, 14.0209f, 16.9888f, 19.8459f, 22.8097f, 25.9082f, 29.1341f, 32.4770f, 35.9263f, 39.4712f, 43.1012f, 46.8057f, 50.5739f, 54.3953f, 58.2593f, 62.1551f, 66.0723f, 70.0000f, 73.9277f, 77.8448f, 81.7407f, 85.6047f, 89.4261f, 93.1943f, 96.8988f, 100.5289f, 104.0759f, 107.5401f, 110.9569f, 114.4408f, 118.1815f, 122.2652f, 126.3724f, 129.7845f, 131.9636f, 133.1106f, 133.9383f, 134.9751f, 136.2676f, 137.6140f, 138.8593f, 140.0000f};
    private static final float[] MID = {-0.0000f, -1.9134f, -2.4062f, -0.2904f, 1.8718f, -1.5185f, -10.7989f, -20.6198f, -28.0418f, -33.9776f, -39.6919f, -45.6195f, -51.8164f, -58.2683f, -64.9541f, -71.8525f, -78.9424f, -86.2024f, -93.6113f, -101.1478f, -108.7907f, -116.5186f, -124.3103f, -132.1445f, -140.0000f, -147.8555f, -155.6897f, -163.4814f, -171.2093f, -178.8522f, -186.3887f, -193.7976f, -201.0579f, -208.1518f, -215.0802f, -221.9139f, -228.8816f, -236.3630f, -244.5303f, -252.7449f, -259.5690f, -263.9272f, -266.2212f, -267.8766f, -269.9502f, -272.5352f, -275.2279f, -277.7185f, -280.0000f};
    private static final float[] CORE = {0.0000f, 0.9567f, 1.2031f, 0.1452f, -0.9359f, 0.7592f, 5.3995f, 10.3099f, 14.0209f, 16.9888f, 19.8459f, 22.8097f, 25.9082f, 29.1341f, 32.4770f, 35.9263f, 39.4712f, 43.1012f, 46.8057f, 50.5739f, 54.3953f, 58.2593f, 62.1551f, 66.0723f, 70.0000f, 73.9277f, 77.8448f, 81.7407f, 85.6047f, 89.4261f, 93.1943f, 96.8988f, 100.5289f, 104.0759f, 107.5401f, 110.9569f, 114.4408f, 118.1815f, 122.2652f, 126.3724f, 129.7845f, 131.9636f, 133.1106f, 133.9383f, 134.9751f, 136.2676f, 137.6140f, 138.8593f, 140.0000f};
    private static final float[] ARCS = {0.0000f, 1.9134f, 2.4062f, 0.2904f, -1.8718f, 1.5185f, 10.7989f, 20.6198f, 28.0418f, 33.9776f, 39.6919f, 45.6195f, 51.8164f, 58.2683f, 64.9541f, 71.8525f, 78.9424f, 86.2024f, 93.6113f, 101.1478f, 108.7907f, 116.5186f, 124.3103f, 132.1445f, 140.0000f, 147.8555f, 155.6897f, 163.4814f, 171.2093f, 178.8522f, 186.3887f, 193.7976f, 201.0579f, 208.1518f, 215.0802f, 221.9139f, 228.8816f, 236.3630f, 244.5303f, 252.7449f, 259.5690f, 263.9272f, 266.2212f, 267.8766f, 269.9502f, 272.5352f, 275.2279f, 277.7185f, 280.0000f};
    record Frame(float elapsed, float authoredTick, float scale, float outer, float mid, float core, float arcs,
                 float alpha, float pulse, float humanProgress) {}

    static Frame sample(float ticks, boolean toHuman) {
        float t = Float.isFinite(ticks) ? Math.max(0, Math.min(TOTAL_TICKS, ticks)) : 0;
        float swap = toHuman ? TO_HUMAN_SWAP : TO_DRAGON_SWAP;
        float clock = t <= swap ? 24f * t / swap : 24f + 24f * (t - swap) / (TOTAL_TICKS - swap);
        float opacity = Math.min(1f, Math.min(t / 4f, (TOTAL_TICKS - t) / 6f));
        float pulse = Math.max(0f, 1f - Math.abs(t - swap) / 3.6f);
        float human = toHuman ? Math.min(1f,t/40f) : Math.max(0f,1f-t/40f);
        return new Frame(t,clock,value(SCALE,clock),value(OUTER,clock),value(MID,clock),value(CORE,clock),value(ARCS,clock),opacity,pulse,human);
    }
    private static float value(float[] keys, float t) {
        int i = Math.max(0, Math.min(keys.length - 1, (int)t));
        int j = Math.min(i+1,keys.length-1);
        return keys[i]+(keys[j]-keys[i])*(t-i);
    }
}
