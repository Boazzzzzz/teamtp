package me.sikeoc.teambalancer.listeners;

import org.bukkit.event.Listener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.entity.Player;
import org.bukkit.ChatColor;

public class DeathMessageListener implements Listener {

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player deceased = event.getEntity();

        // Strike lightning effect at the death location (visual/sound only)
        deceased.getWorld().strikeLightningEffect(deceased.getLocation());
        // If you want real lightning (can cause damage/fire), use:
        // deceased.getWorld().strikeLightning(deceased.getLocation());

        Player killer = deceased.getKiller();

        String message;
        if (killer != null) {
            message = ChatColor.RED + deceased.getName() + " was slain by " + killer.getName();
        } else {
            message = ChatColor.RED + deceased.getName() + " died";
        }

        event.setDeathMessage(message);
    }
}