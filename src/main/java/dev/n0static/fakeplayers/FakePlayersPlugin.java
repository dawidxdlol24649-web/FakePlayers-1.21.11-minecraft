
package dev.n0static.fakeplayers;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;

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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public final class FakePlayersPlugin extends JavaPlugin
        implements Listener, TabCompleter {

    private static final String PREFIX = "§8[§bFakePlayers§8] §r";

    private final Map<String, NmsFakePlayer> bots = new LinkedHashMap<>();
    private final Set<String> pendingBots = new HashSet<>();
    private final Random random = new Random();

    private boolean enabled;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        enabled = getConfig().getBoolean("enabled", false);

        Objects.requireNonNull(getCommand("fakeplayers"))
                .setExecutor(this::command);

        Objects.requireNonNull(getCommand("fakeplayers"))
                .setTabCompleter(this);

        Bukkit.getPluginManager().registerEvents(this, this);
        getLogger().info("FakePlayers enabled.");
    }

    @Override
    public void onDisable() {
        despawnAll();
        pendingBots.clear();
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        if (enabled && bots.isEmpty()) {
            spawnPopulation(player);
            return;
        }

        for (NmsFakePlayer bot : bots.values()) {
            bot.showTo(player);
        }
    }

    private boolean command(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {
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
                    sender.sendMessage(
                            PREFIX + "§eA player must join to spawn bots."
                    );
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
                if (args.length >= 2
                        && !args[1].equalsIgnoreCase("all")) {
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

                    if (number < 0) {
                        throw new NumberFormatException();
                    }

                    int count = getBotCount();

                    switch (args[0].toLowerCase(Locale.ROOT)) {
                        case "set" -> count = number;
                        case "add" -> count += number;
                        case "remove" -> count -= number;
                    }

                    count = Math.max(0, Math.min(count, getMaxBots()));

                    getConfig().set("population.current-bots", count);
                    saveConfig();

                    sender.sendMessage(
                            PREFIX + "§aConfigured bots: §f" + count
                    );
                } catch (NumberFormatException exception) {
                    sender.sendMessage(PREFIX + "§cInvalid number.");
                }
            }

            case "status" -> {
                sender.sendMessage(PREFIX + "§7Enabled: "
                        + (enabled ? "§aYES" : "§cNO"));
                sender.sendMessage(PREFIX + "§7Spawned: §f" + bots.size());
                sender.sendMessage(PREFIX + "§7Loading skins: §f"
                        + pendingBots.size());
                sender.sendMessage(PREFIX + "§7Configured: §f"
                        + getBotCount());
            }

            case "list" -> sender.sendMessage(
                    PREFIX + "§7Bots: §f"
                            + (bots.isEmpty()
                            ? "none"
                            : String.join(", ", bots.keySet()))
            );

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
        List<String> names =
                getConfig().getStringList("population.names");

        int amount = Math.min(
                getBotCount(),
                Math.min(getMaxBots(), names.size())
        );

        for (int i = 0; i < amount; i++) {
            spawnBot(player, names.get(i));
        }

        player.sendMessage(PREFIX + "§eLoading bot profiles...");
    }

    private void spawnBot(Player player, String name) {
        if (!name.matches("[A-Za-z0-9_]{1,16}")) {
            player.sendMessage(PREFIX + "§cInvalid player name.");
            return;
        }

        String key = name.toLowerCase(Locale.ROOT);

        if (bots.containsKey(key) || pendingBots.contains(key)) {
            player.sendMessage(PREFIX + "§eAlready spawned or loading.");
            return;
        }

        pendingBots.add(key);
        player.sendMessage(PREFIX + "§eLoading profile: §f" + name);

        Location location = player.getLocation().clone();

        double angle = random.nextDouble() * Math.PI * 2;
        double distance = 3 + random.nextDouble() * 5;

        location.add(
                Math.cos(angle) * distance,
                0,
                Math.sin(angle) * distance
        );

        try {
            PlayerProfile baseProfile = Bukkit.createProfile(name);

            baseProfile.update().whenComplete((profile, error) -> {
                if (!isEnabled()) {
                    return;
                }

                Bukkit.getScheduler().runTask(this, () -> {
                    pendingBots.remove(key);

                    if (!isEnabled() || !player.isOnline()) {
                        return;
                    }

                    try {
                        UUID uuid = UUID.randomUUID();

                        Multimap<String, Property> propertyData =
                                LinkedHashMultimap.create();

                        if (error == null && profile != null) {
                            if (profile.getId() != null) {
                                uuid = profile.getId();
                            }

                            for (ProfileProperty property
                                    : profile.getProperties()) {

                                Property texture;

                                if (property.getSignature() != null) {
                                    texture = new Property(
                                            property.getName(),
                                            property.getValue(),
                                            property.getSignature()
                                    );
                                } else {
                                    texture = new Property(
                                            property.getName(),
                                            property.getValue()
                                    );
                                }

                                propertyData.put(
                                        property.getName(),
                                        texture
                                );
                            }
                        } else {
                            getLogger().warning(
                                    "Could not load skin for " + name
                                            + ": " + (error == null
                                            ? "unknown error"
                                            : error.getMessage())
                            );
                        }

                        PropertyMap properties =
                                new PropertyMap(propertyData);

                        GameProfile gameProfile =
                                new GameProfile(uuid, name, properties);

                        NmsFakePlayer bot =
                                new NmsFakePlayer(
                                        name,
                                        location,
                                        gameProfile
                                );

                        bots.put(key, bot);

                        for (Player viewer : Bukkit.getOnlinePlayers()) {
                            bot.showTo(viewer);
                        }

                        player.sendMessage(
                                PREFIX + "§aSpawned §f" + name
                        );

                    } catch (Exception exception) {
                        getLogger().severe(
                                "Could not spawn fake player " + name
                                        + ": " + exception.getMessage()
                        );

                        exception.printStackTrace();

                        player.sendMessage(
                                PREFIX + "§cCould not spawn " + name
                        );
                    }
                });
            });

        } catch (Exception exception) {
            pendingBots.remove(key);

            getLogger().severe(
                    "Could not request profile for " + name
                            + ": " + exception.getMessage()
            );

            exception.printStackTrace();

            player.sendMessage(
                    PREFIX + "§cProfile request failed: " + name
            );
        }
    }

    private void despawnBot(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        pendingBots.remove(key);

        NmsFakePlayer bot = bots.remove(key);

        if (bot == null) {
            return;
        }

        for (Player viewer : Bukkit.getOnlinePlayers()) {
            bot.hideFrom(viewer);
        }
    }

    private void despawnAll() {
        for (NmsFakePlayer bot : bots.values()) {
            for (Player viewer : Bukkit.getOnlinePlayers()) {
                bot.hideFrom(viewer);
            }
        }

        bots.clear();
        pendingBots.clear();
    }

    private int getBotCount() {
        return Math.max(
                0,
                getConfig().getInt("population.current-bots", 19)
        );
    }

    private int getMaxBots() {
        return Math.max(
                0,
                getConfig().getInt("population.max-bots", 19)
        );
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
            CommandSender sender,
            Command command,
            String alias,
            String[] args
    ) {
        if (!sender.hasPermission("fakeplayers.admin")) {
            return List.of();
        }

        if (args.length == 1) {
            return filter(
                    List.of(
                            "help", "on", "off", "spawn", "despawn",
                            "set", "add", "remove", "status", "list",
                            "reload"
                    ),
                    args[0]
            );
        }

        if (args.length == 2
                && args[0].equalsIgnoreCase("spawn")) {
            return filter(
                    getConfig().getStringList("population.names"),
                    args[1]
            );
        }

        if (args.length == 2
                && args[0].equalsIgnoreCase("despawn")) {
            List<String> names = new ArrayList<>(bots.keySet());
            names.add("all");
            return filter(names, args[1]);
        }

        return List.of();
    }

    private List<String> filter(
            List<String> values,
            String input
    ) {
        String prefix = input.toLowerCase(Locale.ROOT);

        return values.stream()
                .filter(value ->
                        value.toLowerCase(Locale.ROOT)
                                .startsWith(prefix)
                )
                .toList();
    }
}
