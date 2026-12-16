# EasyReward command, permission and API reference

Paper · v1.3.1 · [nob_boy](https://github.com/nobboym) · [Setup](README.md) · [Latest release](https://github.com/nobboym/EasyReward/releases/latest)

[Commands](#commands) · [Permissions](#permissions) · [Integrations and API](#integrations-and-api) · [Placeholders](#placeholders)

## Commands

Run commands in game. The target must be online. Ranks use the permission strings in `rewards.yml`. Changing one of those strings also changes the grant your permissions plugin needs to supply.

### Registered commands

| Command | Aliases | Base access |
| --- | --- | --- |
| `/reward` | — | See actions |

### Actions

Use the base permission above together with the action permission where both apply.

| Usage | Action permission | Purpose |
| --- | --- | --- |
| `/reward` | `EasyReward.open` | Open your reward menu. |
| `/reward open` | `EasyReward.open` | Open your reward menu. |
| `/reward open <player>` | `EasyReward.open.others` | Open the menu for another online player. Also requires EasyReward.open. |
| `/reward reload` | `EasyReward.reload` | Reload rewards and settings. |
| `/reward reset <player>` | `EasyReward.reset` | Reset another player’s reward data. |
| `/reward streak <player>` | `EasyReward.streak` | Inspect a player’s current streak. |
| `/reward give <player> <reward>` | `EasyReward.give` | Give a rank reward without recording a claim. |
| `/reward forceclaim <player> <reward>` | `EasyReward.forceclaim` | Give a rank reward and record the claim. |

## Permissions

In [plugin.yml](src/main/resources/plugin.yml), `true` grants a node by default, `op` grants it to operators and `false` requires an explicit or inherited grant. Config entries come from the bundled reward definitions.

Replace angle-bracketed fields with the actual name or value. A literal asterisk indicates a wildcard node.

| Node or pattern | Default or source | Purpose |
| --- | --- | --- |
| `EasyReward.admin` | `op` | Declared only. Grant each command permission separately. |
| `EasyReward.reload` | `op` | Reload rewards and settings. |
| `EasyReward.open` | `true` | Open your reward menu. |
| `EasyReward.open.others` | `op` | Open the menu for another online player. Also requires EasyReward.open. |
| `EasyReward.edit` | `op` | Declared only. There is no edit subcommand. |
| `EasyReward.reset` | `op` | Reset another player’s reward data. |
| `EasyReward.streak` | `op` | Inspect a player’s current streak. |
| `EasyReward.give` | `op` | Give a rank reward without recording a claim. |
| `EasyReward.forceclaim` | `op` | Give a rank reward and record the claim. |
| `EasyReward.rank.*` | `false` | Declared only. The bundled reward rules check the RankReward nodes below. |
| `EasyReward.bypass.cooldown` | `op` | Bypass eligible reward cooldown checks. |
| `EasyReward.RankReward.Default` | Config | Permission on the bundled Default rank reward. |
| `EasyReward.RankReward.VIP` | Config | Permission on the bundled VIP rank reward. |
| `EasyReward.RankReward.MVP` | Config | Permission on the bundled MVP rank reward. |
| `EasyReward.RankReward.Supreme` | Config | Permission on the bundled Supreme rank reward. |
| `<reward.permission>` | Config | Each configured reward can require a custom permission. |

## Integrations and API

| Service | Role | Details |
| --- | --- | --- |
| `SQLite / MySQL` | Storage | Stores claims and streaks through JDBC. |

The static `RewardAPI` class lives in the unnamed Java package. A plugin in a named package cannot import it directly. Claim operations use the current reward configuration and player state.

### [`RewardAPI`](src/main/java/RewardAPI.java)

~~~java
static int getCurrentStreak(Player player);
static boolean canClaimDaily(Player player, int day);
static void claimDaily(Player player, int day, Reward reward);
static boolean canClaim(Player player, String rewardId, Reward reward);
static void claim(Player player, String rewardId, Reward reward);
static void reset(Player player);
static void openMenu(Player player);
static void giveReward(Player player, String rewardId);
static Duration getDailyCooldownRemaining(Player player);
static double getDailyCooldownDiscount(Player player);
static double getDailyDustBonus(Player player);
static int getRewardDust(Player player, int day);
static int getRewardDustExtra(Player player, int day);
static int getRewardDustTotal(Player player, int day);
static Duration getRankCooldownRemaining(Player player, String rewardId, Reward reward);
~~~

## Placeholders

Local tokens only work in the corresponding plugin templates. Their available values depend on the event or menu.

### Local template tokens

`%cooldown%`, `%cooldown_discount%`, `%easyreward_last_claim%`, `%easyreward_next_claim%`, `%easyreward_streak%`, `%last_claim%`, `%next_reward%`, `%player%`, `%player_name%`, `%rank%`, `%reward_day%`, `%reward_material%`, `%reward_name%`, `%rewarddust%`, `%rewarddust_bonus_percent%`, `%rewarddust_total%`, `%rewarddustextra%`, `%server%`, `%streak%`, `%uuid%`, `%world%`

[Back to setup](README.md) · [All plugins by nob_boy](https://github.com/nobboym)
