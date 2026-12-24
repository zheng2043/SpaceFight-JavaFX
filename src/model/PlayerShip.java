package model;

import model.Skill.SkillSlot;
import engine.Balance;
import engine.BattleContext;
import engine.EffectSystem;
import engine.EffectSystem.EffectType;
import engine.SkinLibrary;
import engine.SkinLibrary.Skin;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;

/** The ship a player flies (index 0 = P1, 1 = P2 in local co-op). */
public class PlayerShip extends GameEntity {

    private final ShipType shipType;
    private boolean twinTint = false;     // true for P2 when both players fly the same ship type
    private final int playerIndex;
    private final BattleContext ctx;
    private final Weapon weapon;

    // stats that grow after each boss
    private double atk;
    private double moveSpeed;
    private double fireInterval;
    private int defense = 0;

    private int mana = Balance.PLAYER_MAX_MANA;
    private final SkillSlot[] skillSlots = new SkillSlot[Balance.PLAYER_SKILL_SLOTS];

    // timers and flags
    private boolean inputLocked = false;
    private static final double MAX_FIRE_CARRY = 0.03;   // leftover time is capped so waiting never saves up extra shots
    private double fireCooldown = 0.0;
    private double invulnTimer = 0.0;
    private double overdriveTimer = 0.0;

    // Annihilation Beam skill
    private double beamTimer = 0.0;
    private double beamTotal = 0.0;
    private double beamTick = 0.0;
    private double beamHalfWidth = 40.0;

    // passives: kills counted toward the next free mana (Mana Siphon)
    private int siphonKills = 0;
    private double flameStrength = 0.0;   // 0 = engines idle, 1 = flying (flames fade in/out)

    // Aegis Field skill: blocks one hit, then stays untouchable for a few seconds
    private boolean aegisReady = false;
    private double aegisSeconds = 0.0;
    private double aegisTimer = 0.0;

    // cutscene look: boss transition can fade/shrink/spin the ship (visual only)
    private double transitionAlpha = 1.0;
    private double transitionScale = 1.0;
    private double transitionSpinDeg = 0.0;

    /** Creates the ship at (x, y) with the stats of its type. */
    public PlayerShip(ShipType shipType, int playerIndex, double x, double y, BattleContext ctx) {
        super(x, y, 36, 36, shipType.maxHp);
        this.shipType = shipType;
        this.playerIndex = playerIndex;
        this.ctx = ctx;
        this.weapon = shipType.createWeapon();
        this.atk = shipType.baseAtk;
        this.moveSpeed = shipType.moveSpeed;
        this.fireInterval = shipType.fireInterval;
    }

    // ------------------------------------------------------------- control

    /** Cutscenes lock the controls. */
    public void setInputLocked(boolean locked) {
        this.inputLocked = locked;
    }

    /** Co-op: hue shift for P2 when both players fly the same ship type. */
    public void setTwinTint(boolean twinTint) {
        this.twinTint = twinTint;
    }

    /** Are the controls locked? */
    public boolean isInputLocked() {
        return inputLocked;
    }

    /** Moves from a direction vector and keeps the ship inside the field. */
    public void moveByInput(double dirX, double dirY, double dt, double worldWidth, double worldHeight) {
        if (!isActive() || inputLocked) {
            return;
        }
        if (weapon.locksMovement()) {
            // a laser burst can't be dragged sideways, ship stays put
            setVx(0);
            setVy(0);
            return;
        }
        double len = Math.hypot(dirX, dirY);
        if (len > 0.0) {
            setVx((dirX / len) * getMoveSpeed());
            setVy((dirY / len) * getMoveSpeed());
            setX(getX() + getVx() * dt);
            setY(getY() + getVy() * dt);
        } else {
            setVx(0);
            setVy(0);
        }

        double halfW = getWidth() * 0.5;
        double halfH = getHeight() * 0.5;
        setX(Math.max(halfW + 12, Math.min(worldWidth - halfW - 12, getX())));
        setY(Math.max(halfH + 64, Math.min(worldHeight - halfH - 56, getY())));
    }

    /** Alive, unlocked and the weapon is ready. */
    public boolean canFire() {
        // tiny tolerance: 0.1 s minus six 1/60 s frames leaves ~1e-17, that has to count as ready
        return isActive() && !inputLocked && fireCooldown <= 1.0e-4 && weapon.isReady();
    }

