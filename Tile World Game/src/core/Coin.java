package core;

public class Coin {
    int x;
    int y;

    public Coin(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public void pickedUp() {
        x = -1;
        y = -1;
    }
}
