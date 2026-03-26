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
    private static final String[] GROUPS = { "tropical", "plains", "snow" };

    // Round-robin index for assigning new players (resets on restart)
    private int nextGroupIndex = 0;

    // Spawn lists for each group
    private List<Location> tropicalTeamSpawns;
    private List<Location> plainsTeamSpawns;
    private List<Location> snowTeamSpawns;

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

        // Tropical (10)
        tropicalTeamSpawns = List.of(
                new Location(overworld, 596, 94, -655),
                new Location(overworld, 522, 100, -775),
                new Location(overworld, 473, 100, -882),
                new Location(overworld, 619, 88, -924),
                new Location(overworld, 746, 91, -942),
                new Location(overworld, 874, 108, -883),
                new Location(overworld, 899, 88, -769),
                new Location(overworld, 232, 97, -773),
                new Location(overworld, 332, 112, -1025),
                new Location(overworld, 348, 95, -456)
        );

        // Plains (10)
        plainsTeamSpawns = List.of(
                new Location(overworld, 385, 89, 928),
                new Location(overworld, 542, 95, 888),
                new Location(overworld, 665, 101, 841),
                new Location(overworld, 690, 102, 683),
                new Location(overworld, 496, 103, 609),
                new Location(overworld, 346, 86, 596),
                new Location(overworld, 0, 114, 736),
                new Location(overworld, -107, 81, 832),
                new Location(overworld, 37, 78, 915),
                new Location(overworld, 177, 88, 821)
        );

        // Snow (10)
        snowTeamSpawns = List.of(
                new Location(overworld, -523, 87, -266),
                new Location(overworld, -561, 96, -373),
                new Location(overworld, -681, 95, -394),
                new Location(overworld, -847, 89, -343),
                new Location(overworld, -943, 88, -207),
                new Location(overworld, -985, 83, -95),
                new Location(overworld, -987, 87, 9),
                new Location(overworld, -915, 87, 146),
                new Location(overworld, -699, 98, 229),
                new Location(overworld, -608, 130, 125)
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
                    return key.equalsIgnoreCase("group.light") || key.equalsIgnoreCase("group.dark");
                })
                .collect(Collectors.toList());
        if (!legacyNodes.isEmpty()) {
            legacyNodes.forEach(user.data()::remove);
            luckPerms.getUserManager().saveUser(user);
        }

        boolean hasTropical = hasGroup(user, "tropical");
        boolean hasPlains   = hasGroup(user, "plains");
        boolean hasSnow     = hasGroup(user, "snow");

        if (!hasTropical && !hasPlains && !hasSnow) {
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
        if (isInTeam(player, "tropical") && !tropicalTeamSpawns.isEmpty()) {
            return tropicalTeamSpawns.get(random.nextInt(tropicalTeamSpawns.size()));
        } else if (isInTeam(player, "plains") && !plainsTeamSpawns.isEmpty()) {
            return plainsTeamSpawns.get(random.nextInt(plainsTeamSpawns.size()));
        } else if (isInTeam(player, "snow") && !snowTeamSpawns.isEmpty()) {
            return snowTeamSpawns.get(random.nextInt(snowTeamSpawns.size()));
        }
        return null;
    }
}