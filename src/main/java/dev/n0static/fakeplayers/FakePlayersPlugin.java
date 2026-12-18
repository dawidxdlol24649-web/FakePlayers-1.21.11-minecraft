
package dev.n0static.fakeplayers;

import com.github.retrooper.packetevents.protocol.npc.NPC;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.nio.charset.StandardCharsets;
import java.util.*;

public final class FakePlayersPlugin extends JavaPlugin
        implements Listener, TabCompleter {

    private static final String PREFIX = "§8[§bFakePlayers§8] §r";

    private final Map<String, NPC> npcs = new LinkedHashMap<>();
    private boolean enabled;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        enabled = getConfig().getBoolean("enabled", false);

        getCommand("fakeplayers").setExecutor(this::command);
        getCommand("fakeplayers").setTabCompleter(this);

        Bukkit.getPluginManager().registerEvents(this, this);

        getLogger().info("FakePlayers enabled.");
    }

    @Override
    public void onDisable() {
        despawnAll();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            Player player = event.getPlayer();

            if (enabled && npcs.isEmpty()) {
                spawnPopulation(player);
                return;
            }

            Object channel = SpigotReflectionUtil.getChannel(player);
            if (channel == null) return;

            for (NPC npc : npcs.values()) {
                npc.spawn(channel);
            }
        }, 20L);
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
                sender.sendMessage(PREFIX + "§cFake players disabled.");
            }

            case "spawn" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(PREFIX + "§cRun this in-game.");
                    return true;
                }

                if (args.length >= 2) {
                    spawnNpc(player, args[1]);
                } else {
                    spawnPopulation(player);
                }
            }

            case "despawn" -> {
                if (args.length >= 2 && !args[1].equalsIgnoreCase("all")) {
                    despawnNpc(args[1]);
                    sender.sendMessage(PREFIX + "§aNPC removed.");
                } else {
                    despawnAll();
                    sender.sendMessage(PREFIX + "§aAll NPCs removed.");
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

                    int current = getBotCount();

                    if (args[0].equalsIgnoreCase("set")) {
                        current = number;
                    } else if (args[0].equalsIgnoreCase("add")) {
                        current += number;
                    } else {
                        current -= number;
                    }

                    current = Math.max(0,
                            Math.min(current, getMaxBots()));

                    getConfig().set("population.current-bots", current);
                    saveConfig();

                    sender.sendMessage(PREFIX + "§aBot count: §f" + current);

                } catch (NumberFormatException ex) {
                    sender.sendMessage(PREFIX + "§cInvalid number.");
                }
            }

            case "status" -> {
                sender.sendMessage(PREFIX + "§7Enabled: "
                        + (enabled ? "§aYES" : "§cNO"));
                sender.sendMessage(PREFIX + "§7Spawned: §f" + npcs.size());
                sender.sendMessage(PREFIX + "§7Configured: §f" + getBotCount());
            }

            case "list" -> {
                sender.sendMessage(PREFIX + "§7NPCs: §f"
                        + (npcs.isEmpty() ? "none" : String.join(", ", npcs.keySet())));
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

        int amount = Math.min(
                getBotCount(),
                Math.min(getMaxBots(), names.size())
        );

        for (int i = 0; i < amount; i++) {
            spawnNpc(player, names.get(i));
        }

        player.sendMessage(PREFIX + "§aSpawned NPCs: §f" + npcs.size());
    }

    private void spawnNpc(Player player, String name) {
        if (!name.matches("[A-Za-z0-9_]{1,16}")) {
            player.sendMessage(PREFIX + "§cInvalid name.");
            return;
        }

        String key = name.toLowerCase(Locale.ROOT);

        if (npcs.containsKey(key)) {
            player.sendMessage(PREFIX + "§eAlready spawned.");
            return;
        }

        UUID uuid = UUID.nameUUIDFromBytes(
                ("FakePlayers:" + key).getBytes(StandardCharsets.UTF_8)
        );

        UserProfile profile = new UserProfile(uuid, name);

        NPC npc = new NPC(
                profile,
                SpigotReflectionUtil.generateEntityId(),
                Component.text(name)
        );

        Location location = player.getLocation().clone();
        location.add(2, 0, 2);

        npc.setLocation(
                SpigotConversionUtil.fromBukkitLocation(location)
        );

        npcs.put(key, npc);

        for (Player viewer : Bukkit.getOnlinePlayers()) {
            Object channel = SpigotReflectionUtil.getChannel(viewer);

            if (channel != null) {
                npc.spawn(channel);
            }
        }

        player.sendMessage(PREFIX + "§aSpawned §f" + name);
    }

    private void despawnNpc(String name) {
        NPC npc = npcs.remove(name.toLowerCase(Locale.ROOT));

        if (npc != null) {
            npc.despawnAll();
        }
    }

    private void despawnAll() {
        for (NPC npc : npcs.values()) {
            npc.despawnAll();
        }

        npcs.clear();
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
            List<String> names = new ArrayList<>(npcs.keySet());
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
