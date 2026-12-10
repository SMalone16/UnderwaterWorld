package org.underwaterworld;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.bukkit.attribute.Attribute;
import java.util.*;
import static org.underwaterworld.CityGenerator.*;

public final class UnderwaterWorld extends JavaPlugin implements Listener, CommandExecutor {
    private World city;
    private CityGenerator generator;
    private NamespacedKey temporary, helmet, squidTag;
    private final Set<UUID> authorized = new HashSet<>();
    private final Map<UUID,Long> lastCommand = new HashMap<>();
    private final Map<UUID,Long> lastStroke = new HashMap<>();
    private final Map<UUID,Long> lastHit = new HashMap<>();
    private Squid boss;
    private Jellyfishing jelly;
    private SeabedLighting lighting;
    private double fishSpeed;
    private int cycleSeconds;
    private double clockRemainder;
    private long defeatedDay = Long.MIN_VALUE;
    private int cycle;
    private boolean standalone;
    private final Set<UUID> standaloneArrivals = new HashSet<>();
    // Infrastructure remains enabled even when only one classroom project is selected.
    private static final Set<String> CORE_PLUGINS = Set.of("viaversion", "viabackwards", "viarewind", "tuffxplus", "tuffx+");
    @Override public void onEnable(){
        saveDefaultConfig();
        temporary=new NamespacedKey(this,"visit_item");
        helmet=new NamespacedKey(this,"air_helmet");
        squidTag=new NamespacedKey(this,"evil_squidward");
        generator=new CityGenerator();
        String name=getConfig().getString("world-name","bikini_bottom_v1");
        if(Bukkit.getWorlds().getFirst().getName().equals(name)){getLogger().severe("City must not be the main world.");Bukkit.getPluginManager().disablePlugin(this);return;}
        city=Bukkit.createWorld(new WorldCreator(name).environment(World.Environment.NORMAL).generator(generator).generateStructures(false));
        if(city==null){getLogger().severe("Unable to create city.");Bukkit.getPluginManager().disablePlugin(this);return;}
        city.setSpawnLocation(new Location(city,40.5,43,-17.5,180,0));
        city.setPVP(false);
        city.setDifficulty(Difficulty.NORMAL);
        city.getWorldBorder().setCenter(0,0);city.getWorldBorder().setSize(220);
        city.setGameRule(GameRule.DO_MOB_SPAWNING,false);
        city.setGameRule(GameRule.DO_FIRE_TICK,false);
        city.setGameRule(GameRule.DO_WEATHER_CYCLE,false);
        city.setGameRule(GameRule.DO_DAYLIGHT_CYCLE,true);
        cycleSeconds=Math.max(60,Math.min(1200,getConfig().getInt("night-cycle-seconds",150)));
        fishSpeed=Math.max(.1,Math.min(.55,getConfig().getDouble("fish-speed",.32)));
        city.setGameRule(GameRule.KEEP_INVENTORY,true);
        city.setGameRule(GameRule.DO_MOB_LOOT,false);
        city.setStorm(false);city.setThundering(false);
        defeatedDay=getConfig().getLong("state.defeated-day",Long.MIN_VALUE);
        for(Squid s:city.getEntitiesByClass(Squid.class))if(tagged(s))s.remove();
        Objects.requireNonNull(getCommand("spongebob")).setExecutor(this);
        Bukkit.getPluginManager().registerEvents(this,this);
        jelly=new Jellyfishing(this,city,this::active);
        Bukkit.getPluginManager().registerEvents(jelly,this);
        lighting=new SeabedLighting(this,city);
        Bukkit.getPluginManager().registerEvents(lighting,this);
        Bukkit.getScheduler().runTaskTimer(this,this::tick,5,5);
        // Defer until every Paper plugin has had a chance to enable.
        Bukkit.getScheduler().runTask(this,this::initializeSpawnMode);
    }
    @Override public void onDisable(){if(lighting!=null)lighting.close();if(jelly!=null)jelly.close();if(boss!=null)boss.remove();saveConfig();}
    private void initializeSpawnMode(){
        standalone=Arrays.stream(Bukkit.getPluginManager().getPlugins())
            .filter(p->p!=this&&p.isEnabled())
            .allMatch(p->CORE_PLUGINS.contains(p.getName().toLowerCase(Locale.ROOT)));
        getLogger().info(standalone?"Standalone mode: players start in Bikini Bottom.":"Shared mode: normal ocean-entry rules apply.");
        for(Player p:Bukkit.getOnlinePlayers())arrive(p);
    }
    private void arrive(Player p){
        reconcile(p);
        if(standalone&&standaloneArrivals.add(p.getUniqueId())&&!active(p)&&!here(p))enter(p,true);
    }
    private String session(Player p){return "sessions."+p.getUniqueId();}
    private boolean active(Player p){return getConfig().contains(session(p)+".entered");}
    private boolean here(Player p){return city!=null&&p.getWorld().equals(city);}
    private long day(){return Math.floorDiv(city.getFullTime(),24000);}
    private long now(){return city.getFullTime();}
    private Location spawn(){return new Location(city,40.5,43,-17.5,180,0);}
    private Location outsideDome(){return new Location(city,DX+.5,FLOOR+3,DZ+23.5,180,0);}
    private Location insideDome(){return new Location(city,DX+.5,FLOOR+1,IN_Z+.5,180,0);}
    private boolean dome(Location l){
        if(l.getWorld()!=city)return false;
        double x=l.getX()-DX-.5,z=l.getZ()-DZ-.5,y=l.getY()-FLOOR;
        return y>=.9&&x*x+z*z+y*y<16.0*16.0 || Math.abs(x)<3&&z>=14&&z<=21&&y>=1&&y<=6;
    }
    private boolean isWater(Location l){return l.getBlock().getType()==Material.WATER;}
    private boolean itemTagged(ItemStack i,NamespacedKey k){return i!=null&&i.hasItemMeta()&&i.getItemMeta().getPersistentDataContainer().has(k,PersistentDataType.BYTE);}
    private ItemStack item(Material m,int amount,String name,boolean isHelmet){
        ItemStack i=new ItemStack(m,amount);ItemMeta meta=i.getItemMeta();
        meta.displayName(Component.text(name,NamedTextColor.AQUA));meta.getPersistentDataContainer().set(temporary,PersistentDataType.BYTE,(byte)1);
        if(isHelmet){meta.getPersistentDataContainer().set(helmet,PersistentDataType.BYTE,(byte)1);meta.setUnbreakable(true);}
        i.setItemMeta(meta);return i;
    }
    private boolean equipped(Player p){return itemTagged(p.getInventory().getHelmet(),helmet);}
    private void removeVisitItems(Player p){
        PlayerInventory inv=p.getInventory();
        for(int i=0;i<inv.getSize();i++)if(itemTagged(inv.getItem(i),temporary))inv.setItem(i,null);
        if(itemTagged(p.getItemOnCursor(),temporary))p.setItemOnCursor(null);
    }
    private boolean teleport(Player p,Location l){
        authorized.add(p.getUniqueId());
        try{return p.teleport(l,PlayerTeleportEvent.TeleportCause.PLUGIN);}finally{authorized.remove(p.getUniqueId());}
    }
    private void message(Player p,String m){p.sendMessage(Component.text(m,NamedTextColor.AQUA));}
    private void action(Player p,String m,NamedTextColor color){p.sendActionBar(Component.text(m,color));}
    private void title(Player p,String t,String s){p.showTitle(Title.title(Component.text(t,NamedTextColor.GOLD),Component.text(s,NamedTextColor.AQUA)));}
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        if(!(sender instanceof Player p)){sender.sendMessage("Player command.");return true;}
        String sub=args.length==0?"mod":args[0].toLowerCase(Locale.ROOT);
        if(sub.equals("help")){message(p,"/spongebob mod • /spongebob leave (after sunrise) • /spongebob emergency (any time)");return true;}
        if(sub.equals("emergency")){if(active(p))leave(p,"Emergency exit");else message(p,"You are not visiting Bikini Bottom.");return true;}
        long ms=System.currentTimeMillis();
        if(ms-lastCommand.getOrDefault(p.getUniqueId(),0L)<3000){message(p,"Please wait three seconds.");return true;}
        lastCommand.put(p.getUniqueId(),ms);
        if(sub.equals("mod")||sub.equals("join")){
            enter(p,false);
        }else if(sub.equals("leave")||sub.equals("exit")){
            if(!active(p)){message(p,"You are not visiting.");return true;}
            if(day()<=Math.floorDiv(getConfig().getLong(session(p)+".entered"),24000)){message(p,"The surface gate opens at the next sunrise. /spongebob emergency is always available.");return true;}
            leave(p,"Returned to the surface");
        }else message(p,"Use /spongebob help.");
        return true;
    }
    private void enter(Player p,boolean automatic){
        if(active(p)||here(p)){message(p,"You are already visiting.");return;}
        if(p.getGameMode()!=GameMode.SURVIVAL&&p.getGameMode()!=GameMode.ADVENTURE){message(p,"Enter in survival or adventure mode.");return;}
        if(!automatic&&day()<getConfig().getLong("cooldowns."+p.getUniqueId(),Long.MIN_VALUE)){message(p,"Return on the next Minecraft day.");return;}
        if(!standalone&&getConfig().getBoolean("require-ocean-entry",true)&&!p.getLocation().getBlock().getBiome().getKey().getKey().contains("ocean")){
            message(p,"Find an ocean biome before entering Bikini Bottom.");return;
        }
        if(p.getInventory().getHelmet()!=null&&!p.getInventory().getHelmet().getType().isAir()&&p.getInventory().firstEmpty()<0){message(p,"Make an inventory slot available for your diving helmet.");return;}
        p.closeInventory();
        String s=session(p);
        getConfig().set(s+".return",p.getLocation());
        getConfig().set(s+".entered",now());
        getConfig().set(s+".claims",new ArrayList<String>());saveConfig();
        if(!teleport(p,spawn())){getConfig().set(s,null);saveConfig();message(p,"Entry failed.");return;}
        ItemStack h=item(Material.CHAINMAIL_HELMET,1,"Sandy's Air Helmet",true);
        if(p.getInventory().getHelmet()==null||p.getInventory().getHelmet().getType().isAir())p.getInventory().setHelmet(h);
        else p.getInventory().addItem(h);
        p.setRemainingAir(p.getMaximumAir());
        title(p,"BIKINI BOTTOM","I'm ready! Explore by day. Watch for Squidward at night.");
        p.playSound(p.getLocation(),Sound.BLOCK_NOTE_BLOCK_PLING,1,1.5f);
        message(p,"Swim toward your view, sprint to dash, sneak to descend. Right-click supply chests and Sandy's airlock. Find jellyfishing nets outside the pineapple or Patrick's rock. Sell catches and upgrade nets at the Krusty Krab. Wear the air helmet inside the dome.");
    }
    private void leave(Player p,String reason){
        String s=session(p);
        Location back=getConfig().getLocation(s+".return");
        if(back==null||back.getWorld()==null||back.getWorld()==city)back=Bukkit.getWorlds().stream().filter(w->w!=city).findFirst().orElseThrow().getSpawnLocation();
        p.closeInventory();
        if(!teleport(p,back)){message(p,"Return teleport failed; your session is still active. Try /spongebob emergency.");return;}
        if(jelly!=null)jelly.detach(p);
        removeVisitItems(p);p.setFallDistance(0);
        getConfig().set(s,null);
        getConfig().set("cooldowns."+p.getUniqueId(),day()+Math.max(1,getConfig().getInt("reentry-days",1)));
        saveConfig();title(p,reason,"Come back another Minecraft day.");
    }
    private boolean expired(Player p){return !standalone&&now()-getConfig().getLong(session(p)+".entered")>=24000L*Math.max(1,getConfig().getInt("max-visits-days",3));}
    private void reconcile(Player p){
        if(active(p)){if(expired(p)||!here(p))leave(p,"Visit ended");}
        else {removeVisitItems(p);if(here(p)){Location l=Bukkit.getWorlds().stream().filter(w->w!=city).findFirst().orElseThrow().getSpawnLocation();teleport(p,l);}}
    }
    @EventHandler public void join(PlayerJoinEvent e){Bukkit.getScheduler().runTask(this,()->{if(e.getPlayer().isOnline())arrive(e.getPlayer());});}
    @EventHandler public void quit(PlayerQuitEvent e){UUID id=e.getPlayer().getUniqueId();lastCommand.remove(id);lastStroke.remove(id);lastHit.remove(id);if(jelly!=null)jelly.detach(e.getPlayer());}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void teleportGuard(PlayerTeleportEvent e){
        if(authorized.contains(e.getPlayer().getUniqueId()))return;
        if(e.getTo()==null)return;
        boolean from=e.getFrom().getWorld()==city,to=e.getTo().getWorld()==city;
        if(from!=to){e.setCancelled(true);}
        else if(to&&dome(e.getTo())&&!equipped(e.getPlayer()))e.setCancelled(true);
    }
    @EventHandler public void commandGuard(PlayerCommandPreprocessEvent e){
        if(!here(e.getPlayer())||e.getPlayer().isOp())return;
        String cmd=e.getMessage().split(" ")[0].toLowerCase(Locale.ROOT);
        if(!Set.of("/spongebob","/bikinibottom","/underwaterworld:spongebob","/underwaterworld:bikinibottom").contains(cmd)){e.setCancelled(true);message(e.getPlayer(),"Use /spongebob leave or emergency during your visit.");}
    }
    @EventHandler(ignoreCancelled=true) public void move(PlayerMoveEvent e){
        Player p=e.getPlayer();if(!here(p)||e instanceof PlayerTeleportEvent)return;
        Location from=e.getFrom(),to=e.getTo();if(to==null)return;
        // Pure look packets and tiny steps need no velocity work. Keep boundary
        // protection independent of the movement-assist rate limit.
        double dx=to.getX()-from.getX(),dz=to.getZ()-from.getZ();
        if(dx==0&&dz==0&&to.getY()==from.getY())return;
        boolean inDome=dome(to);
        if(inDome&&!equipped(p)){
            if(!dome(from)){e.setTo(from);action(p,"AIRLOCK • Equip Sandy's air helmet!",NamedTextColor.RED);}
            return;
        }
        if(to.getY()>SEA-1){e.setTo(from);return;}
        double horizontalSq=dx*dx+dz*dz;
        if(inDome||horizontalSq<.000625||horizontalSq>.81)return;
        long t=System.nanoTime();UUID id=p.getUniqueId();
        Long last=lastStroke.get(id);
        if(last!=null&&t-last<200_000_000L)return;
        lastStroke.put(id,t);
        if(!active(p)||!isWater(to)||!isWater(p.getEyeLocation()))return;
        Vector view=to.getDirection(), flat=new Vector(view.getX(),0,view.getZ());
        if(flat.lengthSquared()<.0001)return;
        flat.normalize();Vector movement=new Vector(dx,0,dz).multiply(1/Math.sqrt(horizontalSq));
        double forward=movement.dot(flat);
        // Preserve strafing/backwards movement; forward thrust follows vertical camera pitch.
        double speed=fishSpeed*(p.isSprinting()?1.5:1);
        Vector v=movement.multiply(speed);
        v.setY(p.isSneaking()?-.23:Math.max(-.32,Math.min(.32,view.getY()*speed*Math.max(0,forward))));
        if(!Double.isFinite(v.lengthSquared()))return;
        Vector current=p.getVelocity();
        Vector next=current.clone().multiply(.25).add(v.multiply(.75));
        if(next.distanceSquared(current)>.0036)p.setVelocity(next);
    }
    @EventHandler public void interact(PlayerInteractEvent e){
        Player p=e.getPlayer();if(!here(p)||!active(p)||e.getHand()!=EquipmentSlot.HAND)return;
        if(jelly!=null&&jelly.interact(e))return;
        Block b=e.getClickedBlock();
        if(b==null||e.getAction()!=Action.RIGHT_CLICK_BLOCK)return;
        int x=b.getX(),y=b.getY(),z=b.getZ();
        if(Math.abs(x-DX)<=1&&y>=FLOOR+2&&y<=FLOOR+4&&(z==DZ+21||z==DZ+14)){
            e.setCancelled(true);
            if(z==DZ+21&&!dome(p.getLocation())){
                if(!equipped(p)){action(p,"AIRLOCK DENIED • Equip your air helmet",NamedTextColor.RED);p.playSound(p.getLocation(),Sound.BLOCK_NOTE_BLOCK_BASS,1,.6f);return;}
                teleport(p,insideDome());title(p,"SANDY'S TREEDOME","Keep your air helmet equipped.");
            }else if(dome(p.getLocation())){teleport(p,outsideDome());action(p,"Back in the ocean",NamedTextColor.AQUA);}
            p.playSound(p.getLocation(),Sound.BLOCK_IRON_DOOR_OPEN,1,1);return;
        }
        for(Loot l:generator.loot())if(l.pos().equals(new Pos(x,y,z))){
            e.setCancelled(true);String s=session(p)+".claims";
            List<String> claims=new ArrayList<>(getConfig().getStringList(s));
            if(claims.contains(l.name())){action(p,"Already collected on this visit",NamedTextColor.GRAY);return;}
            int slots=l.weapon()==Material.BOW?3:l.weapon()==null?1:2;
            int free=0;for(ItemStack i:p.getInventory().getStorageContents())if(i==null||i.getType().isAir())free++;
            if(free<slots){action(p,"Free "+slots+" inventory slots first",NamedTextColor.RED);return;}
            // Record before grant, preventing repeat claims across reconnects.
            claims.add(l.name());getConfig().set(s,claims);saveConfig();
            if(l.weapon()!=null)p.getInventory().addItem(item(l.weapon(),1,l.name()+" weapon",false));
            if(l.weapon()==Material.BOW)p.getInventory().addItem(item(Material.ARROW,24,"Adventure arrows",false));
            p.getInventory().addItem(item(Material.COOKED_BEEF,l.food(),"Adventure rations",false));
            p.playSound(p.getLocation(),Sound.BLOCK_CHEST_OPEN,1,1);action(p,l.name()+" • "+claims.size()+"/"+generator.loot().size()+" caches",NamedTextColor.GREEN);return;
        }
        if(b.getType()==Material.NOTE_BLOCK){e.setCancelled(true);p.playSound(b.getLocation(),Sound.BLOCK_NOTE_BLOCK_FLUTE,1,.55f);}
        else if(b.getType().isInteractable())e.setCancelled(true);
    }
    @EventHandler public void invOpen(InventoryOpenEvent e){if(e.getPlayer() instanceof Player p&&here(p)&&e.getInventory().getType()!=InventoryType.CRAFTING&&e.getInventory().getType()!=InventoryType.PLAYER)e.setCancelled(true);}
    @EventHandler public void invClick(InventoryClickEvent e){
        if(!(e.getWhoClicked() instanceof Player p)||!here(p))return;
        if(e.getSlotType()==InventoryType.SlotType.CRAFTING||e.getSlotType()==InventoryType.SlotType.RESULT||e.getAction()==InventoryAction.DROP_ALL_CURSOR||e.getAction()==InventoryAction.DROP_ONE_CURSOR||e.getAction()==InventoryAction.DROP_ALL_SLOT||e.getAction()==InventoryAction.DROP_ONE_SLOT)e.setCancelled(true);
    }
    @EventHandler public void drop(PlayerDropItemEvent e){if(here(e.getPlayer())&&itemTagged(e.getItemDrop().getItemStack(),temporary))e.setCancelled(true);}
    @EventHandler public void pickup(EntityPickupItemEvent e){if(e.getEntity() instanceof Player p&&here(p)&&itemTagged(e.getItem().getItemStack(),temporary))e.setCancelled(true);}
    @EventHandler public void breakBlock(BlockBreakEvent e){if(e.getBlock().getWorld()==city)e.setCancelled(true);}
    @EventHandler public void place(BlockPlaceEvent e){if(e.getBlock().getWorld()==city)e.setCancelled(true);}
    @EventHandler public void bucketFill(PlayerBucketFillEvent e){if(here(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void bucketEmpty(PlayerBucketEmptyEvent e){if(here(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void flow(BlockFromToEvent e){if(e.getBlock().getWorld()==city&&dome(e.getToBlock().getLocation().add(.5,.5,.5)))e.setCancelled(true);}
    @EventHandler public void entityExplosion(EntityExplodeEvent e){if(e.getLocation().getWorld()==city)e.blockList().clear();}
    @EventHandler public void blockExplosion(BlockExplodeEvent e){if(e.getBlock().getWorld()==city)e.blockList().clear();}
    @EventHandler public void burn(BlockBurnEvent e){if(e.getBlock().getWorld()==city)e.setCancelled(true);}
    @EventHandler public void fade(BlockFadeEvent e){if(e.getBlock().getWorld()==city)e.setCancelled(true);}
    @EventHandler public void leaves(LeavesDecayEvent e){if(e.getBlock().getWorld()==city)e.setCancelled(true);}
    @EventHandler public void growth(BlockGrowEvent e){if(e.getBlock().getWorld()==city)e.setCancelled(true);}
    @EventHandler public void spawnMob(CreatureSpawnEvent e){if(e.getLocation().getWorld()==city&&e.getSpawnReason()!=CreatureSpawnEvent.SpawnReason.CUSTOM)e.setCancelled(true);}
    @EventHandler public void damage(EntityDamageEvent e){
        if(e.getEntity().getWorld()!=city)return;
        if(e.getEntity() instanceof Player&&e.getCause()==EntityDamageEvent.DamageCause.DROWNING)e.setCancelled(true);
        if(e.getEntity() instanceof Squid s&&tagged(s)&&!night())e.setCancelled(true);
    }
    @EventHandler public void pvp(EntityDamageByEntityEvent e){
        if(e.getEntity() instanceof Player&&e.getEntity().getWorld()==city){
            Entity a=e.getDamager();if(a instanceof Player||a instanceof Projectile pr&&pr.getShooter() instanceof Player)e.setCancelled(true);
        }
    }
    @EventHandler public void death(PlayerDeathEvent e){
        if(here(e.getEntity())){e.setKeepInventory(true);e.getDrops().clear();e.setKeepLevel(true);e.setDroppedExp(0);}
    }
    @EventHandler public void respawn(PlayerRespawnEvent e){if(active(e.getPlayer()))e.setRespawnLocation(spawn());}
    private boolean tagged(Squid s){return s.getPersistentDataContainer().has(squidTag,PersistentDataType.BYTE);}
    private boolean night(){long t=city.getTime();return t>=13000&&t<23000;}
    @EventHandler public void squidDeath(EntityDeathEvent e){
        if(e.getEntity() instanceof Squid s&&s.getWorld()==city&&tagged(s)){
            defeatedDay=day();getConfig().set("state.defeated-day",defeatedDay);saveConfig();
            e.getDrops().clear();e.setDroppedExp(0);boss=null;
            for(Player p:city.getPlayers())if(p.getLocation().distanceSquared(lair())<50*50)title(p,"SQUIDWARD DEFEATED","Conch Street is safe until tomorrow night.");
        }
    }
    private Location lair(){return new Location(city,SX+.5,FLOOR+4,SZ+10.5);}
    private void tick(){
        if(city==null)return;
        cycle++;
        // Let the vanilla clock run normally between updates and add only the
        // missing ticks once per second. Never change the overworld clock.
        if(cycle%4==0){
            clockRemainder+=24000.0/cycleSeconds-20;
            long extra=(long)clockRemainder;clockRemainder-=extra;
            if(extra>0)city.setFullTime(city.getFullTime()+extra);
        }
        if(lighting!=null)lighting.tick();
        for(Player p:city.getPlayers()){
            if(!active(p)){reconcile(p);continue;}
            if(expired(p)){leave(p,"Three-day visit complete");continue;}
            p.setRemainingAir(p.getMaximumAir());p.setFallDistance(0);
            if(dome(p.getLocation())&&!equipped(p)){
                teleport(p,outsideDome());action(p,"AIRLOCK • Helmet removed; returned to water",NamedTextColor.RED);continue;
            }
            if(cycle%8==0){
                long remaining=Math.max(0,24000L*Math.max(1,getConfig().getInt("max-visits-days",3))-(now()-getConfig().getLong(session(p)+".entered")));
                int caches=getConfig().getStringList(session(p)+".claims").size();
                String place=place(p.getLocation());
                String time=standalone?"": " | "+(long)Math.ceil(remaining*cycleSeconds/24000.0)+"s left";
                String wallet=jelly==null?"":" | "+jelly.walletText(p);
                action(p,place+" | "+(night()?"NIGHT - Beware Squidward":"DAY")+" | Caches "+caches+"/"+generator.loot().size()+wallet+time,night()?NamedTextColor.RED:NamedTextColor.AQUA);
            }
        }
        updateBoss();
        if(jelly!=null)jelly.tick(boss,night());
    }
    private String place(Location l){
        if(dome(l))return "Sandy's Treedome";
        double x=l.getX(),z=l.getZ();
        if(z<-23&&z>-52){if(Math.abs(x+40)<15)return "Patrick's Rock";if(Math.abs(x)<15)return "Squidward's House";if(Math.abs(x-40)<15)return "SpongeBob's Pineapple";}
        if(z>20&&z<55){if(Math.abs(x+44)<21)return "Krusty Krab";if(Math.abs(x)<17)return "Chum Bucket";}
        if(Math.hypot(x-DX,z-DZ)<23)return "Treedome Airlock";
        return "Bikini Bottom";
    }
    private void updateBoss(){
        Location home=lair();double radius=Math.max(8,Math.min(40,getConfig().getDouble("boss-radius",24)));
        if(!night()||defeatedDay==day()){
            if(boss!=null){boss.remove();boss=null;}return;
        }
        Player target=null;double nearest=Double.POSITIVE_INFINITY;
        for(Player p:city.getPlayers()){
            if(!active(p)||p.isDead()||p.getGameMode()==GameMode.SPECTATOR||dome(p.getLocation())||p.getLocation().distanceSquared(home)>radius*radius)continue;
            double d=p.getLocation().distanceSquared(boss!=null&&boss.isValid()?boss.getLocation():home);
            if(d<nearest){nearest=d;target=p;}
        }
        if(target==null){if(boss!=null){boss.remove();boss=null;}return;}
        if(boss==null||!boss.isValid()){
            boss=city.spawn(home,Squid.class);
            boss.getPersistentDataContainer().set(squidTag,PersistentDataType.BYTE,(byte)1);
            boss.customName(Component.text("EVIL SQUIDWARD",NamedTextColor.DARK_RED));boss.setCustomNameVisible(true);
            boss.setPersistent(false);
            var hp=boss.getAttribute(Attribute.MAX_HEALTH);
            if(hp!=null){hp.setBaseValue(Math.max(2,Math.min(100,2*getConfig().getDouble("boss-health-hearts",15))));boss.setHealth(hp.getValue());}
            title(target,"EVIL SQUIDWARD","Get a weapon or swim away!");
            target.playSound(home,Sound.BLOCK_NOTE_BLOCK_FLUTE,1,.5f);
        }
        if(boss.getLocation().distanceSquared(home)>radius*radius*1.25){boss.teleport(home);}
        Vector d=target.getLocation().add(0,.6,0).toVector().subtract(boss.getLocation().toVector());
        if(d.lengthSquared()>.05){Vector v=d.normalize().multiply(.35);boss.setVelocity(v);}
        if(boss.getLocation().distanceSquared(target.getLocation())<3.6*3.6&&boss.hasLineOfSight(target)){
            long t=System.currentTimeMillis();UUID id=target.getUniqueId();
            if(t-lastHit.getOrDefault(id,0L)>1250){
                lastHit.put(id,t);target.damage(Math.max(1,Math.min(10,getConfig().getDouble("boss-damage-hearts",2)*2)),boss);
                target.playSound(target.getLocation(),Sound.BLOCK_NOTE_BLOCK_FLUTE,1,.65f);
            }
        }
    }
}
