package org.underwaterworld;

import org.bukkit.*;
import org.bukkit.block.Biome;
import org.bukkit.generator.*;
import java.util.*;
import static org.bukkit.Material.*;

/** Pure, deterministic block plan, compiled once and indexed by chunk.
 * No synchronous world edits, schematics, NMS, client assets or mutable generation state. */
public final class CityGenerator extends ChunkGenerator {
    public static final int FLOOR=40, SEA=100, SX=0,SZ=-35, DX=66,DZ=36;
    public static final int OUT_Z=DZ+22, IN_Z=DZ+12;
    public record Pos(int x,int y,int z) {}
    public record Loot(Pos pos,String name, Material weapon, int food) {}
    private final Map<Long,Map<Pos,Material>> chunks=new HashMap<>();
    private final List<Loot> loot=new ArrayList<>();
    public CityGenerator(){ landscape(); patrick(-40,-35); squid(SX,SZ); pineapple(40,-35); krusty(-44,36); chum(0,36); dome(DX,DZ); }
    public List<Loot> loot(){return List.copyOf(loot);}
    private long key(int x,int z){return ((long)x<<32) ^ (z&0xffffffffL);}
    private void put(int x,int y,int z,Material m){chunks.computeIfAbsent(key(x>>4,z>>4),k->new HashMap<>()).put(new Pos(x,y,z),m);}
    private void b(int x,int y,int z,Material m){put(x,FLOOR+y,z,m);}
    private void box(int x1,int y1,int z1,int x2,int y2,int z2,Material m){
        for(int x=x1;x<=x2;x++)for(int y=y1;y<=y2;y++)for(int z=z1;z<=z2;z++)b(x,y,z,m);
    }
    private void chest(int x,int y,int z,String name,Material w,int food){b(x,y,z,CHEST);loot.add(new Loot(new Pos(x,FLOOR+y,z),name,w,food));}
    @Override public void generateNoise(WorldInfo world,Random random,int cx,int cz,ChunkData d){
        int min=d.getMinHeight();
        d.setRegion(0,min,0,16,min+1,16,BEDROCK);
        d.setRegion(0,min+1,0,16,FLOOR-4,16,STONE);
        d.setRegion(0,FLOOR-4,0,16,FLOOR,16,SANDSTONE);
        d.setRegion(0,FLOOR,0,16,FLOOR+1,16,SAND);
        d.setRegion(0,FLOOR+1,0,16,SEA+1,16,WATER);
        Map<Pos,Material> plan=chunks.get(key(cx,cz));
        if(plan!=null)for(var e:plan.entrySet()){Pos p=e.getKey();d.setBlock(p.x&15,p.y,p.z&15,e.getValue());}
    }
    @Override public boolean shouldGenerateNoise(){return false;}
    @Override public boolean shouldGenerateSurface(){return false;}
    @Override public boolean shouldGenerateCaves(){return false;}
    @Override public boolean shouldGenerateDecorations(){return false;}
    @Override public boolean shouldGenerateMobs(){return false;}
    @Override public boolean shouldGenerateStructures(){return false;}
    @Override public Location getFixedSpawnLocation(World w,Random r){return new Location(w,40.5,43,-17.5,180,0);}
    @Override public BiomeProvider getDefaultBiomeProvider(WorldInfo info){
        return new BiomeProvider(){
            @Override public Biome getBiome(WorldInfo w,int x,int y,int z){return Biome.OCEAN;}
            @Override public List<Biome> getBiomes(WorldInfo w){return List.of(Biome.OCEAN);}
        };
    }
    private void landscape(){
        // Conch Street and cross-town highway, sidewalks and lane markings.
        box(-91,0,-19,91,0,-11,GRAY_CONCRETE);
        box(-91,0,8,91,0,16,GRAY_CONCRETE);
        box(-90,0,-10,-84,0,7,GRAY_CONCRETE);
        box(83,0,-10,89,0,7,GRAY_CONCRETE);
        for(int x=-88;x<=88;x+=8){box(x,0,-15,x+3,0,-15,WHITE_CONCRETE);box(x,0,12,x+3,0,12,WHITE_CONCRETE);}
        for(int x:new int[]{-40,0,40})box(x-2,0,-24,x+2,0,-19,STONE_BRICKS);
        for(int x:new int[]{-44,0,66})box(x-2,0,16,x+2,0,57,STONE_BRICKS);
        // Paths for southern buildings are on their front side, joined to the road.
        box(-60,0,57,86,0,61,GRAY_CONCRETE);
        box(-86,0,16,-82,0,61,GRAY_CONCRETE);
        Random r=new Random(120124);
        Material[] plants={PINK_WOOL,PURPLE_WOOL,RED_WOOL,YELLOW_WOOL,LIME_WOOL};
        for(int i=0;i<95;i++){
            int x=r.nextInt(199)-99,z=r.nextInt(199)-99;
            if(Math.abs(z)<24||z>=18&&z<=64||z<=-21&&z>=-51)continue;
            int h=1+r.nextInt(4);Material c=plants[r.nextInt(plants.length)];
            for(int y=1;y<=h;y++)b(x,y,z,c);
            b(x+1,h,z,c);b(x-1,h,z,c);
            if(i%4==0)b(x,0,z,SEA_LANTERN);
        }
        for(int x=-80;x<=80;x+=20)for(int z:new int[]{-21,18,63}){
            if(z==18&&Math.abs(x-66)<22)continue;
            box(x,1,z,x,4,z,COBBLESTONE_WALL);b(x,5,z,SEA_LANTERN);
        }
    }
    private void rug(int x,int y,int z,int rx,int rz,Material m){box(x-rx,y,z-rz,x+rx,y,z+rz,m);}
    private void couch(int x,int y,int z,Material m){box(x-2,y,z,x+2,y,z,m);box(x-2,y+1,z,x+2,y+1,z,m);box(x-2,y,z+1,x-2,y+1,z+1,m);box(x+2,y,z+1,x+2,y+1,z+1,m);}
    private void table(int x,int y,int z,Material top){b(x,y,z,OAK_FENCE);box(x-1,y+1,z-1,x+1,y+1,z+1,top);for(int s:new int[]{-2,2})b(x+s,y,z,OAK_PLANKS);}
    private void tv(int x,int y,int z){box(x-1,y,z,x+1,y,z,OAK_PLANKS);box(x-1,y+1,z,x+1,y+2,z,BLACK_CONCRETE);b(x,y+2,z+1,GRAY_STAINED_GLASS);}
    private void berth(int x,int y,int z,Material m){box(x-1,y,z-1,x+1,y,z+2,OAK_PLANKS);box(x-1,y+1,z,x+1,y+1,z+2,m);box(x-1,y+1,z-1,x+1,y+1,z-1,WHITE_WOOL);}
    private void porthole(int cx,int cy,int cz,int r,boolean curved,int houseX,int houseZ){
        for(int dx=-r;dx<=r;dx++)for(int dy=-r;dy<=r;dy++){
            double dist=Math.hypot(dx,dy);
            if(dist>r+.25)continue;
            int z=cz;
            if(curved){int xx=cx+dx-houseX;int yy=cy+dy;
                double radius=pineRadius(yy);z=houseZ+(int)Math.floor(Math.sqrt(Math.max(0,radius*radius-xx*xx)));
            }
            b(cx+dx,cy+dy,z,dist>=r-1?BLUE_CONCRETE:LIGHT_BLUE_STAINED_GLASS);
        }
    }
    private double pineRadius(int y){return Math.max(3,10.7*Math.sqrt(Math.max(0,1-Math.pow((y-12)/13.0,2))));}
    private void pineapple(int x,int z){
        for(int y=1;y<=25;y++){
            double r=pineRadius(y);
            for(int a=-11;a<=11;a++)for(int c=-11;c<=11;c++){
                double d=Math.hypot(a,c);if(d>r)continue;
                if(y==1||y==25||d>r-1.25){
                    int angle=(int)Math.round(Math.atan2(c,a)*r);
                    boolean seam=Math.floorMod(angle+y,7)==0||Math.floorMod(angle-y,7)==0;
                    b(x+a,y,z+c,seam?TERRACOTTA:(Math.floorMod(a+c+y,4)==0?YELLOW_CONCRETE:ORANGE_CONCRETE));
                }else if(y==9||y==17){
                    if(!(a>=-2&&a<=0&&c>=-3&&c<=-1))b(x+a,y,z+c,OAK_PLANKS);
                }
            }
        }
        // Rounded blue hatch and a clear water-filled doorway.
        for(int y=2;y<=5;y++)for(int a=-3;a<=3;a++){
            int f=z+(int)Math.floor(Math.sqrt(Math.max(0,pineRadius(y)*pineRadius(y)-a*a)));
            if(Math.abs(a)==3||y==5)b(x+a,y,f,BLUE_CONCRETE);
            else for(int zz=z+3;zz<=z+12;zz++)b(x+a,y,zz,WATER);
        }
        porthole(x-4,12,z,2,true,x,z);porthole(x+4,6,z,2,true,x,z);porthole(x+3,20,z,2,true,x,z);
        // Leaf crown: tapered, splayed, overlapping blades.
        for(int i=0;i<8;i++){double a=i*Math.PI/4;for(int y=25;y<=37-(i%2)*3;y++){
            double off=(y-25)*.65;int xx=x+(int)Math.round(Math.cos(a)*off),zz=z+(int)Math.round(Math.sin(a)*off);
            int width=y<31?1:0;box(xx-width,y,zz-width,xx+width,y,zz+width,(i%2==0?GREEN_WOOL:LIME_WOOL));
        }}
        box(x,25,z,x,39,z,GREEN_WOOL);
        // Side exhaust pipe.
        box(x+7,19,z,x+12,20,z+1,BLUE_CONCRETE);box(x+11,20,z,x+12,24,z+1,BLUE_CONCRETE);
        rug(x,2,z,2,2,RED_WOOL);couch(x-4,2,z-3,RED_WOOL);tv(x+4,2,z-4);
        box(x+5,2,z-1,x+6,2,z+3,QUARTZ_BLOCK);b(x+5,3,z+1,FURNACE);b(x+5,3,z+2,CAULDRON);
        table(x-4,2,z+2,YELLOW_WOOL);chest(x+2,2,z-5,"Pineapple supplies",WOODEN_SWORD,6);
        berth(x+3,10,z-2,BLUE_WOOL);b(x+5,10,z-3,BOOKSHELF);box(x-5,10,z-4,x-3,13,z-4,BOOKSHELF);b(x+4,12,z-3,SEA_LANTERN);
        rug(x+1,10,z+3,1,1,PINK_WOOL);box(x-3,18,z-2,x-1,19,z-2,BOOKSHELF);b(x+2,18,z-1,SEA_LANTERN);
        for(int y:new int[]{5,13,21})b(x,y,z-3,SEA_LANTERN);
    }
    private void patrick(int x,int z){
        for(int y=1;y<=10;y++)for(int a=-11;a<=11;a++)for(int c=-10;c<=10;c++){
            double d=Math.sqrt(a*a/121.0+c*c/100.0+y*y/100.0);
            if(d<=1&&d>=.77)b(x+a,y,z+c,Math.floorMod(a*3+c+y,6)==0?BROWN_TERRACOTTA:BROWN_CONCRETE);
        }
        // Excavated sand room and accessible entrance.
        box(x-7,-5,z-6,x+7,-1,z+6,WATER);
        box(x-8,-6,z-7,x+8,-6,z+7,SANDSTONE);
        box(x-2,0,z+3,x+2,4,z+10,WATER);
        box(x-2,-5,z+3,x+2,-1,z+5,WATER);
        box(x,11,z,x,15,z,GOLD_BLOCK);box(x-3,15,z,x+3,15,z,GOLD_BLOCK);b(x-3,16,z,GOLD_BLOCK);b(x+3,16,z,GOLD_BLOCK);
        couch(x-4,-5,z-3,SANDSTONE);tv(x+4,-5,z-4);berth(x+3,-5,z+2,SANDSTONE);
        table(x-4,-5,z+2,SANDSTONE);box(x-6,-5,z-5,x-5,-4,z-5,SANDSTONE);
        b(x,-5,z-5,SEA_LANTERN);chest(x+5,-5,z,"Patrick's emergency snacks",null,10);
    }
    private void squid(int x,int z){
        for(int y=1;y<=28;y++){
            int w=y<8?7:y<19?6:5,depth=y<19?5:4;
            for(int a=-w;a<=w;a++)for(int c=-depth;c<=depth;c++){
                boolean shell=Math.abs(a)==w||Math.abs(c)==depth||y==1||y==28;
                if(shell)b(x+a,y,z+c,Math.floorMod(a+c+y,7)==0?CYAN_TERRACOTTA:CYAN_CONCRETE);
                else if((y==9||y==18)&&!(a>=-2&&a<=0&&c>=-2&&c<=0))b(x+a,y,z+c,SPRUCE_PLANKS);
            }
        }
        box(x-8,11,z-2,x-7,20,z+3,CYAN_TERRACOTTA);box(x+7,11,z-2,x+8,20,z+3,CYAN_TERRACOTTA);
        box(x-6,20,z+5,x+6,22,z+6,CYAN_TERRACOTTA);
        for(int y=12;y<=20;y++){int w=y<16?2:1;box(x-w,y,z+5,x+w,y,z+(y<16?8:7),CYAN_TERRACOTTA);}
        porthole(x-4,17,z+5,2,false,x,z);porthole(x+4,17,z+5,2,false,x,z);
        box(x-1,2,z+3,x+1,5,z+6,WATER);
        box(x-2,2,z+5,x-2,5,z+5,SPRUCE_PLANKS);box(x+2,2,z+5,x+2,5,z+5,SPRUCE_PLANKS);box(x-2,6,z+5,x+2,6,z+5,SPRUCE_PLANKS);
        couch(x-3,2,z-3,PURPLE_WOOL);tv(x+3,2,z-3);table(x+3,2,z+1,CYAN_WOOL);
        berth(x+3,10,z-2,PURPLE_WOOL);box(x-4,10,z-3,x-3,12,z-3,BOOKSHELF);
        // Art gallery: three colored canvases, easel, sheet-music stand, black clarinet.
        for(int i=-3;i<=3;i+=3){box(x+i-1,20,z-3,x+i+1,23,z-3,WHITE_WOOL);b(x+i,21,z-2,PURPLE_WOOL);b(x+i,22,z-2,CYAN_WOOL);}
        b(x+3,19,z+1,OAK_FENCE);b(x+3,20,z+1,NOTE_BLOCK);box(x-3,19,z+1,x-3,21,z+1,BLACK_CONCRETE);
        b(x-3,21,z+2,GOLD_BLOCK);chest(x+3,19,z-1,"Squidward's gallery cache",IRON_SWORD,3);
        for(int y:new int[]{4,13,24})b(x,y,z-4,SEA_LANTERN);
    }
    private void krusty(int x,int z){
        for(int a=-15;a<=15;a++)for(int c=-10;c<=10;c++)for(int y=1;y<=15;y++){
            double d=Math.sqrt(c*c/100.0+(y-1)*(y-1)/196.0);
            if(d>1.03)continue;
            if(y==1)b(x+a,y,z+c,GREEN_TERRACOTTA);
            else if(d>.87||Math.abs(a)==15){
                boolean window=y>=3&&y<=6&&(Math.abs(a)==15||c>=8)&&Math.floorMod(a,6)!=0;
                b(x+a,y,z+c,window?LIGHT_BLUE_STAINED_GLASS:(a%7==0?DARK_OAK_LOG:SPRUCE_PLANKS));
            }
        }
        box(x-2,2,z+7,x+2,5,z+11,WATER);
        // Nautical flag bunting and upright clam-shell sign.
        Material[] flags={RED_WOOL,YELLOW_WOOL,BLUE_WOOL,WHITE_WOOL,ORANGE_WOOL};
        for(int i=0;i<5;i++){int a=-12+6*i;box(x+a,7-(i%2),z+10,x+a+2,8-(i%2),z+10,flags[i]);b(x+a+1,7-(i%2),z+11,WHITE_WOOL);}
        box(x-18,1,z+9,x-18,13,z+9,OAK_FENCE);box(x-21,13,z+9,x-15,17,z+9,PINK_WOOL);box(x-20,14,z+10,x-16,16,z+10,WHITE_WOOL);
        letters("KK",x-21,13,z+11,RED_WOOL,1);
        // Dining tables, red tops, barrel stools approximated with wood blocks.
        for(int a:new int[]{-10,0,10})for(int c:new int[]{0,5})table(x+a,2,z+c,RED_WOOL);
        // Cashier's boat and rear kitchen partition with order window.
        box(x-12,2,z-4,x-7,3,z-3,WHITE_WOOL);box(x-12,2,z-2,x-7,2,z-2,RED_WOOL);b(x-9,4,z-3,STONE_BUTTON);
        box(x-14,2,z-6,x+14,7,z-6,LIGHT_BLUE_CONCRETE);
        box(x-3,2,z-6,x-1,5,z-6,WATER);box(x-11,4,z-6,x-7,5,z-6,WATER);
        box(x+2,2,z-8,x+10,2,z-7,IRON_BLOCK);for(int a=3;a<=9;a+=2)b(x+a,3,z-8,FURNACE);
        b(x-5,2,z-8,CRAFTING_TABLE);b(x-6,2,z-8,CAULDRON);
        chest(x+11,2,z-7,"Krusty Krab galley",STONE_SWORD,12);
        for(int a=-12;a<=12;a+=6)b(x+a,7,z,SEA_LANTERN);
    }
    private void chum(int x,int z){
        for(int y=1;y<=19;y++){
            double r=8+y*.19;
            for(int a=-13;a<=13;a++)for(int c=-13;c<=13;c++){
                double d=Math.hypot(a,c);
                if(d<=r&&(d>=r-1.25||y==1||y==19))b(x+a,y,z+c,y==1||y==18||y==19?GRAY_CONCRETE:((a+c+y)%5==0?IRON_BLOCK:LIGHT_GRAY_CONCRETE));
            }
        }
        // Wide rolled rim, curved handle visible over the lid.
        for(int a=-14;a<=14;a++)for(int c=-14;c<=14;c++)if(Math.abs(Math.hypot(a,c)-12.5)<1)b(x+a,19,z+c,GRAY_CONCRETE);
        for(int a=-13;a<=13;a++){int yy=18+(int)Math.round(13*Math.sqrt(Math.max(0,1-a*a/169.0)));box(x+a,yy,z,x+a,yy+1,z+1,GRAY_CONCRETE);if(a<13){int ny=18+(int)Math.round(13*Math.sqrt(Math.max(0,1-(a+1)*(a+1)/169.0)));box(x+a,Math.min(yy,ny),z,x+a,Math.max(yy,ny),z+1,GRAY_CONCRETE);}}
        box(x-2,2,z+5,x+2,5,z+12,WATER);
        box(x-3,2,z+8,x-3,5,z+8,YELLOW_TERRACOTTA);box(x+3,2,z+8,x+3,5,z+8,YELLOW_TERRACOTTA);
        letters("CHUM",x-7,13,z+12,RED_WOOL,1);letters("BUCKET",x-11,8,z+12,RED_WOOL,1);
        // Front counter, menu and booths. Rear is the laboratory.
        box(x-5,2,z+1,x+5,3,z+2,RED_TERRACOTTA);box(x-6,6,z+1,x+6,8,z+1,WHITE_WOOL);
        for(int a=-4;a<=4;a+=2)b(x+a,7,z+2,BLACK_WOOL);
        table(x-5,2,z+5,GRAY_WOOL);table(x+5,2,z+5,GRAY_WOOL);
        box(x-6,2,z-5,x+6,3,z-4,IRON_BLOCK);
        box(x-4,5,z-6,x+4,10,z-6,BLUE_CONCRETE);box(x-3,6,z-5,x+3,9,z-5,BLACK_CONCRETE);box(x-3,7,z-4,x+3,7,z-4,LIME_WOOL);
        for(int a=-5;a<=5;a+=2)b(x+a,4,z-4,STONE_BUTTON);
        box(x-6,10,z-2,x+6,10,z-2,IRON_BLOCK);b(x-6,3,z-1,CAULDRON);b(x+6,3,z-1,CAULDRON);
        chest(x+4,2,z-6,"Plankton's lab supplies",BOW,4);
        for(int a=-6;a<=6;a+=3)b(x+a,12,z,SEA_LANTERN);
    }
    private static final Map<Character,String[]> FONT=Map.ofEntries(
        Map.entry('C',new String[]{"111","100","100","100","111"}),Map.entry('H',new String[]{"101","101","111","101","101"}),
        Map.entry('U',new String[]{"101","101","101","101","111"}),Map.entry('M',new String[]{"101","111","111","101","101"}),
        Map.entry('B',new String[]{"110","101","110","101","110"}),Map.entry('K',new String[]{"101","101","110","101","101"}),
        Map.entry('E',new String[]{"111","100","110","100","111"}),Map.entry('T',new String[]{"111","010","010","010","010"}));
    private void letters(String text,int x,int y,int z,Material m,int scale){
        // Front faces south; reading order is west to east when facing north.
        for(int i=0;i<text.length();i++){String[] p=FONT.get(text.charAt(i));if(p==null)continue;
            for(int row=0;row<5;row++)for(int c=0;c<3;c++)if(p[row].charAt(c)=='1')b(x+i*4+c,y+4-row,z,m);
        }
    }
    private void dome(int x,int z){
        int r=17;
        for(int a=-r;a<=r;a++)for(int c=-r;c<=r;c++)for(int y=0;y<=r;y++){
            double d=Math.sqrt(a*a+c*c+y*y);
            if(d>r+.1)continue;
            if(y==0)b(x+a,y,z+c,GRASS_BLOCK);
            else b(x+a,y,z+c,d>=r-1.4?GLASS:AIR);
        }
        // An entirely sealed visual airlock, with portal panels on opposite sides.
        box(x-3,1,z+15,x+3,6,z+21,LIGHT_BLUE_STAINED_GLASS);
        box(x-2,2,z+16,x+2,5,z+20,AIR);
        box(x-1,2,z+21,x+1,4,z+21,BLUE_CONCRETE);
        box(x-1,2,z+14,x+1,4,z+14,BLUE_CONCRETE);
        b(x,4,z+21,SEA_LANTERN);b(x,4,z+14,SEA_LANTERN);
        // Oak with thick branching crown, picnic area, exercise wheel, workshop.
        box(x-1,1,z-2,x+1,9,z,OAK_LOG);
        for(int a=-7;a<=7;a++)for(int c=-6;c<=6;c++)for(int y=7;y<=14;y++){
            if(a*a/49.0+c*c/36.0+(y-10)*(y-10)/20.0<=1)b(x+a,y,z+c,OAK_LEAVES);
        }
        box(x-1,1,z-2,x+1,9,z,OAK_LOG);
        table(x-7,1,z+4,RED_WOOL);
        box(x-8,2,z+3,x-6,2,z+5,WHITE_WOOL);b(x-7,2,z+4,RED_WOOL);
        for(int a=-4;a<=4;a++)for(int y=1;y<=9;y++)if(Math.abs(Math.hypot(a,y-5)-4)<.65)b(x+9,y,z+a,IRON_BLOCK);
        box(x-6,1,z-8,x+1,1,z-6,OAK_PLANKS);b(x-5,2,z-7,CRAFTING_TABLE);b(x-3,2,z-7,FURNACE);
        chest(x-1,2,z-7,"Sandy's workshop",IRON_SWORD,6);
        for(int a:new int[]{-9,9})for(int c:new int[]{-9,9})b(x+a,0,z+c,SEA_LANTERN);
    }
}
