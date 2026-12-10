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
    static int salePrice(double pounds){return Math.max(3,(int)Math.round(pounds*5));}
    static int upgradeCost(int level){return new int[]{75,200,450}[level];}
    static String netName(int level){return new String[]{"Basic","Reinforced","Pro","Golden"}[level];}
    static int range(int level){return 14+2*level;}
    static long castCooldown(int level){return 2_000_000_000L-200_000_000L*level;}
    static double catchChance(double pounds,int level){
        double multiplier=new double[]{1,1.15,1.35,1.6}[level];
        return Math.min(.85,catchChance(pounds)*multiplier);
    }
}
