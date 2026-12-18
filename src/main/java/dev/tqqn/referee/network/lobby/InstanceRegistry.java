package dev.tqqn.referee.network.lobby;

import dev.tqqn.referee.network.packet.instance.InstanceHeartbeatPacket;
import dev.tqqn.referee.network.packet.instance.InstanceShutdownPacket;
import dev.tqqn.referee.network.redis.PacketClient;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * @author Tqqn (tqqn.dev)
 * Created on 18/12/2026
 */
public final class InstanceRegistry {

    public static final long TIMEOUT_MILLIS = 15_000;

    /** The last heartbeat of an instance, and when it came. */
    public record Instance(InstanceHeartbeatPacket info, long lastSeen) {

        boolean isAlive(long now) {
            return now - lastSeen < TIMEOUT_MILLIS;
        }
    }

    private final Map<String, Instance> instances = new ConcurrentHashMap<>();

    public InstanceRegistry(PacketClient client) {
        client.listen(InstanceHeartbeatPacket.class,
                packet -> instances.put(packet.instanceId(), new Instance(packet, System.currentTimeMillis())));
        client.listen(InstanceShutdownPacket.class, packet -> instances.remove(packet.instanceId()));
    }

    /** Every live instance of this game, sorted by name. */
    public List<Instance> instances(String game) {
        final long now = System.currentTimeMillis();
        instances.values().removeIf(instance -> !instance.isAlive(now));
        return instances.values().stream()
                .filter(instance -> instance.info().game().equals(game))
                .sorted(Comparator.comparing(instance -> instance.info().instanceId()))
                .toList();
    }

    /**
     * Where to send a player who wants to play: a joinable instance, the one about to start (or the fullest) first,
     * so players end up together instead of spread over empty servers.
     */
    public Optional<InstanceHeartbeatPacket> bestJoinable(String game) {
        return instances(game).stream()
                .map(Instance::info)
                .filter(InstanceHeartbeatPacket::isJoinable)
                .max(Comparator.comparing((InstanceHeartbeatPacket info) -> info.status().ordinal())
                        .thenComparingInt(InstanceHeartbeatPacket::players));
    }

    public Collection<Instance> all() {
        return instances.values();
    }
}