    /** Fires if the cooldown allows. True when a shot went out. */
    public boolean tryFire() {
        if (!canFire()) {
            return false;
        }
        weapon.fire(this, ctx);
        // add instead of reset so the little time left from last frame isn't lost
        // so a 0.1 s interval stays 0.1 s on average, not 0.117 s (7 frames)
        fireCooldown += weapon.cooldownAfterShot(this);
        return true;
    }

    // -------------------------------------------------------------- damage

    /**
     * Applies damage after defense and starts the short grace time. An active Aegis Field eats the hit.
     * Returns true if the hit really landed (false when invulnerable, shielded or dead).
     */
    public boolean takeDamage(double rawDamage) {
        if (!isActive() || invulnTimer > 0.0) {
            return false;
        }
        if (aegisReady) {
            aegisReady = false;                  // shield used up...
            aegisTimer = aegisSeconds;           // ...and the ship stays untouchable for a while
            grantInvulnerability(aegisSeconds);
            return false;
        }
        // Defense removes flat damage, but never more than half the hit (and never below 1)
        double minDamage = rawDamage * (1.0 - Balance.MAX_DEFENSE_REDUCTION);
        double effectiveDamage = Math.max(1.0, Math.max(minDamage, rawDamage - getDefense()));
        setHp(getHp() - effectiveDamage);
        invulnTimer = Balance.PLAYER_INVULN_SECONDS;
        triggerHitFeedback(true);
        return true;
    }

    /** Co-op: stands a dead ship back up at (x, y) with a share of its health and a few safe seconds. */
    public void revive(double hpFraction, double x, double y) {
        setActive(true);
        setHp(getMaxHp() * hpFraction);
        setX(x);
        setY(y);
        setVx(0);
        setVy(0);
        resetTransitionLook();
        grantInvulnerability(2.0);
    }

    /** Adds HP (max HP is the cap). */
    public void heal(double amount) {
        if (isActive()) {
            setHp(getHp() + amount);
        }
    }

    /** Safe from hits for a few seconds. */
    public void grantInvulnerability(double seconds) {
        invulnTimer = Math.max(invulnTimer, seconds);
    }

    /** Annihilation Beam: a huge beam straight up from the ship for this many seconds (ship can still move). */
    public void startBeam(double seconds, double halfWidth) {
        beamTimer = seconds;
        beamTotal = seconds;
        beamTick = 0.0;
        beamHalfWidth = halfWidth;
    }

    /** True while the big beam is firing. */
    public boolean isBeamActive() {
        return beamTimer > 0.0;
    }

    /** Beam damage per second, relative to ATK. */
    private static final double BEAM_DPS_MULTIPLIER = 7.0;
    private static final double BEAM_TICK = 0.1;

    /** Beam: every 0.1 s hurt everything in the column above the ship and eat the bullets in it. */
    private void updateBeam(double dt) {
        if (beamTimer <= 0.0) {
            return;
        }
        beamTimer = Math.max(0.0, beamTimer - dt);
        beamTick -= dt;
        if (beamTick > 0.0) {
            return;
        }
        beamTick += BEAM_TICK;
        double damage = getAtk() * BEAM_DPS_MULTIPLIER * BEAM_TICK;
        for (Enemy enemy : ctx.enemies()) {
            if (!enemy.isActive() || !enemy.isDamageable() || enemy.getY() > getY()) {
                continue;
            }
            if (Math.abs(enemy.getX() - getX()) <= beamHalfWidth + enemy.getWidth() * 0.5) {
                ctx.damageEnemy(enemy, damage, enemy.getX(), enemy.getY());
            }
        }
        ctx.clearEnemyProjectilesIn(getX() - beamHalfWidth, 0, getX() + beamHalfWidth, getY());
    }

