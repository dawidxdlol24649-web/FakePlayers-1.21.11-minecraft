
package dev.n0static.fakeplayers;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

public final class FakePlayersPlugin extends JavaPlugin {

    private boolean populationEnabled;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        populationEnabled = getConfig().getBoolean("enabled", false);

        if (getCommand("fakeplayers") != null) {
            getCommand("fakeplayers").setExecutor(this::handleCommand);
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
            sender.sendMessage("§cNo permission!");
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage("§e/fakeplayers <on|off|status|reload>");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "on" -> {
                populationEnabled = true;
                getConfig().set("enabled", true);
                saveConfig();
                sender.sendMessage("§aFakePlayers enabled!");
            }

            case "off" -> {
                populationEnabled = false;
                getConfig().set("enabled", false);
                saveConfig();
                sender.sendMessage("§cFakePlayers disabled!");
            }

            case "status" ->
                    sender.sendMessage("§eFakePlayers: "
                            + (populationEnabled ? "§aON" : "§cOFF"));

            case "reload" -> {
                reloadConfig();
                populationEnabled = getConfig().getBoolean("enabled", false);
                sender.sendMessage("§aConfig reloaded!");
            }

            default ->
                    sender.sendMessage("§e/fakeplayers <on|off|status|reload>");
        }

        return true;
    }
}
