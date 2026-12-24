package model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import engine.BattleContext;
import engine.EffectPresets;
import engine.EffectSystem.EffectType;

/**
 * All skills. Each constant carries its own behavior, so a new skill = a new constant
 * (no giant switch anywhere).
 */
public enum Skill {

    NOVA_BURST("Nova Burst", Category.ATTACK, 1,
            "Blasts every enemy on screen for 3/4/5x ATK and wipes enemy bullets. Lv2+ also takes 3%/5% of a boss's max health.",
            (user, level, ctx) -> {
                double damage = user.getAtk() * (2 + level);
                for (Enemy enemy : ctx.enemies()) {
                    if (enemy.isDamageable() && enemy.isActive()) {
                        double extra = 0.0;
                        if (enemy.isBoss() && level >= 2) {
                            extra = enemy.getMaxHp() * (level == 2 ? 0.03 : 0.05);
                        }
                        ctx.damageEnemy(enemy, damage + extra, enemy.getX(), enemy.getY());
                    }
                }
                ctx.clearEnemyProjectiles();
                EffectPresets.explosion(ctx.effects(), user.getX(), user.getY(), 2.0);
                ctx.effects().spawnShockwave(user.getX(), user.getY());
                ctx.shake();
            }),

    SMITE_STORM("Smite Storm", Category.ATTACK, 2,
            "Lightning strikes the 6/8/10 toughest enemies for 6x ATK each. Bosses are always picked first.",
            (user, level, ctx) -> {
                int count = 4 + 2 * level;
                List<Enemy> targets = new ArrayList<>();
                for (Enemy enemy : ctx.enemies()) {
                    if (enemy.isActive() && enemy.isDamageable() && enemy.getY() > 0) {
                        targets.add(enemy);
                    }
                }
                // bosses first, then by health (highest first)
                targets.sort(Comparator.comparing((Enemy e) -> !e.isBoss()).thenComparing(e -> -e.getHp()));
                double damage = user.getAtk() * 6.0;
                for (int i = 0; i < Math.min(count, targets.size()); i++) {
                    Enemy target = targets.get(i);
                    double delay = 0.05 * i;   // bolts come down one after another
                    ctx.effects().spawnRange(EffectType.LIGHTNING_STRIKE, target.getX(), target.getY() + 14, 0.9, 0.9,
                            0, 60, false, 1.0 / 30.0, null);
                    // the bolt is brightest around frame 23 (0.75 s)
                    ctx.schedule(0.75 + delay, () -> ctx.damageEnemy(target, damage, target.getX(), target.getY()));
                }
                ctx.shake();
            }),

    ANNIHILATION_BEAM("Annihilation Beam", Category.ATTACK, 3,
            "A giant beam shoots up from the ship for 3/4/5 s (about 7x ATK per second), wipes bullets and hits bosses. You can keep moving.",
            (user, level, ctx) -> {
                user.startBeam(2.0 + level, 36.0 + 8.0 * level);
                ctx.shake();
            }),

    OVERDRIVE("Overdrive", Category.SUPPORT, 1,
            "Fire rate x2 and +50% damage for 6/8/10 s.",
            (user, level, ctx) -> user.boostFireRate(4.0 + 2.0 * level)),

    CHRONO_FIELD("Chrono Field", Category.SUPPORT, 2,
            "Enemies and enemy bullets drop to 30% speed for 4/6/8 s (bosses to 50%).",
            (user, level, ctx) -> {
                ctx.slowEnemies(0.3, 2.0 + 2.0 * level);
                ctx.effects().spawnShockwave(user.getX(), user.getY());
            }),

    AEGIS_FIELD("Aegis Field", Category.SUPPORT, 1,
            "Blocks the next hit completely, then you stay untouchable for 3/4/5 s.",
            (user, level, ctx) -> user.activateAegis(2.0 + level)),

    REPAIR_PULSE("Repair Pulse", Category.HEAL, 1,
            "Repairs 40/60/80% of max health and gives 2 s of invulnerability. Lv3 heals your partner too.",
            (user, level, ctx) -> {
                double fraction = 0.2 + 0.2 * level;
                user.heal(user.getMaxHp() * fraction);
                user.grantInvulnerability(2.0);
                // healing orbs stream down onto the ship from above
                ctx.effects().spawnStream(EffectType.LIFE_STEAL_OWN, user.getX(), user.getY() - 110,
                        user::getX, user::getY, 28, null);
                if (level >= 3) {
                    for (PlayerShip other : ctx.players()) {
                        if (other != user && other.isActive()) {
                            other.heal(other.getMaxHp() * fraction);
                            ctx.effects().spawnStream(EffectType.LIFE_STEAL_OWN, other.getX(), other.getY() - 110,
                                    other::getX, other::getY, 28, null);
                        }
                    }
                }
            }),

    VAMPIRIC_CORE("Vampiric Core", Category.PASSIVE, 0,
            "Passive: every kill heals 1/1.5/2% of max health. Elites and bosses heal 10%.", null),

    MANA_SIPHON("Mana Siphon", Category.PASSIVE, 0,
            "Passive: +1 mana every 15/10/6 kills (an elite or boss counts as 5).", null),

    ARCANE_RESERVOIR("Arcane Reservoir", Category.PASSIVE, 0,
            "Passive: max mana +1/+2/+3 (up to 6).", null);

    /** Only used for the card colors in the skill picker. */
    public enum Category { ATTACK, SUPPORT, PASSIVE, HEAL }

    /** What the skill does when cast. */
    @FunctionalInterface
    public interface SkillAction {
        void run(PlayerShip user, int level, BattleContext ctx);
    }

    private final String displayName;
    private final Category category;
    private final int manaCost;
    private final String description;
    private final SkillAction action;

    /** Name, type, mana cost, text for the card, and the effect. */
    Skill(String displayName, Category category, int manaCost, String description, SkillAction action) {
        this.displayName = displayName;
        this.category = category;
        this.manaCost = manaCost;
        this.description = description;
        this.action = action;
    }

    /** Passives are always on, they can't be cast. */
    public boolean isPassive() {
        return action == null;
    }

    /** Runs the skill's effect for the given level. */
    public void activate(PlayerShip user, int level, BattleContext ctx) {
        if (action != null) {
            action.run(user, level, ctx);
        }
    }

    public String getDisplayName() { return displayName; }
    public Category getCategory() { return category; }
    public int getManaCost() { return manaCost; }
    public String getDescription() { return description; }

    /** One filled slot: which skill and how strong (level 1-3). */
    public static class SkillSlot {

        public static final int MAX_LEVEL = 3;

        private final Skill skill;
        private int level;

        /** Slot holding this skill at this level. */
        public SkillSlot(Skill skill, int level) {
            this.skill = skill;
            this.level = Math.max(1, Math.min(MAX_LEVEL, level));
        }

        /** Which skill. */
        public Skill getSkill() {
            return skill;
        }

        /** Current level. */
        public int getLevel() {
            return level;
        }

        /** Level 3 reached? */
        public boolean isMaxLevel() {
            return level >= MAX_LEVEL;
        }

        /** One level up (stops at the max). */
        public void upgrade() {
            level = Math.min(MAX_LEVEL, level + 1);
        }
    }
}
