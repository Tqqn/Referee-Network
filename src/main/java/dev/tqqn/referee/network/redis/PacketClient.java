package dev.tqqn.referee.network.redis;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.tqqn.referee.network.packet.Packet;
import dev.tqqn.referee.network.packet.PacketListener;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.pubsub.RedisPubSubAdapter;
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * @author Tqqn (tqqn.dev)
 * Created on 18/12/2026
 */
public final class PacketClient {

    public static final String CHANNEL = "referee:packets";

    private final Logger logger;
    private final Gson gson;
    private final RedisClient client;
    private final StatefulRedisConnection<String, String> publisher;
    private final StatefulRedisPubSubConnection<String, String> subscriber;
    private final Map<String, Listeners<?>> listeners = new ConcurrentHashMap<>();

    private record Listeners<T>(Class<T> type, List<PacketListener<T>> all) {

        void deliver(Gson gson, JsonObject data) {
            final T packet = gson.fromJson(data, type);
            all.forEach(listener -> listener.handle(packet));
        }
    }

    private PacketClient(Logger logger, Gson gson, RedisClient client) {
        this.logger = logger;
        this.gson = gson;
        this.client = client;
        this.publisher = client.connect();
        this.subscriber = client.connectPubSub();
        subscriber.addListener(new RedisPubSubAdapter<>() {
            @Override
            public void message(String channel, String message) {
                receive(message);
            }
        });
        subscriber.sync().subscribe(CHANNEL);
    }

    /** Connects, so a wrong host or password fails here and not at the first packet. */
    public static PacketClient connect(RedisCredentials credentials, Logger logger) {
        return connect(credentials, logger, new Gson());
    }

    /** With your own Gson, e.g. one with type adapters for the fields of your packets. */
    public static PacketClient connect(RedisCredentials credentials, Logger logger, Gson gson) {
        final RedisURI.Builder uri = RedisURI.builder().withHost(credentials.host()).withPort(credentials.port());
        if (credentials.password() != null) uri.withPassword(credentials.password().toCharArray());
        final RedisClient client = RedisClient.create(uri.build());
        try {
            return new PacketClient(logger, gson, client);
        } catch (RuntimeException e) {
            client.shutdown();
            throw new IllegalStateException("Can't reach Redis at " + credentials.host() + ":" + credentials.port(), e);
        }
    }

    /** Sends to every server (this one too, if it listens). Doesn't block. */
    public void send(Object packet) {
        final JsonObject message = new JsonObject();
        message.addProperty("type", name(packet.getClass()));
        message.add("data", gson.toJsonTree(packet));
        publisher.async().publish(CHANNEL, message.toString()).exceptionally(e -> {
            logger.log(Level.WARNING, "Could not send " + packet.getClass().getSimpleName(), e);
            return null;
        });
    }

    /** Sends and waits up to a second: for onDisable, where the server stops right after. */
    public void sendNow(Object packet) {
        final JsonObject message = new JsonObject();
        message.addProperty("type", name(packet.getClass()));
        message.add("data", gson.toJsonTree(packet));
        try {
            publisher.async().publish(CHANNEL, message.toString()).get(1, TimeUnit.SECONDS);
        } catch (Exception e) {
            logger.log(Level.WARNING, "Could not send " + packet.getClass().getSimpleName(), e);
        }
    }

    @SuppressWarnings("unchecked")
    public <T> void listen(Class<T> type, PacketListener<T> listener) {
        ((Listeners<T>) listeners.computeIfAbsent(name(type), n -> new Listeners<>(type, new CopyOnWriteArrayList<>())))
                .all().add(listener);
    }

    public void close() {
        subscriber.close();
        publisher.close();
        client.shutdown();
    }

    private void receive(String message) {
        try {
            final JsonObject json = JsonParser.parseString(message).getAsJsonObject();
            final @Nullable Listeners<?> forType = listeners.get(json.get("type").getAsString());
            if (forType != null) forType.deliver(gson, json.getAsJsonObject("data"));
        } catch (RuntimeException e) {   // one bad packet or listener mustn't stop the subscription
            logger.log(Level.WARNING, "Could not handle packet " + message, e);
        }
    }

    private static String name(Class<?> type) {
        final Packet packet = type.getAnnotation(Packet.class);
        if (packet == null) throw new IllegalArgumentException(type.getName() + " has no @Packet");
        return packet.value();
    }
}
