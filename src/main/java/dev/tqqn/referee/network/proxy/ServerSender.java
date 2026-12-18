package dev.tqqn.referee.network.proxy;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * @author Tqqn (tqqn.dev)
 * Created on 18/12/2026
 */
public final class ServerSender {

    public static final String CHANNEL = "BungeeCord";

    private final Plugin plugin;

    public ServerSender(Plugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL);
    }

    /** {@code server} is the target's name in Velocity's config. */
    public void send(Player player, String server) {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeUTF("Connect");
            out.writeUTF(server);
        } catch (IOException e) {
            throw new UncheckedIOException(e);   // can't happen: it writes to memory
        }
        player.sendPluginMessage(plugin, CHANNEL, bytes.toByteArray());
    }
}
