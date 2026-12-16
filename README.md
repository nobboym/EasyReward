# EasyReward

**Paper** · Java 21 · v1.3.1 · [nob_boy](https://github.com/nobboym)

Manage daily rewards, claim cooldowns and player streaks. Players open a reward menu while staff can edit rewards and correct individual streaks.

## Using EasyReward

Run `/reward` to open the menu. Grant `EasyReward.open` to ranks that should have access.

Use `/reward reload` with `EasyReward.reload`. Grant `EasyReward.edit`, `EasyReward.reset` and `EasyReward.forceclaim` separately when staff need those actions.

## Configuration

Set claim rules under `daily` and menu options under `gui` in `config.yml`. SQLite is the default storage option. Use MySQL to share progress across lobbies.

[config.yml](src/main/resources/config.yml) · [rewards.yml](src/main/resources/rewards.yml)

See the [command and permission definitions](src/main/resources/plugin.yml) for the full list of registered commands and defaults.

## Build and install

Provide the JDBC driver for the storage mode you choose if your server does not already supply it.

1. Install JDK 21 and Gradle 8.12.
2. Run `gradle build` from the repository root.
3. Copy the JAR from `build/libs/` to the Paper `plugins/` directory and restart the server.
