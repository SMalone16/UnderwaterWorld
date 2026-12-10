package org.underwaterworld;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.event.*;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.*;
import static org.underwaterworld.CityGenerator.*;

/** Sparse permanent, legacy-compatible lamps, installed in loaded chunks only.
 * Never excavates buildings, replaces chests or modifies a different world. */
final class SeabedLighting implements Listener {
    private final World world;
    private final boolean enabled;
    private final Set<Long> finished=new HashSet<>();
    private final Set<Long> queued=new LinkedHashSet<>();
    SeabedLighting(JavaPlugin plugin,World world){
        this.world=world;enabled=plugin.getConfig().getBoolean("seabed-lanterns",true);
        if(enabled)for(Chunk chunk:world.getLoadedChunks())enqueue(chunk);
    }
    private long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    private void enqueue(Chunk chunk){
        if(chunk.getWorld()!=world)return;
        int x=chunk.getX(),z=chunk.getZ();
        if(x<-7||x>6||z<-7||z>6)return;
        long id=key(x,z);if(!finished.contains(id))queued.add(id);
    }
    @EventHandler public void loaded(ChunkLoadEvent e){if(enabled)enqueue(e.getChunk());}
    void tick(){
        if(!enabled)return;
        // At most two chunks per five-tick city pass; no synchronous chunk loads.
        for(int n=0;n<2&&!queued.isEmpty();n++){
            long id=queued.iterator().next();queued.remove(id);
            int cx=(int)(id>>32),cz=(int)id;
            if(!world.isChunkLoaded(cx,cz))continue;
            for(int x=cx*16;x<cx*16+16;x++)for(int z=cz*16;z<cz*16+16;z++){
                if(Math.abs(x)>109||Math.abs(z)>109||Math.floorMod(x,6)!=0||Math.floorMod(z,6)!=0)continue;
                Block floor=world.getBlockAt(x,FLOOR,z);
                Material material=floor.getType();
                if((material==Material.SAND||material==Material.GRAY_CONCRETE)
                        &&floor.getRelative(0,1,0).getType()==Material.WATER
                        &&floor.getRelative(0,2,0).getType()==Material.WATER)
                    floor.setType(Material.SEA_LANTERN,false);
            }
            finished.add(id);
        }
    }
    void close(){queued.clear();finished.clear();}
}
