# EasyReward

**Minecraft Paper plugin** · Java 21 · v1.3.1 · [nob_boy](https://github.com/nobboym)

[Download the latest JAR](https://github.com/nobboym/EasyReward/releases/latest) · [Commands, permissions and API](REFERENCE.md) · [All plugins](https://github.com/nobboym)

**Daily login rewards, rank rewards and streaks.** Players open a menu to claim daily and rank rewards. Staff can inspect streaks, grant rewards and reset player progress.

## Using EasyReward

Run `/reward` to open the menu. Grant `EasyReward.open` to ranks that should have access.

Use `/reward reload` with `EasyReward.reload`. Run `/reward streak <player>` to inspect a streak. The `give` action grants a reward, while `forceclaim` also records the claim. Grant each staff permission separately.

## Configuration

Set claim rules under `daily` and menu options under `gui` in `config.yml`. SQLite is the default storage option. Use MySQL to share progress across lobbies.

[config.yml](src/main/resources/config.yml) · [rewards.yml](src/main/resources/rewards.yml)

## Build and install

Provide the JDBC driver for the storage mode you choose if your server does not already supply it.

1. Install JDK 21 and Gradle 8.12.
2. Run `gradle build` from the repository root.
3. Copy the JAR from `build/libs/` to the Paper `plugins/` directory and restart the server.
