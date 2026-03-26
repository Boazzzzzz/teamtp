package me.sikeoc.teambalancer;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.Node;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.stream.Collectors;

public class TeamManager {
    private final Teambalancer plugin;
    private final LuckPerms luckPerms;
    private final Random random = new Random();

    // Allowed groups
    private static final String[] GROUPS = { "africa", "europe", "america" };

    // Round-robin index for assigning new players (resets on restart)
    private int nextGroupIndex = 0;

    // Spawn lists for each group
    private List<Location> africaTeamSpawns;
    private List<Location> europeTeamSpawns;
    private List<Location> americaTeamSpawns;

    // Queue processing
    private final long intervalTicks = 10L;              // 0.5 seconds per player
    private final long delayBetweenCyclesTicks = 20L * 20; // 20 seconds between cycles
    private BukkitTask queueTask;
    private BukkitTask delayTask;
    private boolean loopActive = false;
    private final Deque<UUID> currentQueue = new ArrayDeque<>();

    public TeamManager(Teambalancer plugin) {
        this.plugin = plugin;
        this.luckPerms = LuckPermsProvider.get();
        setupSpawns();
    }

    // Spawns set from your provided coordinates
    private void setupSpawns() {
        World overworld = Bukkit.getWorld("world");
        if (overworld == null) return;

        // Africa (5)
        africaTeamSpawns = List.of(
                new Location(overworld, -87, 73, 928),
                new Location(overworld, 565, 72, 1372),
                new Location(overworld, 1401, 66, 1046),
                new Location(overworld, 723, 74, 2089),
                new Location(overworld, 366, 63, 502)
        );

        // Europe (5)
        europeTeamSpawns = List.of(
                new Location(overworld, 875, 75, -619),
                new Location(overworld, 1075, 67, -1044),
                new Location(overworld, 931, 76, -1317),
                new Location(overworld, 1797, 67, -798),
                new Location(overworld, 1939, 65, -2017)
        );

        // America (5)
        americaTeamSpawns = List.of(
                new Location(overworld, -1976, 73, -1090),
                new Location(overworld, -1338, 72, -1210),
                new Location(overworld, -1190, 74, -374),
                new Location(overworld, -784, 71, -820),
                new Location(overworld, -386, 67, -242)
        );
    }

    // Ensure player is in one of the allowed groups and remove legacy groups
    public void ensurePlayerAssigned(Player player) {
        User user = luckPerms.getUserManager().getUser(player.getUniqueId());
        if (user == null) return;

        // Remove legacy groups
        var legacyNodes = user.getNodes().stream()
                .filter(n -> {
                    String key = n.getKey();
                    return key.equalsIgnoreCase("group.light") || key.equalsIgnoreCase("group.dark")
                        || key.equalsIgnoreCase("group.tropical") || key.equalsIgnoreCase("group.plains")
                        || key.equalsIgnoreCase("group.snow");
                })
                .collect(Collectors.toList());
        if (!legacyNodes.isEmpty()) {
            legacyNodes.forEach(user.data()::remove);
            luckPerms.getUserManager().saveUser(user);
        }

        boolean hasAfrica  = hasGroup(user, "africa");
        boolean hasEurope  = hasGroup(user, "europe");
        boolean hasAmerica = hasGroup(user, "america");

        if (!hasAfrica && !hasEurope && !hasAmerica) {
            String groupToAssign = GROUPS[nextGroupIndex];
            nextGroupIndex = (nextGroupIndex + 1) % GROUPS.length;

            Node node = Node.builder("group." + groupToAssign).build();
            user.data().add(node);
            luckPerms.getUserManager().saveUser(user);
        }
    }

    private boolean hasGroup(User user, String group) {
        return user.getNodes().stream().anyMatch(n -> n.getKey().equalsIgnoreCase("group." + group));
    }

    public boolean isInTeam(Player player, String team) {
        User user = luckPerms.getUserManager().getUser(player.getUniqueId());
        if (user == null) return false;
        return hasGroup(user, team);
    }

    // Single pass: queue teleports at 0.5s intervals once
    public void startQueueOnce() {
        // If a queue is already running, avoid overlapping runs
        if (queueTask != null) return;

        fillQueueWithEndPlayers();

        // If empty queue, and loop is active, schedule the next cycle instead of stopping
        if (currentQueue.isEmpty()) {
            if (loopActive) {
                scheduleNextCycle();
            }
            return;
        }

        queueTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            // If queue drained, finish the cycle and schedule next if loop active
            if (currentQueue.isEmpty()) {
                stopCurrentQueueTask();
                if (loopActive) {
                    scheduleNextCycle();
                }
                return;
            }

            // Process one player from queue
            UUID id = currentQueue.pollFirst();
            if (id == null) return;
            Player p = Bukkit.getPlayer(id);
            if (p == null) return;

            World end = Bukkit.getWorld("world_the_end");
            if (end == null || !end.equals(p.getWorld())) return;

            Location dest = pickDestinationForPlayer(p);
            if (dest == null) return;

            p.getScheduler().run(plugin, task -> p.teleportAsync(dest), null);
        }, 0L, intervalTicks);
    }

    // Loop mode: keeps cycling forever until stopped
    public void startQueueLoop() {
        if (loopActive) return;
        loopActive = true;

        // If nothing is running, start immediately
        if (queueTask == null && delayTask == null) {
            startQueueOnce();
            // If the first snapshot was empty, ensure we schedule future snapshots
            if (queueTask == null && delayTask == null) {
                scheduleNextCycle();
            }
        }
    }

    public void stopQueueLoop() {
        loopActive = false;
        stopCurrentQueueTask();
        if (delayTask != null) {
            delayTask.cancel();
            delayTask = null;
        }
        currentQueue.clear();
    }

    // Helpers
    private void fillQueueWithEndPlayers() {
        currentQueue.clear();
        World end = Bukkit.getWorld("world_the_end");
        if (end == null) return;
        for (Player p : end.getPlayers()) {
            currentQueue.addLast(p.getUniqueId());
        }
    }

    private void stopCurrentQueueTask() {
        if (queueTask != null) {
            queueTask.cancel();
            queueTask = null;
        }
    }

    private void scheduleNextCycle() {
        if (delayTask != null) return;
        delayTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            delayTask = null;
            if (!loopActive) return;
            startQueueOnce();
            // If snapshot was empty again, keep scheduling next cycle
            if (queueTask == null && loopActive) {
                scheduleNextCycle();
            }
        }, delayBetweenCyclesTicks);
    }

    private Location pickDestinationForPlayer(Player player) {
        if (isInTeam(player, "africa") && !africaTeamSpawns.isEmpty()) {
            return africaTeamSpawns.get(random.nextInt(africaTeamSpawns.size()));
        } else if (isInTeam(player, "europe") && !europeTeamSpawns.isEmpty()) {
            return europeTeamSpawns.get(random.nextInt(europeTeamSpawns.size()));
        } else if (isInTeam(player, "america") && !americaTeamSpawns.isEmpty()) {
            return americaTeamSpawns.get(random.nextInt(americaTeamSpawns.size()));
        }
        return null;
    }
}