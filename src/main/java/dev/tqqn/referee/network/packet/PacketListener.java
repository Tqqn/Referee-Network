package dev.tqqn.referee.network.packet;

/**
 * @author Tqqn (tqqn.dev)
 * Created on 18/12/2026
 */
@FunctionalInterface
public interface PacketListener<T> {

    void handle(T packet);
}
