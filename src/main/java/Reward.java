// src/main/java/Reward.java
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;

public final class Reward {
    public String id;
    public RewardType type = RewardType.CUSTOM;
    public Material material = Material.STONE;
    public String name = "&fReward";
    public List<String> lore = new ArrayList<>();
    public List<String> actions = new ArrayList<>();
    public String permission = "";
    public int slot = -1;
    public int cooldownHours = 24;
    public boolean oneTime = false;
    public int amount = 1;
    public boolean glow = false;
    public Integer modelData = null;
    public String skullTexture = "";

    /** Base Dust configured for this reward (normally used by daily rewards). */
    public int dust = 0;

    /** Daily benefit supplied when the player has this rank's permission. */
    public double dailyCooldownDiscountPercent = 0;

    public double dailyDustBonusPercent = 0;
    public int benefitPriority = 0;
}