    /** Draws the beam and the magic circle under the ship (local coordinates: ship center is 0,0). */
    private void drawBeam(GraphicsContext gc) {
        if (beamTimer <= 0.0) {
            return;
        }
        double elapsed = beamTotal - beamTimer;
        double grow = Math.min(1.0, elapsed / 0.3);        // opens up quickly
        double fade = Math.min(1.0, beamTimer / 0.35);     // fades at the end
        double a = grow * fade;
        double w = beamHalfWidth * 2.0 * (0.85 + 0.15 * Math.sin(elapsed * 40.0));
        double top = -getY() - 20;

        // arcane-beam sprite stretched up the screen (head on the ship, body runs up), same slicing as enemy lasers
        EffectSystem fx = ctx.effects();
        double beamLength = getY() + 40;
        if (fx.hasSprite(EffectType.ARCANE_BEAM)) {
            int beamFrame = fx.frameAt(EffectType.ARCANE_BEAM, ctx.clock());
            double thickness = Math.max(0.5, beamHalfWidth * 1.8 / 30.0) * (0.92 + 0.08 * Math.sin(elapsed * 30.0));
            double headStart = (185 - 210) * thickness;
            gc.save();
            gc.setGlobalAlpha(a);
            gc.translate(0, -8);
            gc.rotate(90.0);   // sprite body runs toward -x, so +90 turns that into "up"
            fx.drawFrameSlice(gc, EffectType.ARCANE_BEAM, beamFrame, 70, 0, 115, 100,
                    -beamLength, -60 * thickness, beamLength + headStart, 100 * thickness, 1.0);
            fx.drawFrameSlice(gc, EffectType.ARCANE_BEAM, beamFrame, 185, 0, 65, 100,
                    headStart, -60 * thickness, 65 * thickness, 100 * thickness, 1.0);
            gc.restore();
        } else {
            // no sprite: a plain soft glow so the skill still shows
            gc.save();
            gc.setGlobalAlpha(0.5 * a);
            gc.setFill(Color.web("#9fd8ff"));
            gc.fillRect(-beamHalfWidth, top, beamHalfWidth * 2, -top - 6);
            gc.restore();
        }

        // magic circle on the ship: opens up (frames 0-33), loops the pillar part, then fades (62+)
        int frame;
        if (elapsed < 0.6) {
            frame = (int) (elapsed / 0.6 * 33.0);
        } else if (beamTimer > 0.5) {
            frame = 34 + (int) ((elapsed * 30.0) % 26.0);
        } else {
            frame = 62 + (int) ((0.5 - beamTimer) / 0.5 * 55.0);
        }
        ctx.effects().drawFrame(gc, EffectType.MAGIC_CIRCLE_CAST, frame, 0, 22, 0.9, 0.9, 0.0, 1.0);
    }

    /** Overdrive buff for the given seconds: fires twice as fast and hits 50% harder. */
    public void boostFireRate(double seconds) {
        overdriveTimer = Math.max(overdriveTimer, seconds);
    }

    /** Visual-only override for cutscenes (alpha 0..1, scale, rotation in degrees). */
    public void setTransitionLook(double alpha, double scale, double spinDeg) {
        this.transitionAlpha = alpha;
        this.transitionScale = scale;
        this.transitionSpinDeg = spinDeg;
    }

    /** Back to the normal look after a cutscene. */
    public void resetTransitionLook() {
        setTransitionLook(1.0, 1.0, 0.0);
    }

    /** Skill: next hit is blocked completely, then untouchable for the given seconds. */
    public void activateAegis(double invulnerableSecondsAfterBlock) {
        aegisReady = true;
        aegisSeconds = invulnerableSecondsAfterBlock;
    }

    /** True while the shield marker beside the ship shows (waiting for a hit, or still protecting). */
    public boolean hasAegisMarker() {
        return aegisReady || aegisTimer > 0.0;
    }

    /** Grace time, aegis or a cutscene. */
    public boolean isInvulnerable() {
        return invulnTimer > 0.0;
    }

    // ---------------------------------------------------------------- mana

    /** Adds mana (capped). */
    public void restoreMana(int amount) {
        mana = Math.min(getMaxMana(), mana + amount);
    }

    /** Kill callback from the world: the passives (Vampiric Core, Mana Siphon) live here. */
    public void onEnemyKilled(Enemy enemy) {
        if (!isActive()) {
            return;
        }
        boolean big = enemy.isBoss() || enemy.isElite();
        int vampiric = getSkillLevel(Skill.VAMPIRIC_CORE);
        if (vampiric > 0) {
            double percent = big ? 0.10 : 0.005 + 0.005 * vampiric;   // 1% / 1.5% / 2%
            heal(getMaxHp() * percent);
        }
        int siphon = getSkillLevel(Skill.MANA_SIPHON);
        if (siphon > 0) {
            siphonKills += big ? 5 : 1;
            int needed = siphon == 1 ? 15 : (siphon == 2 ? 10 : 6);
            if (siphonKills >= needed) {
                siphonKills -= needed;
                restoreMana(1);
            }
        }
    }

