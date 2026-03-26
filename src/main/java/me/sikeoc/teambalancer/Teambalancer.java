package me.sikeoc.teambalancer;

import org.bukkit.plugin.java.JavaPlugin;
import me.sikeoc.teambalancer.listeners.PlayerListener;
import me.sikeoc.teambalancer.listeners.DeathMessageListener;
import me.sikeoc.teambalancer.listeners.DeathBanListener;
import me.sikeoc.teambalancer.commands.TpTeamsCommand;
import me.sikeoc.teambalancer.commands.DeathBanCommand;

public class Teambalancer extends JavaPlugin {

    private TeamManager teamManager;
    private boolean deathBanEnabled = false;
    private boolean repeatEnabled = false;

    @Override
    public void onEnable() {
        teamManager = new TeamManager(this);
        getServer().getPluginManager().registerEvents(new PlayerListener(this, teamManager), this);
        getServer().getPluginManager().registerEvents(new DeathMessageListener(), this);
        getServer().getPluginManager().registerEvents(new DeathBanListener(this), this);
        getCommand("tpteamson").setExecutor(new TpTeamsCommand(this, teamManager, TpTeamsCommand.Mode.REPEAT_ON));
        getCommand("tpteamsoff").setExecutor(new TpTeamsCommand(this, teamManager, TpTeamsCommand.Mode.REPEAT_OFF));
        getCommand("tpteams").setExecutor(new TpTeamsCommand(this, teamManager, TpTeamsCommand.Mode.ONCE));
        getCommand("deathbanon").setExecutor(new DeathBanCommand(this, true));
        getCommand("deathbanoff").setExecutor(new DeathBanCommand(this, false));

        getLogger().info("Teambalancer initialized with groups: africa, europe, america");
    }

    @Override
    public void onDisable() {
        stopRepeatingTeleport();
    }

    public TeamManager getTeamManager() {
        return teamManager;
    }

    // Start loop: queue teleports at 0.5s intervals, then wait 20s, repeat
    public void startRepeatingTeleport() {
        if (repeatEnabled) return;
        repeatEnabled = true;
        teamManager.startQueueLoop();
    }

    public void stopRepeatingTeleport() {
        if (!repeatEnabled) return;
        repeatEnabled = false;
        teamManager.stopQueueLoop();
    }

    // Single pass: queue teleports at 0.5s intervals once
    public void teleportTeamsOnce() {
        teamManager.startQueueOnce();
    }

    public boolean isDeathBanEnabled() {
        return deathBanEnabled;
    }

    public void setDeathBanEnabled(boolean enabled) {
        this.deathBanEnabled = enabled;
    }
}