package org.underwaterworld;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.Player;
import org.bukkit.entity.Squid;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.*;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.function.Predicate;
import java.util.concurrent.ThreadLocalRandom;
import static org.underwaterworld.CityGenerator.*;

/** All world access is on the server thread; no chunk loads during spawning or casting. */
final class Jellyfishing implements Listener {
    private static final int CAP=36, LOCAL_CAP=4;
    private static final double RANGE=14, AIM=Math.cos(Math.toRadians(17));
    private static final int[][] CHESTS={{45,FLOOR+1,-22},{-45,FLOOR+1,-22}};
    private static final Particle.DustOptions PINK=new Particle.DustOptions(Color.fromRGB(255,75,190),1.2f);
    private static final String RECORDS="state.jellyfish-records";
    private final JavaPlugin plugin;
    private final World world;
    private final Predicate<Player> active;
    private final NamespacedKey netTag, temporary;
    private final Map<UUID,Jelly> shoal=new LinkedHashMap<>();
    private final Map<UUID,Long> lastCast=new HashMap<>();
    private final Set<UUID> lit=new HashSet<>();
    private final Map<UUID,Scoreboard> priorBoards=new HashMap<>();
    private final List<Catch> records=new ArrayList<>();
    private final Scoreboard board;
    private final Objective objective;
    private int ticks;
    private int spawnOffset;

    private record Jelly(Squid squid,double weight,boolean giant,int born) {}
    private record Catch(String player,double weight) {}

    Jellyfishing(JavaPlugin plugin,World world,Predicate<Player> active) {
        this.plugin=plugin;this.world=world;this.active=active;
        netTag=new NamespacedKey(plugin,"jelly_net");
        temporary=new NamespacedKey(plugin,"visit_item");
        board=Objects.requireNonNull(Bukkit.getScoreboardManager()).getNewScoreboard();
        objective=board.registerNewObjective("jellyfish",Criteria.DUMMY,
                Component.text("JELLYFISH JAM!",NamedTextColor.LIGHT_PURPLE));
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        for(Map<?,?> entry:plugin.getConfig().getMapList(RECORDS)) {
            if(entry.get("player") instanceof String name && entry.get("weight") instanceof Number n
                    && Double.isFinite(n.doubleValue()) && n.doubleValue()>0)
                records.add(new Catch(name,n.doubleValue()));
        }
        trimRecords();refreshBoard();
        if(enabled()) for(int[] pos:CHESTS) installChest(pos);
    }

    private boolean enabled(){return plugin.getConfig().getBoolean("jellyfishing.enabled",true);}
    private boolean eligible(Player p){
        return p.getWorld()==world&&active.test(p)&&!p.isDead()
                &&(p.getGameMode()==GameMode.SURVIVAL||p.getGameMode()==GameMode.ADVENTURE);
    }
    private boolean wet(Location l){return l.getBlock().getType()==Material.WATER;}
    private void installChest(int[] pos){
        Block b=world.getBlockAt(pos[0],pos[1],pos[2]);
        if(b.getType()==Material.WATER){
            b.setType(Material.CHEST,false);
            if(b.getBlockData() instanceof Waterlogged data){data.setWaterlogged(true);b.setBlockData(data,false);}
        }else if(b.getType()!=Material.CHEST){
            plugin.getLogger().warning("Jellyfishing chest obstructed at "+Arrays.toString(pos)+"; leaving existing block intact.");
        }
    }
    private boolean net(ItemStack stack){
        return stack!=null&&stack.getType()==Material.FISHING_ROD&&stack.hasItemMeta()
                &&stack.getItemMeta().getPersistentDataContainer().has(netTag,PersistentDataType.BYTE);
    }
    private ItemStack visitItem(Material type,String name,boolean rod){
        ItemStack stack=new ItemStack(type);var meta=stack.getItemMeta();
        meta.displayName(Component.text(name,NamedTextColor.LIGHT_PURPLE));
        meta.getPersistentDataContainer().set(temporary,PersistentDataType.BYTE,(byte)1);
        if(rod){
            meta.getPersistentDataContainer().set(netTag,PersistentDataType.BYTE,(byte)1);
            meta.setUnbreakable(true);
            meta.lore(List.of(Component.text("Aim at a pink jellyfish and right-click.",NamedTextColor.AQUA),
                    Component.text("Bigger jellyfish are harder to net!",NamedTextColor.YELLOW)));
        }
        stack.setItemMeta(meta);return stack;
    }
    private void action(Player p,String text,NamedTextColor color){p.sendActionBar(Component.text(text,color));}