    /** Current mana. */
    public int getMana() {
        return mana;
    }

    /** Mana cap. */
    public int getMaxMana() {
        return Math.min(Balance.PLAYER_MAX_MANA_CAP, Balance.PLAYER_MAX_MANA + getSkillLevel(Skill.ARCANE_RESERVOIR));
    }

    // -------------------------------------------------------------- skills

    /** Skill slot by index. */
    public SkillSlot getSkillSlot(int index) {
        return skillSlots[index];
    }

    /** Level of a skill the ship has, 0 if it doesn't. */
    public int getSkillLevel(Skill skill) {
        for (SkillSlot slot : skillSlots) {
            if (slot != null && slot.getSkill() == skill) {
                return slot.getLevel();
            }
        }
        return 0;
    }

    /**
     * Learns a skill: upgrades it if owned, fills an empty slot, or replaces the weakest when all are full.
     */
    public void learnSkill(Skill skill) {
        for (SkillSlot slot : skillSlots) {
            if (slot != null && slot.getSkill() == skill) {
                slot.upgrade();
                return;
            }
        }
        int target = -1;
        for (int i = 0; i < skillSlots.length && target < 0; i++) {
            if (skillSlots[i] == null) {
                target = i;
            }
        }
        if (target < 0) {
            target = weakestSlotIndex();
        }
        skillSlots[target] = new SkillSlot(skill, 1);
    }

    /** True when the skill is new and all slots are taken, so the player has to pick a slot to replace. */
    public boolean needsReplacement(Skill skill) {
        if (getSkillLevel(skill) > 0) {
            return false;
        }
        for (SkillSlot slot : skillSlots) {
            if (slot == null) {
                return false;
            }
        }
        return true;
    }

    /** Puts a new skill (level 1) in the chosen slot, old one is gone. */
    public void replaceSkill(int slotIndex, Skill skill) {
        skillSlots[slotIndex] = new SkillSlot(skill, 1);
    }

    /** Slot with the lowest skill level. */
    private int weakestSlotIndex() {
        int weakest = 0;
        for (int i = 1; i < skillSlots.length; i++) {
            if (skillSlots[i].getLevel() < skillSlots[weakest].getLevel()) {
                weakest = i;
            }
        }
        return weakest;
    }

    /** Casts the skill in that slot if there's enough mana. */
    public boolean useSkill(int slotIndex) {
        if (!isActive() || inputLocked || slotIndex < 0 || slotIndex >= skillSlots.length) {
            return false;
        }
        SkillSlot slot = skillSlots[slotIndex];
        if (slot == null || slot.getSkill().isPassive() || mana < slot.getSkill().getManaCost()) {
            return false;
        }
        if (slot.getSkill() == Skill.AEGIS_FIELD && hasAegisMarker()) {
            return false;   // a shield is already up, don't waste mana
        }
        mana -= slot.getSkill().getManaCost();
        slot.getSkill().activate(this, slot.getLevel(), ctx);
        return true;
    }

    // -------------------------------------------------------------- growth

    /** Boss reward: stronger ship, full HP and mana. */
    public void applyBossReward() {
        setMaxHp(getMaxHp() * Balance.BOSS_REWARD_HP_MULTIPLIER);
        atk += Balance.BOSS_REWARD_ATK_BONUS;
        moveSpeed += Balance.BOSS_REWARD_SPEED_BONUS;
        fireInterval = Math.max(Balance.MIN_FIRE_INTERVAL, fireInterval - Balance.BOSS_REWARD_FIRE_INTERVAL_CUT);
        setHp(getMaxHp());
        mana = getMaxMana();
    }

    /** Overwrites the stats from a save file. */
    public void restoreStats(double maxHp, double hp, double atk, double moveSpeed, double fireInterval, int defense, int mana) {
        setMaxHp(maxHp);
        setHp(hp);
        this.atk = atk;
        this.moveSpeed = moveSpeed;
        this.fireInterval = fireInterval;
        this.defense = defense;
        this.mana = Math.max(0, Math.min(Balance.PLAYER_MAX_MANA_CAP, mana));
    }

