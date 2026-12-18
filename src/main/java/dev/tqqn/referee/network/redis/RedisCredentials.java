package dev.tqqn.referee.network.redis;

import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.Nullable;

/**
 * @author Tqqn (tqqn.dev)
 * Created on 18/12/2026
 */
public record RedisCredentials(String host, int port, @Nullable String password) {

    /** Null when the section is missing or has no host: the plugin then runs without the network. */
    public static @Nullable RedisCredentials from(@Nullable ConfigurationSection section) {
        if (section == null || section.getString("host", "").isBlank()) return null;
        final String password = section.getString("password", "");
        return new RedisCredentials(section.getString("host"), section.getInt("port", 6379),
                password.isBlank() ? null : password);
    }
}
