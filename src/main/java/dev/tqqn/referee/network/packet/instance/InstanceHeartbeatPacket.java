package dev.tqqn.referee.network.packet.instance;

import dev.tqqn.referee.network.packet.Packet;
import dev.tqqn.referee.status.MatchStatus;

/**
 * @author Tqqn (tqqn.dev)
 * Created on 18/12/2026
 */
@Packet("InstanceHeartbeat")
public record InstanceHeartbeatPacket(String instanceId, String game, String variant, MatchStatus status,
                                      int players, int maxPlayers) {

    public boolean isJoinable() {
        return (status == MatchStatus.LOBBY || status == MatchStatus.LOBBY_STARTING) && players < maxPlayers;
    }
}