    /** Shield pickup: more defense. */
    public void addDefense(int amount) {
        defense += amount;
    }

    // ------------------------------------------------------------- getters

    public ShipType getShipType() { return shipType; }
    public int getPlayerIndex() { return playerIndex; }
    /** ATK including the Overdrive bonus (+50% while it runs). */
    public double getAtk() { return overdriveTimer > 0.0 ? atk * 1.5 : atk; }
    /** ATK without temporary buffs (this is what gets saved). */
    public double getBaseAtk() { return atk; }
    public double getBaseMoveSpeed() { return moveSpeed; }
    public double getBaseFireInterval() { return fireInterval; }
    public BattleContext getContext() { return ctx; }
    public boolean isOverheated() { return weapon.isOverheated(); }

    /** Average shots per second of the current weapon (burst weapons count their pauses). */
    public double getShotsPerSecond() {
        return weapon.averageShotsPerSecond(this);
    }

    /**
     * Gun positions as offsets from the ship center, for muzzle flashes (they stay on the gun).
     * Bullets still start at the old spot: the nose of the hit box.
     */
    public double[][] getMuzzleOffsets() {
        Skin skin = skinOf(shipType);
        if (!ctx.skins().has(skin)) {
            return new double[][]{{0.0, -getHeight() * 0.5}};
        }
        return skin.muzzleOffsets();
    }

    /** Which skin goes with the ship type. */
    private static Skin skinOf(ShipType type) {
        return switch (type) {
            case STANDARD -> Skin.PLAYER_STANDARD;
            case LASER -> Skin.PLAYER_LASER;
            case ARTILLERY -> Skin.PLAYER_ARTILLERY;
        };
    }

    /** Move speed. */
    public double getMoveSpeed() {
        return moveSpeed;
    }

    /** Defense from shield pickups. */
    public int getDefense() {
        return defense;
    }

    /** Fire interval including the Overdrive buff (never below the minimum). */
    public double getEffectiveFireInterval() {
        double interval = overdriveTimer > 0.0 ? fireInterval * 0.5 : fireInterval;
        return Math.max(Balance.MIN_FIRE_INTERVAL * 0.5, interval);
    }

    // -------------------------------------------------------------- update

    @Override
    public void update(double dt) {
        if (!isActive()) {
            return;
        }
        updateFeedback(dt);
        weapon.update(dt);

        // Exhaust flames show while moving (WASD for P1, arrows for P2)
        boolean moving = !inputLocked && (Math.abs(getVx()) + Math.abs(getVy()) > 1.0);
        flameStrength += ((moving ? 1.0 : 0.0) - flameStrength) * Math.min(1.0, dt * 12.0);

        fireCooldown = Math.max(-MAX_FIRE_CARRY, fireCooldown - dt);   // can go a bit below 0: that's the carried time
        invulnTimer = Math.max(0.0, invulnTimer - dt);
        aegisTimer = Math.max(0.0, aegisTimer - dt);
        overdriveTimer = Math.max(0.0, overdriveTimer - dt);
        updateBeam(dt);
    }

    // -------------------------------------------------------------- render

    @Override
    protected void drawBody(GraphicsContext gc) {
        gc.setGlobalAlpha(transitionAlpha);
        if (transitionScale != 1.0) {
            gc.scale(transitionScale, transitionScale);
        }
        if (transitionSpinDeg != 0.0) {
            gc.rotate(transitionSpinDeg);
        }

        drawBeam(gc);
        Skin skin = skinOf(shipType);
        drawEngineFlames(gc, skin);

        SkinLibrary.Flash flash = !isFlashing() ? SkinLibrary.Flash.NONE
                : (isFlashRed() ? SkinLibrary.Flash.RED : SkinLibrary.Flash.WHITE);
        // same ship as P1: hue-shifted picture so you can tell them apart (baked, no live effect = no flicker)
        boolean pictureDrawn = ctx.skins().draw(gc, skin, flash, twinTint);
        if (!pictureDrawn) {
            drawFallbackShip(gc);
        }

        drawAuras(gc);
    }

