package vn.thucuoi;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Horse;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ThuCuoi extends JavaPlugin implements Listener {
    private final Map<UUID, Horse> mini = new HashMap<>(); // tren vai
    private final Map<UUID, Horse> big = new HashMap<>();  // dang cuoi

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, this::follow, 1L, 1L);
    }

    @Override
    public void onDisable() {
        mini.values().forEach(Entity::remove);
        big.values().forEach(Entity::remove);
        mini.clear();
        big.clear();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p) || args.length != 1) return false;
        switch (args[0].toLowerCase()) {
            case "goi" -> { remove(p); spawnMini(p); }
            case "cuoi" -> ride(p);
            case "cat" -> remove(p);
            default -> { return false; }
        }
        return true;
    }

    private Horse spawn(Location loc, double scale) {
        return loc.getWorld().spawn(loc, Horse.class, h -> {
            h.setColor(Horse.Color.WHITE);        // doi mau o day
            h.setStyle(Horse.Style.WHITE_DOTS);   // doi hoa van o day
            h.setAdult();
            h.setTamed(true);
            h.setPersistent(false);
            h.setInvulnerable(true);
            h.setSilent(true);
            h.getAttribute(Attribute.SCALE).setBaseValue(scale);
        });
    }

    private void spawnMini(Player p) {
        Horse h = spawn(shoulder(p), 0.22);       // kich thuoc tren vai
        h.setAI(false);
        h.setGravity(false);
        h.setCollidable(false);
                org.bukkit.scoreboard.Scoreboard board = getServer().getScoreboardManager().getMainScoreboard();
        org.bukkit.scoreboard.Team team = board.getTeam("thucuoi");
        if (team == null) team = board.registerNewTeam("thucuoi");
        team.setOption(org.bukkit.scoreboard.Team.Option.COLLISION_RULE,
                org.bukkit.scoreboard.Team.OptionStatus.NEVER);
        team.addEntity(h);
        mini.put(p.getUniqueId(), h);
    }

    private void ride(Player p) {
        if (p.isInsideVehicle()) return;
        remove(p);
        Horse h = spawn(p.getLocation(), 1.1);    // kich thuoc khi cuoi
        h.setOwner(p);
        h.getInventory().setSaddle(new ItemStack(Material.SADDLE));
        h.getAttribute(Attribute.MOVEMENT_SPEED).setBaseValue(0.3);
        h.getAttribute(Attribute.JUMP_STRENGTH).setBaseValue(0.7);
        if (h.addPassenger(p)) {
            big.put(p.getUniqueId(), h);
        } else {
            h.remove();
            spawnMini(p);
        }
    }

    private Location shoulder(Player p) {
        Location l = p.getLocation();
        double yaw = Math.toRadians(l.getYaw());
        Vector right = new Vector(-Math.cos(yaw), 0, -Math.sin(yaw)).multiply(0.35);
        l.add(right).add(0, p.isSneaking() ? 1.15 : 1.4, 0);
        l.setPitch(0);
        return l;
    }

    private void follow() {
        for (UUID id : mini.keySet().toArray(new UUID[0])) {
            Player p = getServer().getPlayer(id);
            if (p == null || p.isDead()) continue;
            Horse h = mini.get(id);
            if (!h.isValid() || h.getWorld() != p.getWorld()) {
                h.remove();
                spawnMini(p);
            } else {
                h.teleport(shoulder(p));
                h.setBodyYaw(p.getLocation().getYaw());
            }
        }
    }

    private void remove(Player p) {
        Horse m = mini.remove(p.getUniqueId());
        if (m != null) m.remove();
        Horse b = big.remove(p.getUniqueId());
        if (b != null) b.remove();
    }

    private boolean isPet(Entity e) {
        return mini.containsValue(e) || big.containsValue(e);
    }

    @EventHandler
    public void onDismount(EntityDismountEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Horse h = big.get(p.getUniqueId());
        if (h == null || !h.equals(e.getDismounted())) return;
        big.remove(p.getUniqueId());
        getServer().getScheduler().runTask(this, () -> {
            h.remove();
            if (p.isOnline() && !mini.containsKey(p.getUniqueId())
                    && !big.containsKey(p.getUniqueId())) spawnMini(p);
        });
    }

    // Ngoi (Shift) + phim F de cuoi nhanh
    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (p.isSneaking() && mini.containsKey(p.getUniqueId())) {
            e.setCancelled(true);
            ride(p);
        }
    }

    @EventHandler
    public void onDamage(EntityDamageEvent e) {
        if (isPet(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler
    public void onInteract(PlayerInteractEntityEvent e) {
        if (isPet(e.getRightClicked())) e.setCancelled(true);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Horse h && isPet(h)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) { remove(e.getEntity()); }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { remove(e.getPlayer()); }
}
