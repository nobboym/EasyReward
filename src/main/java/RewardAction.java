// src/main/java/RewardAction.java
public final class RewardAction {
    public final RewardActionType type;
    public final String value;

    public RewardAction(RewardActionType type, String value) {
        this.type = type;
        this.value = value;
    }

    public enum RewardActionType {
        MESSAGE,
        BROADCAST,
        TITLE,
        ACTIONBAR,
        SOUND,
        COMMAND,
        CONSOLE,
        GAMEMODE,
        EFFECT,
        MENU,
        CLOSE,
        PLAYER,
        ITEM,
        MONEY,
        EXP,
        PERMISSION,
        FIREWORK,
        PARTICLE,
        TELEPORT,
        HEAL,
        HUNGER,
        CLEAR,
        WAIT,
        RANDOM,
        CHANCE,
        IF_PERMISSION,
        UNKNOWN
    }
}
