
package dev.n0static.fakeplayers;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class FakePlayersPlugin extends JavaPlugin implements TabCompleter {

    private boolean populationEnabled;
    private static final String PREFIX = "§8[§bFakePlayers§8] §r";

    @Override
    public void onEnable() {
        saveDefaultConfig();
        populationEnabled = getConfig().getBoolean("enabled", false);

        if (getCommand("fakeplayers") != null) {
            getCommand("fakeplayers").setExecutor(this::handleCommand);
            getCommand("fakeplayers").setTabCompleter(this);
        }

        getLogger().info("FakePlayers enabled!");
    }

    @Override
    public void onDisable() {
        getConfig().set("enabled", populationEnabled);
        saveConfig();
    }

    private boolean handleCommand(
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
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "help" -> sendHelp(sender);

            case "on" -> {
                populationEnabled = true;
                saveEnabled();
                sender.sendMessage(PREFIX + "§aFakePlayers enabled!");
            }

            case "off" -> {
                populationEnabled = false;
                saveEnabled();
                sender.sendMessage(PREFIX + "§cFakePlayers disabled!");
            }

            case "set" -> {
                Integer amount = parseAmount(sender, args);
                if (amount != null) {
                    if (amount > getMaxBots()) {
                        sender.sendMessage(PREFIX + "§cMaximum: " + getMaxBots());
                        return true;
                    }
                    setBotCount(amount);
                    sender.sendMessage(PREFIX + "§aBot count set to §f" + amount);
                }
            }

            case "add" -> {
                Integer amount = parseAmount(sender, args);
                if (amount != null) {
                    int current = getBotCount();
                    int updated = Math.min(getMaxBots(), current + amount);
                    setBotCount(updated);
                    sender.sendMessage(PREFIX + "§aBot count: §f" + updated);
                }
            }

            case "remove" -> {
                Integer amount = parseAmount(sender, args);
                if (amount != null) {
                    int updated = Math.max(0, getBotCount() - amount);
                    setBotCount(updated);
                    sender.sendMessage(PREFIX + "§aBot count: §f" + updated);
                }
            }

            case "status" -> {
                sender.sendMessage(PREFIX + "§7Enabled: "
                        + (populationEnabled ? "§aON" : "§cOFF"));
                sender.sendMessage(PREFIX + "§7Configured bots: §f"
                        + getBotCount() + "§7/§f" + getMaxBots());
            }

            case "list" -> {
                List<String> names = getConfig().getStringList("population.names");
                sender.sendMessage(PREFIX + "§7NPC names:");
                sender.sendMessage("§f" + String.join("§7, §f", names));
            }

            case "spawn", "despawn" ->
                    sender.sendMessage(PREFIX
                            + "§eNPC system is not implemented yet!");

            case "reload" -> {
                reloadConfig();
                populationEnabled = getConfig().getBoolean("enabled", false);
                sender.sendMessage(PREFIX + "§aConfig reloaded!");
            }

            default -> sendHelp(sender);
        }

        return true;
    }

    private Integer parseAmount(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(PREFIX + "§cUsage: /fakeplayers "
                    + args[0] + " <number>");
            return null;
        }

        try {
            int amount = Integer.parseInt(args[1]);

            if (amount < 0) {
                sender.sendMessage(PREFIX + "§cNumber cannot be negative!");
                return null;
            }

            return amount;
        } catch (NumberFormatException exception) {
            sender.sendMessage(PREFIX + "§cEnter a valid number!");
            return null;
        }
    }

    private int getBotCount() {
        return Math.max(0,
                getConfig().getInt("population.current-bots", 0));
    }

    private int getMaxBots() {
        return Math.max(0,
                getConfig().getInt("population.max-bots", 19));
    }

    private void setBotCount(int amount) {
        getConfig().set("population.current-bots", amount);
        saveConfig();
    }

    private void saveEnabled() {
        getConfig().set("enabled", populationEnabled);
        saveConfig();
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage("§8§m--------§r §bFakePlayers §7Commands §8§m--------");
        sender.sendMessage("§b/fakeplayers help §7- show commands");
        sender.sendMessage("§b/fakeplayers on §7- enable system");
        sender.sendMessage("§b/fakeplayers off §7- disable system");
        sender.sendMessage("§b/fakeplayers set <number> §7- set bot count");
        sender.sendMessage("§b/fakeplayers add <number> §7- add bots");
        sender.sendMessage("§b/fakeplayers remove <number> §7- remove bots");
        sender.sendMessage("§b/fakeplayers status §7- show status");
        sender.sendMessage("§b/fakeplayers list §7- list NPC names");
        sender.sendMessage("§b/fakeplayers spawn <name> §7- spawn NPC (planned)");
        sender.sendMessage("§b/fakeplayers despawn <name> §7- despawn NPC (planned)");
        sender.sendMessage("§b/fakeplayers reload §7- reload config");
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
            return filter(List.of(
                    "help", "on", "off", "set", "add",
                    "remove", "status", "list",
                    "spawn", "despawn", "reload"
            ), args[0]);
        }

        if (args.length == 2 &&
                List.of("set", "add", "remove").contains(
                        args[0].toLowerCase(Locale.ROOT))) {
            return filter(List.of("1", "5", "10", "19"), args[1]);
        }

        if (args.length == 2 &&
                List.of("spawn", "despawn").contains(
                        args[0].toLowerCase(Locale.ROOT))) {
            return filter(
                    getConfig().getStringList("population.names"),
                    args[1]
            );
        }

        return List.of();
    }

    private List<String> filter(List<String> options, String input) {
        String prefix = input.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();

        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                matches.add(option);
            }
        }

        return matches;
    }
}
