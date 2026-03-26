package me.sikeoc.teambalancer.listeners;

import me.sikeoc.teambalancer.Teambalancer;
import me.sikeoc.teambalancer.TeamManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerJoinEvent;

public class PlayerListener implements Listener {
    private final Teambalancer plugin;
    private final TeamManager teamManager;

    public PlayerListener(Teambalancer plugin, TeamManager teamManager) {
        this.plugin = plugin;
        this.teamManager = teamManager;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        boolean firstJoin = !player.hasPlayedBefore();
        if (firstJoin) {
            teleportToLobby(player);
        }

        // Assign team (cycle-based)
        teamManager.ensurePlayerAssigned(player);
    }

    private void teleportToLobby(Player player) {
        World end = Bukkit.getWorld("world_the_end");
        if (end == null) return;
        Location lobby = new Location(end, 0, 67, 0);
        player.getScheduler().run(plugin, task -> player.teleportAsync(lobby), null);
    }
}