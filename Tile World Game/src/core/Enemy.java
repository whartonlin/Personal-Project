package core;

public class Enemy {
    int x;
    int y;
    boolean alive = true;

    public Enemy(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public void killed() {
        alive = false;
        x = -1;
        y = -1;
    }
}
