package engine;

import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

import java.util.HashSet;
import java.util.Set;

/**
 * Remembers which keys are held and which went down this frame.
 * Uses event FILTERS so a focused button can't steal the keys.
 */
public class InputManager {

    private final Set<KeyCode> held = new HashSet<>();
    private final Set<KeyCode> pressedThisFrame = new HashSet<>();

    /** Hooks the key listeners onto the scene. */
    public void attach(Scene scene) {
        scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (held.add(e.getCode())) {
                pressedThisFrame.add(e.getCode());
            }
        });
        scene.addEventFilter(KeyEvent.KEY_RELEASED, e -> held.remove(e.getCode()));
    }

    /** Is any of these keys down? */
    public boolean isHeld(Set<KeyCode> keys) {
        for (KeyCode key : keys) {
            if (held.contains(key)) {
                return true;
            }
        }
        return false;
    }

    /** True only on the frame the key went down. */
    public boolean wasPressed(KeyCode key) {
        return pressedThisFrame.contains(key);
    }

    /** Move direction on X: -1 left, +1 right. */
    public double axisX(PlayerControls c) {
        return (isHeld(c.right()) ? 1.0 : 0.0) - (isHeld(c.left()) ? 1.0 : 0.0);
    }

    /** Move direction on Y: -1 up, +1 down. */
    public double axisY(PlayerControls c) {
        return (isHeld(c.down()) ? 1.0 : 0.0) - (isHeld(c.up()) ? 1.0 : 0.0);
    }

    /** Is this player holding the fire key? */
    public boolean isFiring(PlayerControls c) {
        return isHeld(c.fire());
    }

    /** Call once at the end of every frame. */
    public void endFrame() {
        pressedThisFrame.clear();
    }

    /** Forgets everything (screen switches, so no key stays "stuck"). */
    public void clear() {
        held.clear();
        pressedThisFrame.clear();
    }

    /** Which keys control one player. Single player accepts both WASD and arrows. */
    public static final class PlayerControls {

        private final Set<KeyCode> up;
        private final Set<KeyCode> down;
        private final Set<KeyCode> left;
        private final Set<KeyCode> right;
        private final Set<KeyCode> fire;
        private final KeyCode[] skillKeys;

        private PlayerControls(
                Set<KeyCode> up,
                Set<KeyCode> down,
                Set<KeyCode> left,
                Set<KeyCode> right,
                Set<KeyCode> fire,
                KeyCode... skillKeys
        ) {
            this.up = up;
            this.down = down;
            this.left = left;
            this.right = right;
            this.fire = fire;
            this.skillKeys = skillKeys;
        }

        /** Single player: WASD or arrows, Space/Enter to fire, 1/2/3 for skills. */
        public static PlayerControls solo() {
            return new PlayerControls(
                    Set.of(KeyCode.W, KeyCode.UP), Set.of(KeyCode.S, KeyCode.DOWN),
                    Set.of(KeyCode.A, KeyCode.LEFT), Set.of(KeyCode.D, KeyCode.RIGHT),
                    Set.of(KeyCode.SPACE, KeyCode.ENTER),
                    KeyCode.DIGIT1, KeyCode.DIGIT2, KeyCode.DIGIT3);
        }

        /** Co-op player 1: WASD + Space, skills 1/2/3. */
        public static PlayerControls player1() {
            return new PlayerControls(
                    Set.of(KeyCode.W), Set.of(KeyCode.S), Set.of(KeyCode.A), Set.of(KeyCode.D),
                    Set.of(KeyCode.SPACE),
                    KeyCode.DIGIT1, KeyCode.DIGIT2, KeyCode.DIGIT3);
        }

        /** Co-op player 2: arrows + Enter, skills , . / */
        public static PlayerControls player2() {
            return new PlayerControls(
                    Set.of(KeyCode.UP), Set.of(KeyCode.DOWN), Set.of(KeyCode.LEFT), Set.of(KeyCode.RIGHT),
                    Set.of(KeyCode.ENTER),
                    KeyCode.COMMA, KeyCode.PERIOD, KeyCode.SLASH);
        }

        public Set<KeyCode> up() { return up; }
        public Set<KeyCode> down() { return down; }
        public Set<KeyCode> left() { return left; }
        public Set<KeyCode> right() { return right; }
        public Set<KeyCode> fire() { return fire; }
        public KeyCode skillKey(int slot) { return skillKeys[slot]; }
    }
}
