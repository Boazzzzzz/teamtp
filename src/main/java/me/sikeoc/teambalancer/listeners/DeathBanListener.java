package me.sikeoc.teambalancer.listeners;

import me.sikeoc.teambalancer.Teambalancer;
import org.bukkit.event.Listener;
import org.bukkit. event.EventHandler;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.entity.Player;
import org.bukkit. BanList;
import org.bukkit. Bukkit;
import java.util.Date;
import java.util.Calendar;

public class DeathBanListener implements Listener {
    private final Teambalancer plugin;

    public DeathBanListener(Teambalancer plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (! plugin.isDeathBanEnabled()) return;
        Player player = event.getEntity();
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, 7);
        Date expire = cal.getTime();

        Bukkit.getBanList(BanList.Type.NAME).addBan(
                player.getName(),
                "You died during deathban!  Banned for 7 days.",
                expire,
                null
        );
        player.kickPlayer("You died during deathban! Banned for 7 days.");
    }
}