package dev.yucktheslime.tensurahearthwright.client.shadow;
final class ShadowChargePose { static final int LENGTH = 20; static double arc(double t) { return Math.min(1, Math.max(0, t / LENGTH)); } }