    boolean interact(PlayerInteractEvent event){
        Player p=event.getPlayer();
        if(!enabled()||!eligible(p)||event.getHand()!=EquipmentSlot.HAND)return false;
        if(event.getAction()!=Action.RIGHT_CLICK_AIR&&event.getAction()!=Action.RIGHT_CLICK_BLOCK)return false;
        Block b=event.getClickedBlock();
        if(b!=null&&b.getType()==Material.CHEST){
            for(int[] pos:CHESTS)if(b.getX()==pos[0]&&b.getY()==pos[1]&&b.getZ()==pos[2]){
                event.setCancelled(true);
                if(Arrays.stream(p.getInventory().getContents()).anyMatch(this::net)){
                    action(p,"You already have a jellyfishing net!",NamedTextColor.YELLOW);return true;
                }
                if(p.getInventory().firstEmpty()<0){action(p,"Free an inventory slot first.",NamedTextColor.RED);return true;}
                p.getInventory().addItem(visitItem(Material.FISHING_ROD,"Jellyfishing Net",true));
                p.sendMessage(Component.text("Jellyfishing! Aim at a pink jellyfish and right-click underwater. Big ones can escape!",NamedTextColor.LIGHT_PURPLE));
                p.playSound(p.getLocation(),Sound.BLOCK_CHEST_OPEN,1,1);return true;
            }
        }
        if(!net(p.getInventory().getItemInMainHand()))return false;
        // Let existing supply caches, airlock panels and musical blocks retain their controls.
        if(b!=null&&(b.getType().isInteractable()||b.getType()==Material.BLUE_CONCRETE))return false;
        event.setCancelled(true);cast(p);return true;
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void vanillaFishing(PlayerFishEvent event){
        Player p=event.getPlayer();if(p.getWorld()!=world)return;
        // No vanilla surface loot or hooking other players in this adventure.
        if(!enabled()&&!net(p.getInventory().getItemInMainHand()))return;
        boolean wasCancelled=event.isCancelled();
        event.setCancelled(true);
        if(!wasCancelled&&enabled()&&eligible(p)&&event.getState()==PlayerFishEvent.State.FISHING
                &&event.getHand()!=EquipmentSlot.OFF_HAND&&net(p.getInventory().getItemInMainHand()))cast(p);
    }

    // Legacy clients may send an entity-interaction packet instead of an item-use
    // packet when the crosshair is directly on a nearby squid.
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void interactEntity(PlayerInteractEntityEvent event){
        Player p=event.getPlayer();
        if(!enabled()||!eligible(p)||event.getHand()!=EquipmentSlot.HAND
                ||!net(p.getInventory().getItemInMainHand())
                ||!shoal.containsKey(event.getRightClicked().getUniqueId()))return;
        event.setCancelled(true);cast(p);
    }

    private void cast(Player p){
        if(!wet(p.getEyeLocation())){action(p,"Jellyfish live underwater!",NamedTextColor.RED);return;}
        long now=System.nanoTime();Long last=lastCast.get(p.getUniqueId());
        if(last!=null&&now-last<2_000_000_000L)return;
        lastCast.put(p.getUniqueId(),now);
        Location eye=p.getEyeLocation();Vector direction=eye.getDirection().normalize();
        Jelly target=null;double best=-Double.MAX_VALUE;
        for(Jelly j:shoal.values()){
            if(!j.squid.isValid()||j.squid.isDead())continue;
            Vector offset=j.squid.getLocation().add(0,.3,0).toVector().subtract(eye.toVector());
            double distance=offset.length();if(distance<.01||distance>RANGE)continue;
            double dot=offset.multiply(1/distance).dot(direction);
            if(dot<AIM||!p.hasLineOfSight(j.squid))continue;
            double score=dot-distance*.008;
            if(score>best){best=score;target=j;}
        }
        Location end=target==null?eye.clone().add(direction.clone().multiply(5)):target.squid.getLocation().add(0,.3,0);
        Vector delta=end.toVector().subtract(eye.toVector());
        for(int i=1;i<=8;i++)p.spawnParticle(Particle.BUBBLE,eye.clone().add(delta.clone().multiply(i/8.0)),2,.05,.05,.05,0);
        p.playSound(p.getLocation(),Sound.ENTITY_FISHING_BOBBER_THROW,.8f,1.2f);
        if(target==null){action(p,"Empty net! Aim at a nearby pink jellyfish.",NamedTextColor.GRAY);return;}
        Location caughtAt=target.squid.getLocation();
        shoal.remove(target.squid.getUniqueId());target.squid.remove();
        if(ThreadLocalRandom.current().nextDouble()>=JellyfishRules.catchChance(target.weight)){
            world.spawnParticle(Particle.BUBBLE,caughtAt,8,.4,.4,.4,.05);
            action(p,"It slipped through the net! ("+weight(target.weight)+")",NamedTextColor.YELLOW);
            p.playSound(p.getLocation(),Sound.ENTITY_FISHING_BOBBER_SPLASH,1,.8f);return;
        }
        boolean ranked=record(p,target.weight);
        String label=target.giant?"GIANT JELLYFISH!":"JELLYFISH CAUGHT!";
        p.showTitle(Title.title(Component.text(label,NamedTextColor.LIGHT_PURPLE),
                Component.text(weight(target.weight)+(ranked?" - Top 3!":""),NamedTextColor.GOLD)));
        p.playSound(p.getLocation(),Sound.ENTITY_PLAYER_LEVELUP,.8f,ranked?1.4f:1.8f);
        if(!p.getInventory().addItem(visitItem(Material.PINK_DYE,"Jellyfish - "+weight(target.weight),false)).isEmpty())
            p.sendMessage(Component.text("Inventory full; your catch still counts on the leaderboard.",NamedTextColor.YELLOW));
        if(ranked)for(Player viewer:world.getPlayers())if(eligible(viewer)){
            viewer.sendMessage(Component.text(p.getName()+" netted a "+weight(target.weight)+" jellyfish! New top-three catch!",NamedTextColor.LIGHT_PURPLE));
            attachBoard(viewer);
        }
    }

    private String weight(double pounds){return String.format(Locale.ROOT,"%.1f lb",pounds);}
    private void trimRecords(){
        records.sort(Comparator.comparingDouble(Catch::weight).reversed());
        while(records.size()>3)records.removeLast();
    }
    private boolean record(Player p,double pounds){
        if(records.size()==3&&pounds<=records.getLast().weight)return false;
        records.add(new Catch(p.getName(),pounds));trimRecords();
        List<Map<String,Object>> saved=new ArrayList<>();
        for(Catch c:records)saved.add(Map.of("player",c.player,"weight",c.weight));
        plugin.getConfig().set(RECORDS,saved);plugin.saveConfig();refreshBoard();return true;
    }
    private void refreshBoard(){
        for(String entry:new HashSet<>(board.getEntries()))board.resetScores(entry);
        if(records.isEmpty())return;
        String[] colors={"§6","§b","§d"};
        for(int i=0;i<3;i++){
            String line=colors[i]+(i+1)+". ";
            if(i<records.size()){
                Catch c=records.get(i);String name=c.player.substring(0,Math.min(16,c.player.length()));
                line+=name+" §f"+weight(c.weight);
            }else line+="Unclaimed";
            objective.getScore(line).setScore(3-i);
        }
    }
    private void attachBoard(Player p){
        if(records.isEmpty()||priorBoards.containsKey(p.getUniqueId()))return;
        priorBoards.put(p.getUniqueId(),p.getScoreboard());p.setScoreboard(board);
    }
    private void illuminate(Player p){
        UUID id=p.getUniqueId();PotionEffect current=p.getPotionEffect(PotionEffectType.NIGHT_VISION);
        if(current==null){lit.add(id);}
        else if(!ours(current)){lit.remove(id);return;}
        else if(!lit.contains(id))return;
        if(current==null||current.getDuration()<260)
            p.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION,400,0,true,false,false));
    }
    private boolean ours(PotionEffect effect){
        return effect!=null&&effect.getAmplifier()==0&&effect.isAmbient()&&!effect.hasParticles()&&!effect.hasIcon()
                &&effect.getDuration()<=400&&effect.getDuration()>0;
    }
    private void unlight(Player p){
        if(lit.remove(p.getUniqueId())&&ours(p.getPotionEffect(PotionEffectType.NIGHT_VISION)))p.removePotionEffect(PotionEffectType.NIGHT_VISION);
    }
    void detach(Player p){
        lastCast.remove(p.getUniqueId());unlight(p);
        Scoreboard previous=priorBoards.remove(p.getUniqueId());
        if(previous!=null&&p.getScoreboard()==board)p.setScoreboard(previous);
    }

    // Called by the existing five-tick city loop; maintenance runs once per second.
    void tick(Squid boss,boolean night){
        ticks+=5;if(ticks%20!=0)return;
        List<Player> players=world.getPlayers().stream().filter(this::eligible).toList();
        for(Player p:world.getPlayers()){
            if(!eligible(p)){detach(p);continue;}
            if(plugin.getConfig().getBoolean("bright-water",true))illuminate(p);else unlight(p);
            if(enabled())attachBoard(p);
            else {Scoreboard previous=priorBoards.remove(p.getUniqueId());if(previous!=null&&p.getScoreboard()==board)p.setScoreboard(previous);}
        }
        // A defensive cleanup for any externally moved player.
        Set<UUID> tracked=new HashSet<>(priorBoards.keySet());tracked.addAll(lit);
        for(UUID id:tracked){Player p=Bukkit.getPlayer(id);if(p!=null&&p.getWorld()!=world)detach(p);}
        Iterator<Jelly> it=shoal.values().iterator();
        while(it.hasNext()){
            Jelly j=it.next();Squid s=j.squid;
            if(!enabled()||!s.isValid()||s.isDead()||ticks-j.born>1800||j.giant&&!night
                    ||players.stream().noneMatch(p->p.getLocation().distanceSquared(s.getLocation())<32*32)
                    ||!wet(s.getLocation())){
                s.remove();it.remove();continue;
            }
            world.spawnParticle(Particle.DUST,s.getLocation().add(0,.4,0),3,.35,.25,.35,0,PINK);
        }
        if(!enabled()||players.isEmpty()||ticks%40!=0)return;
        // Rotate starting player so a crowded classroom gets fair access to the global cap.
        for(int i=0;i<players.size()&&shoal.size()<CAP;i++){
            Player p=players.get((spawnOffset+i)%players.size());Location origin=p.getLocation();
            long nearby=shoal.values().stream().filter(j->j.squid.getLocation().distanceSquared(origin)<20*20).count();
            long companions=players.stream().filter(other->other.getLocation().distanceSquared(origin)<20*20).count();
            int localLimit=(int)Math.min(12,LOCAL_CAP+Math.max(0,companions-1));
            if(nearby<localLimit&&wet(p.getEyeLocation()))spawn(p,boss,night);
        }
        spawnOffset=(spawnOffset+1)%players.size();
    }
    private void spawn(Player p,Squid boss,boolean night){
        var random=ThreadLocalRandom.current();Location origin=p.getLocation();
        boolean giant=night&&boss!=null&&boss.isValid()&&origin.distanceSquared(boss.getLocation())<20*20&&random.nextDouble()<.20;
        Location center=giant?boss.getLocation():origin;
        for(int attempt=0;attempt<8;attempt++){
            double angle=random.nextDouble()*Math.PI*2, radius=giant?random.nextDouble(3,8):random.nextDouble(5,12);
            Location at=center.clone().add(Math.cos(angle)*radius,random.nextDouble(-3,4),Math.sin(angle)*radius);
            at.setY(Math.max(FLOOR+2,Math.min(SEA-4,at.getY())));
            if(!world.getWorldBorder().isInside(at)||!world.isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4))continue;
            if(!wet(at)||!wet(at.clone().add(0,1,0))||!wet(at.clone().add(0,-1,0)))continue;
            Location spawn=world.getSpawnLocation();
            double distance=Math.hypot(at.getX()-spawn.getX(),at.getZ()-spawn.getZ());
            double pounds=JellyfishRules.weight(random,distance,giant);
            Squid s=world.spawn(at,Squid.class, squid->{
                squid.setPersistent(false);squid.setInvulnerable(true);
                squid.customName(Component.text(giant?"GIANT JELLYFISH":"Jellyfish",NamedTextColor.LIGHT_PURPLE));
                squid.setCustomNameVisible(true);
            });
            shoal.put(s.getUniqueId(),new Jelly(s,pounds,giant,ticks));return;
        }
    }
    void close(){
        for(Player p:Bukkit.getOnlinePlayers())detach(p);
        for(Jelly j:shoal.values())j.squid.remove();shoal.clear();
    }
}
