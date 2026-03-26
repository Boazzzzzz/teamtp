package me.sikeoc.teambalancer.commands;

import me.sikeoc.teambalancer.Teambalancer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

public class DeathBanCommand implements CommandExecutor {
    private final Teambalancer plugin;
    private final boolean enable;

    public DeathBanCommand(Teambalancer plugin, boolean enable) {
        this.plugin = plugin;
        this.enable = enable;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String perm = enable ? "teambalancer.deathbanon" : "teambalancer.deathbanoff";
        if (!sender.hasPermission(perm)) {
            sender.sendMessage("You do not have permission to use this command.");
            return true;
        }
        plugin.setDeathBanEnabled(enable);
        sender.sendMessage("Deathban has been " + (enable ? "enabled" : "disabled") + ".");
        return true;
    }
}