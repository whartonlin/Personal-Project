package core;

import tileengine.TETile;
import tileengine.Tileset;

public class Avatar {
    int x;
    int y;
    int health = 3;
    int coinsCollected = 0;
    private long invulnerableTime = 0;
    private long weaponTime = 0;
    private static final long INVULNERABLETIMEDURATION = 3000;
    private static final long WEAPONTIMEDURATION = 5000;



    public Avatar(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public void decrementHealth() {
        health--;
    }

    public void incrementHealth() {
        health++;
    }

    public void collectedCoin() {
        coinsCollected++;
    }

    public void setInvulnerable() {
        invulnerableTime = System.currentTimeMillis() + INVULNERABLETIMEDURATION;
    }

    public boolean isInvulnerable() {
        return System.currentTimeMillis() < invulnerableTime;
    }

    public void setWeapon() {
        weaponTime = System.currentTimeMillis() + WEAPONTIMEDURATION;
    }

    public boolean isWeaponized() {
        return System.currentTimeMillis() < weaponTime;
    }

    public TETile getAvatarTile() {
        if (isInvulnerable()) {
            return Tileset.IMMUNE_AVATAR;
        } else if (isWeaponized()) {
            return Tileset.WEAPON_AVATAR;
        } else {
            return Tileset.AVATAR;
        }
    }
}
