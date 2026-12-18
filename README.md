# Referee Network

An addon for [Referee](https://github.com/Tqqn/Referee) that connects your game servers and lobbies. Game servers announce themselves over Redis; lobbies keep a live list of them and send players to the right one through the proxy.

- **Packets** over Redis pub/sub: mark a record with `@Packet("Name")`, `send` it on one server, `listen` for it on the others.
- **Instance announcing** (game side): a heartbeat every 5 seconds and on every status change, with the match status, player count and max players. A shutdown packet when the server stops.
- **Instance registry** (lobby side): every live game server, dropped when its heartbeat stops. `bestJoinable(game)` picks where to send a player: the server about to start or the fullest one first, so players end up together.
- **Sending players** between servers with the BungeeCord plugin channel (Velocity speaks it too).

Requires Paper 26.3+, Java 25, Referee 0.4.0+ and a Redis server.

## Install (JitPack)

```xml
<repository>
    <id>jitpack.io</id>
    <url>https://jitpack.io</url>
</repository>

<dependency>
    <groupId>com.github.Tqqn</groupId>
    <artifactId>Referee-Network</artifactId>
    <version>0.1.0</version>
</dependency>
```

Shade it into your plugin together with Referee, and relocate `dev.tqqn.referee` (that covers both) into your own package.

Referee Network doesn't bundle the Redis client. Let Paper download it by listing it in your `plugin.yml`:

```yaml
libraries:
  - io.lettuce:lettuce-core:7.9.0.RELEASE
```

## Connecting

```java
RedisCredentials credentials = RedisCredentials.from(getConfig().getConfigurationSection("redis"));
PacketClient packets = PacketClient.connect(credentials, getLogger());   // fails right away on a wrong host or password
```

```yaml
redis:
  host: "redis"
  port: 6379
  password: ""   # empty = no password
```

`RedisCredentials.from` returns null when there's no host, so you can run without the network in development. Close the client in `onDisable` with `packets.close()`.

## Game server: announce the instance

Return an `InstanceAnnouncer` from your match's `statusPublisher()`, so status changes go out right away, and start its heartbeat once the match exists:

```java
public final class SpleefMatch extends SoloMatch<MatchPlayer> {

    private final InstanceAnnouncer announcer;

    public SpleefMatch(JavaPlugin plugin, PaperCommandManager commands, PacketClient packets) {
        super(plugin, commands, MatchSettings.fromEnv(new MatchSettings(2, 1, 8, "CLASSIC")));
        this.announcer = new InstanceAnnouncer(packets, InstanceAnnouncer.instanceIdFromEnv("spleef-1"), "spleef");
    }

    @Override
    protected StatusPublisher statusPublisher() {
        return announcer;
    }

    public InstanceAnnouncer getAnnouncer() {
        return announcer;
    }
}
```

```java
// onEnable, after creating the match
match.getAnnouncer().start(this, match);

// onDisable, before packets.close()
match.getAnnouncer().stop();
```

The instance id must be the server's name in your proxy config: that's where lobbies send players. `instanceIdFromEnv` reads it from the `SERVER_NAME` environment variable, so every server or pod can set its own.

## Lobby server: find a game and send players

```java
InstanceRegistry registry = new InstanceRegistry(packets);
ServerSender sender = new ServerSender(this);

// a "Play" item or NPC
registry.bestJoinable("spleef").ifPresentOrElse(
        instance -> sender.send(player, instance.instanceId()),
        () -> player.sendMessage("No game is open right now, try again in a moment."));

// a server list
for (InstanceRegistry.Instance instance : registry.instances("spleef")) {
    InstanceHeartbeatPacket info = instance.info();
    // info.instanceId(), info.status(), info.players() + "/" + info.maxPlayers(), info.isJoinable()
}
```

The registry is thread-safe and always up to date; read it whenever you need it, there's nothing to refresh. Two lobbies can pick the same last free slot at the same moment: the game server refuses the extra player at login, as Referee does for any full match.

## Your own packets

```java
@Packet("PartyInvite")
public record PartyInvitePacket(UUID from, UUID to) {
}
```

```java
packets.send(new PartyInvitePacket(leader, friend));

packets.listen(PartyInvitePacket.class, packet ->
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player invited = Bukkit.getPlayer(packet.to());
            if (invited != null) invited.sendMessage("You got a party invite!");
        }));
```

- Packets go to every server, the sender included. A server only receives the types it listens to.
- The name in `@Packet` goes over the wire: keep it the same on every server and never reuse it for another packet.
- Fields are converted with Gson. Records, strings, numbers, enums, UUIDs and lists work out of the box; for anything else pass your own `Gson` to `PacketClient.connect`.
- Listeners run on a Redis thread. Hop to the main thread before touching Bukkit, as above.

## Packages

| Package | What's in it |
|---|---|
| `redis` | `PacketClient`, `RedisCredentials`: the connection |
| `packet` | `@Packet`, `PacketListener` |
| `packet.instance` | `InstanceHeartbeatPacket`, `InstanceShutdownPacket` |
| `game` | `InstanceAnnouncer`, for game servers |
| `lobby` | `InstanceRegistry`, for lobby servers |
| `proxy` | `ServerSender`, for both |

## Proxy setup

Velocity needs `bungee-plugin-message-channel = true` in `velocity.toml` (the default) for `ServerSender` to work, and every game server listed under `[servers]` with the same name it announces.

## License

See [LICENSE](LICENSE).