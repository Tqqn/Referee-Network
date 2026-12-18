# Changelog

## [0.1.0] - 2026-12-18

First release.

### Added
- `redis.PacketClient`: packets between servers over Redis pub/sub.
  - `send(packet)` sends to every server without blocking.
  - `sendNow(packet)` waits up to a second, for `onDisable`.
  - `listen(Type.class, listener)` receives one packet type.
  - `connect(...)` fails right away on a wrong host or password. It takes your own `Gson` if your packets need type adapters.
- `redis.RedisCredentials`: host, port and password, read from a config section with `from(section)`.
- `packet.Packet`: the `@Packet("Name")` annotation that marks a class or record as a packet.
- `packet.PacketListener`: receives every packet of one type.
- `packet.instance.InstanceHeartbeatPacket`: a game server's id, game, variant, match status, player count and max players.
- `packet.instance.InstanceShutdownPacket`: a game server is stopping.
- `game.InstanceAnnouncer`: plugs into Referee's `StatusPublisher`. It sends a heartbeat every 5 seconds and on every status change, and a shutdown packet on `stop()`. `instanceIdFromEnv(fallback)` reads the server name from `SERVER_NAME`.
- `lobby.InstanceRegistry`: every live game server, dropped 15 seconds after its last heartbeat or right away on shutdown.
  - `instances(game)` lists them.
  - `bestJoinable(game)` picks the one about to start, or else the fullest, so players end up together.
- `proxy.ServerSender`: moves a player to another server through the BungeeCord plugin channel; Velocity supports it too.

### Requirements
- Paper 26.3+, Java 25, Referee 0.4.0+.
- Lettuce at runtime: `io.lettuce:lettuce-core:7.9.0.RELEASE` under `libraries` in the game's `plugin.yml`.
