package core;

public class Food {
    int x;
    int y;

    public Food(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public void pickedUp() {
        x = -1;
        y = -1;
    }
}
