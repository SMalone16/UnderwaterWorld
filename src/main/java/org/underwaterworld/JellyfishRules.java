package org.underwaterworld;

import java.util.random.RandomGenerator;

/** Pure rules: testable without a Minecraft server. All weights are in pounds. */
final class JellyfishRules {
    private JellyfishRules() {}
    static double weight(RandomGenerator random, double distance, boolean giant) {
        double bonus = 1.5 * Math.min(1, Math.max(0, distance) / 150);
        double u = random.nextDouble();
        double pounds = giant ? 18 + 24 * u * u + bonus
                              : 0.5 + 12 * u * u * u + bonus;
        return Math.round(pounds * 10) / 10.0;
    }
    static double catchChance(double pounds) {
        return Math.max(0.08, Math.min(0.75, 0.78 / (1 + pounds / 8)));
    }
}
