package me.sikeoc.teambalancer.commands;

import me.sikeoc.teambalancer.Teambalancer;
import me.sikeoc.teambalancer.TeamManager;
import org.bukkit.command.*;

public class TpTeamsCommand implements CommandExecutor {

    public enum Mode { REPEAT_ON, REPEAT_OFF, ONCE }

    private final Teambalancer plugin;
    private final TeamManager teamManager;
    private final Mode mode;

    public TpTeamsCommand(Teambalancer plugin, TeamManager teamManager, Mode mode) {
        this.plugin = plugin;
        this.teamManager = teamManager;
        this.mode = mode;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Permission checks
        switch (mode) {
            case REPEAT_ON:
                if (!sender.hasPermission("teambalancer.tpteamson")) {
                    sender.sendMessage("You do not have permission to use /tpteamson.");
                    return true;
                }
                plugin.startRepeatingTeleport();
                sender.sendMessage("Started repeating team teleports every 20 seconds.");
                break;
            case REPEAT_OFF:
                if (!sender.hasPermission("teambalancer.tpteamsoff")) {
                    sender.sendMessage("You do not have permission to use /tpteamsoff.");
                    return true;
                }
                plugin.stopRepeatingTeleport();
                sender.sendMessage("Stopped repeating team teleports.");
                break;
            case ONCE:
                if (!sender.hasPermission("teambalancer.tpteams")) {
                    sender.sendMessage("You do not have permission to use /tpteams.");
                    return true;
                }
                plugin.teleportTeamsOnce();
                sender.sendMessage("Teleported all team members in end lobby to their team spawns.");
                break;
        }
        return true;
    }
}