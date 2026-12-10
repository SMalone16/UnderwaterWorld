package org.underwaterworld;

import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

public class JellyfishRulesTest {
    @Test public void distanceAddsOnlySmallBonus(){
        for(int seed=0;seed<1000;seed++){
            double near=JellyfishRules.weight(new Random(seed),0,false);
            double far=JellyfishRules.weight(new Random(seed),150,false);
            assertEquals(1.5,far-near,0.00001);
            assertEquals(far,JellyfishRules.weight(new Random(seed),1000,false),0.00001);
        }
    }
    @Test public void giantsAreTrueOutliers(){
        Random random=new Random(42);
        for(int i=0;i<10000;i++){
            double normal=JellyfishRules.weight(random,150,false);
            double giant=JellyfishRules.weight(random,0,true);
            assertTrue(normal>=.5&&normal<=14);
            assertTrue(giant>=18&&giant<=42);
            assertTrue(JellyfishRules.catchChance(giant)<JellyfishRules.catchChance(normal));
        }
    }
    @Test public void heavierCatchesAreHarderAndNeverGuaranteed(){
        double previous=1;
        for(int i=1;i<=440;i++){
            double chance=JellyfishRules.catchChance(i/10.0);
            assertTrue(chance<=previous&&chance>=.08&&chance<=.75);
            previous=chance;
        }
    }
    @Test public void economyProgressionIsMonotonic(){
        assertEquals(3,JellyfishRules.salePrice(.5));
        assertEquals(50,JellyfishRules.salePrice(10));
        assertEquals(218,JellyfishRules.salePrice(43.5));
        for(int level=1;level<=3;level++){
            assertTrue(JellyfishRules.range(level)>JellyfishRules.range(level-1));
            assertTrue(JellyfishRules.castCooldown(level)<JellyfishRules.castCooldown(level-1));
            assertTrue(JellyfishRules.catchChance(30,level)>JellyfishRules.catchChance(30,level-1));
            assertTrue(JellyfishRules.catchChance(43.5,level)<JellyfishRules.catchChance(2,level));
            assertTrue(JellyfishRules.catchChance(.5,level)<=.85);
        }
    }
}
