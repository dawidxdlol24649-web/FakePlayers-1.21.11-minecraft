
package dev.n0static.fakeplayers;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public final class FakePlayersPlugin extends JavaPlugin
        implements Listener, TabCompleter {

    private static final String PREFIX = "§8[§bFakePlayers§8] §r";

    private final Map<String, Zombie> bots = new LinkedHashMap<>();
    private final Map<UUID, Long> fleeing = new HashMap<>();

    private NamespacedKey botKey;
    private Random random;
    private long currentTick = 0;
    private boolean enabled;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        botKey = new NamespacedKey(this, "fakeplayer_bot");
        random = new Random();
        enabled = getConfig().getBoolean("enabled", false);

        Objects.requireNonNull(getCommand("fakeplayers"))
                .setExecutor(this::command);
        Objects.requireNonNull(getCommand("fakeplayers"))
                .setTabCompleter(this);

        Bukkit.getPluginManager().registerEvents(this, this);

        Bukkit.getScheduler().runTaskTimer(this, () -> {
            currentTick += 20;

            if (!enabled) return;

            for (Zombie bot : new ArrayList<>(bots.values())) {
                if (!bot.isValid() || bot.isDead()) continue;

                if (fleeing.getOrDefault(bot.getUniqueId(), 0L)
                        > currentTick) {
                    continue;
                }

                LivingEntity target = bot.getTarget();

                if (target == null || !isValidTarget(bot, target)) {
                    bot.setTarget(findTarget(bot));
                }
            }
        }, 20L, 20L);

        getLogger().info("FakePlayers AI enabled.");
    }

    @Override
    public void onDisable() {
        despawnAll();
    }

    private boolean command(CommandSender sender, Command cmd,
                            String label, String[] args) {

        if (!sender.hasPermission("fakeplayers.admin")) {
            sender.sendMessage(PREFIX + "§cNo permission!");
            return true;
        }

        if (args.length == 0) {
            help(sender);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {

            case "help" -> help(sender);

            case "on" -> {
                enabled = true;
                saveEnabled();

                if (sender instanceof Player player) {
                    spawnPopulation(player);
                } else {
                    sender.sendMessage(PREFIX + "§eUse /fakeplayers spawn in-game.");
                }
            }

            case "off" -> {
                enabled = false;
                saveEnabled();
                despawnAll();
                sender.sendMessage(PREFIX + "§cBots disabled.");
            }

            case "spawn" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(PREFIX + "§cRun this in-game.");
                    return true;
                }

                enabled = true;
                saveEnabled();

                if (args.length >= 2) {
                    spawnBot(player, args[1]);
                } else {
                    spawnPopulation(player);
                }
            }

            case "despawn" -> {
                if (args.length >= 2 && !args[1].equalsIgnoreCase("all")) {
                    despawnBot(args[1]);
                    sender.sendMessage(PREFIX + "§aBot removed.");
                } else {
                    despawnAll();
                    sender.sendMessage(PREFIX + "§aAll bots removed.");
                }
            }

            case "set", "add", "remove" -> {
                if (args.length < 2) {
                    sender.sendMessage(PREFIX + "§cEnter a number.");
                    return true;
                }

                try {
                    int number = Integer.parseInt(args[1]);
                    if (number < 0) throw new NumberFormatException();

                    int count = getBotCount();

                    if (args[0].equalsIgnoreCase("set")) {
                        count = number;
                    } else if (args[0].equalsIgnoreCase("add")) {
                        count += number;
                    } else {
                        count -= number;
                    }

                    count = Math.max(0, Math.min(count, getMaxBots()));

                    getConfig().set("population.current-bots", count);
                    saveConfig();

                    sender.sendMessage(PREFIX + "§aConfigured bots: §f" + count);
                } catch (NumberFormatException ex) {
                    sender.sendMessage(PREFIX + "§cInvalid number.");
                }
            }

            case "status" -> {
                sender.sendMessage(PREFIX + "§7Enabled: "
                        + (enabled ? "§aYES" : "§cNO"));
                sender.sendMessage(PREFIX + "§7Spawned: §f" + bots.size());
                sender.sendMessage(PREFIX + "§7Configured: §f" + getBotCount());
            }

            case "list" -> {
                sender.sendMessage(PREFIX + "§7Bots: §f"
                        + (bots.isEmpty() ? "none" : String.join(", ", bots.keySet())));
            }

            case "reload" -> {
                reloadConfig();
                enabled = getConfig().getBoolean("enabled", false);
                sender.sendMessage(PREFIX + "§aConfig reloaded.");
            }

            default -> help(sender);
        }

        return true;
    }

    private void spawnPopulation(Player player) {
        List<String> names = getConfig().getStringList("population.names");

        int amount = Math.min(getBotCount(),
                Math.min(getMaxBots(), names.size()));

        for (int i = 0; i < amount; i++) {
            spawnBot(player, names.get(i));
        }

        player.sendMessage(PREFIX + "§aSpawned bots: §f" + bots.size());
    }

    private void spawnBot(Player player, String name) {
        if (!name.matches("[A-Za-z0-9_]{1,16}")) {
            player.sendMessage(PREFIX + "§cInvalid name.");
            return;
        }

        String key = name.toLowerCase(Locale.ROOT);

        if (bots.containsKey(key)) {
            player.sendMessage(PREFIX + "§eAlready spawned.");
            return;
        }

        Location location = player.getLocation().clone();

        double angle = random.nextDouble() * Math.PI * 2;
        double distance = 3 + random.nextDouble() * 5;

        location.add(
                Math.cos(angle) * distance,
                0,
                Math.sin(angle) * distance
        );

        Zombie bot = player.getWorld().spawn(location, Zombie.class);

        bot.setAdult();
        bot.setCustomName("§b" + name);
        bot.setCustomNameVisible(true);
        bot.setCanPickupItems(false);
        bot.setAI(true);
        bot.setAware(true);

        bot.getPersistentDataContainer().set(
                botKey, PersistentDataType.BYTE, (byte) 1
        );

        equipBot(bot);

        bots.put(key, bot);

        player.sendMessage(PREFIX + "§aSpawned §f" + name);
    }

    private void equipBot(Zombie bot) {
        EntityEquipment equipment = bot.getEquipment();
        if (equipment == null) return;

        equipment.setHelmet(new org.bukkit.inventory.ItemStack(Material.IRON_HELMET));
        equipment.setChestplate(new org.bukkit.inventory.ItemStack(Material.IRON_CHESTPLATE));
        equipment.setLeggings(new org.bukkit.inventory.ItemStack(Material.IRON_LEGGINGS));
        equipment.setBoots(new org.bukkit.inventory.ItemStack(Material.IRON_BOOTS));
        equipment.setItemInMainHand(new org.bukkit.inventory.ItemStack(Material.IRON_SWORD));

        equipment.setHelmetDropChance(0);
        equipment.setChestplateDropChance(0);
        equipment.setLeggingsDropChance(0);
        equipment.setBootsDropChance(0);
        equipment.setItemInMainHandDropChance(0);
    }

    private LivingEntity findTarget(Zombie bot) {
        List<LivingEntity> possible = new ArrayList<>();

        for (Entity entity : bot.getNearbyEntities(24, 12, 24)) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (living.equals(bot) || living.isDead()) continue;

            if (living instanceof Player || living instanceof Animals
                    || isBot(living)) {
                possible.add(living);
            }
        }

        if (possible.isEmpty()) return null;

        return possible.get(random.nextInt(possible.size()));
    }

    private boolean isValidTarget(Zombie bot, LivingEntity target) {
        if (target.isDead() || !target.isValid()) return false;
        if (!target.getWorld().equals(bot.getWorld())) return false;

        if (target instanceof Player || target instanceof Animals) {
            return true;
        }

        return isBot(target);
    }

    private boolean isBot(Entity entity) {
        return entity.getPersistentDataContainer()
                .has(botKey, PersistentDataType.BYTE);
    }

    @EventHandler
    public void onBotDamaged(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Zombie bot)) return;
        if (!isBot(bot)) return;

        if (random.nextDouble() >= 0.85) return;

        bot.setTarget(null);

        Entity attacker = null;

        if (event instanceof EntityDamageByEntityEvent damageEvent) {
            attacker = damageEvent.getDamager();
        }

        Vector direction;

        if (attacker != null) {
            direction = bot.getLocation().toVector()
                    .subtract(attacker.getLocation().toVector());
        } else {
            direction = new Vector(
                    random.nextDouble() - 0.5,
                    0,
                    random.nextDouble() - 0.5
            );
        }

        if (direction.lengthSquared() < 0.01) {
            direction = new Vector(1, 0, 0);
        }

        direction.normalize().multiply(0.8);
        direction.setY(0.25);

        bot.setVelocity(direction);
        fleeing.put(bot.getUniqueId(), currentTick + 40);
    }

    @EventHandler
    public void onBotDeath(EntityDeathEvent event) {
        if (!isBot(event.getEntity())) return;

        UUID uuid = event.getEntity().getUniqueId();

        bots.values().removeIf(bot -> bot.getUniqueId().equals(uuid));
        fleeing.remove(uuid);

        event.getDrops().clear();
        event.setDroppedExp(0);
    }

    private void despawnBot(String name) {
        Zombie bot = bots.remove(name.toLowerCase(Locale.ROOT));

        if (bot != null) {
            fleeing.remove(bot.getUniqueId());
            bot.remove();
        }
    }

    private void despawnAll() {
        for (Zombie bot : bots.values()) {
            if (bot.isValid()) bot.remove();
        }

        bots.clear();
        fleeing.clear();
    }

    private int getBotCount() {
        return Math.max(0,
                getConfig().getInt("population.current-bots", 19));
    }

    private int getMaxBots() {
        return Math.max(0,
                getConfig().getInt("population.max-bots", 19));
    }

    private void saveEnabled() {
        getConfig().set("enabled", enabled);
        saveConfig();
    }

    private void help(CommandSender sender) {
        sender.sendMessage("§8§m--------§r §bFakePlayers §8§m--------");
        sender.sendMessage("§b/fakeplayers spawn [name]");
        sender.sendMessage("§b/fakeplayers despawn [name|all]");
        sender.sendMessage("§b/fakeplayers on/off");
        sender.sendMessage("§b/fakeplayers set/add/remove <number>");
        sender.sendMessage("§b/fakeplayers status/list/reload");
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender, Command command,
            String alias, String[] args) {

        if (!sender.hasPermission("fakeplayers.admin")) {
            return List.of();
        }

        if (args.length == 1) {
            return filter(List.of(
                    "help", "on", "off", "spawn", "despawn",
                    "set", "add", "remove", "status", "list", "reload"
            ), args[0]);
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("spawn")) {
            return filter(
                    getConfig().getStringList("population.names"),
                    args[1]
            );
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("despawn")) {
            List<String> names = new ArrayList<>(bots.keySet());
            names.add("all");
            return filter(names, args[1]);
        }

        return List.of();
    }

    private List<String> filter(List<String> values, String input) {
        String prefix = input.toLowerCase(Locale.ROOT);

        return values.stream()
                .filter(value -> value.toLowerCase(Locale.ROOT).startsWith(prefix))
                .toList();
    }
}