    /**
     * Exhaust: one fireball per nozzle. The sheet points right so it's rotated up, head on the nozzle, tail trailing.
     * Standard and Laser ships burn ice blue, Artillery burns gold.
     */
    private void drawEngineFlames(GraphicsContext gc, Skin skin) {
        if (flameStrength < 0.03 || skin.flameSprite == null) {
            return;
        }
        double[][] engines = skin.engineOffsets();
        double scale = skin.flameScale * (0.6 + 0.4 * flameStrength);
        for (int i = 0; i < engines.length; i++) {
            // every nozzle starts on a different frame so the flames aren't in sync
            int frame = ctx.effects().frameAt(skin.flameSprite, ctx.clock() + i * 0.13);
            ctx.effects().drawFrame(gc, skin.flameSprite, frame, engines[i][0], engines[i][1],
                    scale, scale, -Math.PI / 2.0, flameStrength);
        }
    }

    /** Simple shapes, only if the ship picture is missing. */
    private void drawFallbackShip(GraphicsContext gc) {
        Color baseColor = switch (shipType) {
            case STANDARD -> Color.CYAN;
            case LASER -> Color.DODGERBLUE;
            case ARTILLERY -> Color.ORANGE;
        };
        Color bodyColor = flashTint(baseColor);

        drawExhaustFlame(gc);
        drawHull(gc, bodyColor);

        // cockpit
        gc.setFill(Color.WHITE);
        gc.fillRect(-4, -8, 8, 9);
        gc.setFill(Color.web("#2b3a67"));
        gc.fillRect(-2, -6, 4, 5);
    }

    /** Animated engine flame (flickers with the battle clock). */
    private void drawExhaustFlame(GraphicsContext gc) {
        double flicker = 8 + 5 * Math.sin(ctx.clock() * 45.0 + playerIndex);
        gc.setFill(Color.web("#ff9a2e", 0.9));
        gc.fillPolygon(new double[]{-6, 6, 0}, new double[]{14, 14, 14 + flicker}, 3);
        gc.setFill(Color.web("#fff3b0"));
        gc.fillPolygon(new double[]{-3, 3, 0}, new double[]{14, 14, 14 + flicker * 0.55}, 3);
    }

    /** Fallback hull polygon. */
    private void drawHull(GraphicsContext gc, Color body) {
        switch (shipType) {
            case STANDARD -> fillBeveled(gc,
                    new double[]{0, 9, 18, 8, 0, -8, -18, -9},
                    new double[]{-20, -6, 14, 10, 16, 10, 14, -6}, body);
            case LASER -> {
                fillBeveled(gc,
                        new double[]{0, 7, 18, 9, 0, -9, -18, -7},
                        new double[]{-22, -8, 10, 8, 14, 8, 10, -8}, body);
                gc.setFill(Color.WHITE);
                gc.fillRect(-14, -4, 3, 12);
                gc.fillRect(11, -4, 3, 12);
            }
            case ARTILLERY -> {
                fillBeveled(gc,
                        new double[]{-9, 9, 20, 18, 10, -10, -18, -20},
                        new double[]{-12, -12, 0, 14, 18, 18, 14, 0}, body);
                gc.setFill(body.darker());
                gc.fillRect(-4, -24, 8, 14);
                gc.setFill(Color.WHITE);
                gc.fillRect(-2, -24, 4, 3);
            }
        }
    }

    /**
     * Only Aegis Field shows anything beside the ship: a water orb while it waits for a hit, plus the electric
     * bubble while untouchable after the block. Plain defense from pickups is just a HUD number.
     */
    private void drawAuras(GraphicsContext gc) {
        if (aegisTimer > 0.0) {
            ctx.effects().drawLooping(gc, EffectType.DIVINE_SHIELD, ctx.clock(), 0, 0, 0.9, 0.9, 0.85);
        }
        if (hasAegisMarker()) {
            double bob = Math.sin(ctx.clock() * 3.0 + playerIndex) * 2.0;
            if (!ctx.effects().drawLooping(gc, EffectType.ARCANE_ORB, ctx.clock(), -28, -16 + bob, 0.3, 0.3, 0.95)) {
                gc.setStroke(Color.web("#5cc8ff", 0.6));
                gc.setLineWidth(2);
                gc.strokeOval(-24, -24, 48, 48);
            }
        }
    }
}
