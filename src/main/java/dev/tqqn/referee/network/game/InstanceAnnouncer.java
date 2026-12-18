package dev.tqqn.referee.network.game;

import dev.tqqn.referee.match.Match;
import dev.tqqn.referee.network.packet.instance.InstanceHeartbeatPacket;
import dev.tqqn.referee.network.packet.instance.InstanceShutdownPacket;
import dev.tqqn.referee.network.lobby.InstanceRegistry;
import dev.tqqn.referee.network.redis.PacketClient;
import dev.tqqn.referee.status.MatchStatus;
import dev.tqqn.referee.status.StatusPublisher;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

/**
 * @author Tqqn (tqqn.dev)
 * Created on 18/12/2026
 */
public final class InstanceAnnouncer implements StatusPublisher {

    /** Lobbies drop an instance after {@link InstanceRegistry#TIMEOUT_MILLIS}; this stays well under it. */
    public static final long HEARTBEAT_TICKS = 5 * 20L;

    private final PacketClient client;
    private final String instanceId;
    private final String game;
    private @Nullable Match<?> match;
    private @Nullable BukkitTask heartbeat;

    /** {@code instanceId} must be this server's name in Velocity's config. */
    public InstanceAnnouncer(PacketClient client, String instanceId, String game) {
        this.client = client;
        this.instanceId = instanceId;
        this.game = game;
    }

    /** The server name from the SERVER_NAME environment variable (set it per server or pod), else {@code fallback}. */
    public static String instanceIdFromEnv(String fallback) {
        final String name = System.getenv("SERVER_NAME");
        return name == null || name.isBlank() ? fallback : name.trim();
    }

    public void start(Plugin plugin, Match<?> match) {
        this.match = match;
        heartbeat = Bukkit.getScheduler().runTaskTimer(plugin, () -> publish(match, match.getStatus()), 0L, HEARTBEAT_TICKS);
    }

    @Override
    public void publish(Match<?> match, MatchStatus status) {
        client.send(new InstanceHeartbeatPacket(instanceId, game, match.getSettings().variant(), status,
                Bukkit.getOnlinePlayers().size(), match.getSettings().maxPlayers()));
    }

    /** From onDisable: lobbies stop sending players here at once. */
    public void stop() {
        if (heartbeat != null) heartbeat.cancel();
        client.sendNow(new InstanceShutdownPacket(instanceId));
    }
}
