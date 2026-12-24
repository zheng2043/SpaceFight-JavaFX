package model;

/** The three playable ships and their base stats (60 FPS baseline, speeds in px/s). */
public enum ShipType {
    STANDARD(
            "Standard Fighter",
            400, 20, 260, 0.22,
            true, "Standard single bullets, baseline for every stat"
    ),
    LASER(
            "Laser Interceptor",
            460, 20, 290, 0.16,
            false, "Fires piercing lightning bolts a bit faster than the standard ship, but cannot move while firing; more HP and speed"
    ),
    ARTILLERY(
            "Artillery Gunship",
            520, 20, 310, 0.22,
            false, "10 shots then 1.5s overheat, 2.0s idle resets; a shell has a 1 in 3 chance to split into 5 homing missiles (full shell damage) on hit"
    );

    public final String displayName;
    public final double maxHp;
    public final double baseAtk;
    public final double moveSpeed;
    public final double fireInterval;
    public final boolean unlockedByDefault;
    public final String description;

    ShipType(
            String displayName,
            double maxHp,
            double baseAtk,
            double moveSpeed,
            double fireInterval,
            boolean unlockedByDefault,
            String description
    ) {
        this.displayName = displayName;
        this.maxHp = maxHp;
        this.baseAtk = baseAtk;
        this.moveSpeed = moveSpeed;
        this.fireInterval = fireInterval;
        this.unlockedByDefault = unlockedByDefault;
        this.description = description;
    }

    /** Every ship gets its own fresh weapon (weapons keep state like heat). */
    public Weapon createWeapon() {
        return switch (this) {
            case STANDARD -> new StandardWeapon();
            case LASER -> new LaserWeapon();
            case ARTILLERY -> new ArtilleryWeapon();
        };
    }
}
