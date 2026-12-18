package dev.tqqn.referee.network.packet.instance;

import dev.tqqn.referee.network.packet.Packet;

/**
 * @author Tqqn (tqqn.dev)
 * Created on 18/12/2026
 */
@Packet("InstanceShutdown")
public record InstanceShutdownPacket(String instanceId) {
}
