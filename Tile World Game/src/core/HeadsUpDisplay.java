package core;

import edu.princeton.cs.algs4.StdDraw;

import java.awt.*;

public class HeadsUpDisplay {
    int validTotalMoveCount;
    int validLeftMoveCount;
    int validRightMoveCount;
    int validUpMoveCount;
    int validDownMoveCount;
    private String tileDescription = "";
    Avatar avatar;

    public HeadsUpDisplay(Avatar avatar) {
        this.avatar = avatar;
    }

    public void moveLeft() {
        validTotalMoveCount++;
        validLeftMoveCount++;
    }

    public void moveRight() {
        validTotalMoveCount++;
        validRightMoveCount++;
    }

    public void moveUp() {
        validTotalMoveCount++;
        validUpMoveCount++;
    }

    public void moveDown() {
        validTotalMoveCount++;
        validDownMoveCount++;
    }

    public void display() {
        StdDraw.setPenColor(StdDraw.WHITE);
        StringBuilder sb = new StringBuilder("In this session, you took ").append(validTotalMoveCount).
                append(" moves!!").append(" Moved up ").append(validUpMoveCount).
                append(", moved down ").append(validDownMoveCount).
                append(", moved left ").append(validLeftMoveCount).
                append(", moved right ").append(validRightMoveCount);

        // the y value are based on how many tiles created in the world vertically.
        StdDraw.textLeft(1, 47, sb.toString());
        StdDraw.textLeft(1, 46, "You hovered on tile: " + tileDescription);
        StdDraw.textLeft(1, 45, "Health: " + avatar.health);
        StdDraw.textLeft(1, 44, "Coins Collected: " + avatar.coinsCollected);
        StdDraw.show();
        StdDraw.pause(45); // have to pause for 45 milliseconds, otherwise text will flicker.
    }

    public void victory() {
        StdDraw.clear(StdDraw.BLACK);
        StdDraw.setPenColor(StdDraw.PRINCETON_ORANGE);
        StdDraw.setFont(new Font("Monospaced", Font.BOLD, 50));
        StdDraw.text(40, 28, "YOU WIN!!!");
        StdDraw.show();
        StdDraw.pause(5000);
    }

    public void gameOver() {
        StdDraw.clear(StdDraw.BLACK);
        StdDraw.setPenColor(StdDraw.WHITE);
        StdDraw.setFont(new Font("Monospaced", Font.BOLD, 50));
        StdDraw.text(42, 28, "GAME OVER :(");
        StdDraw.show();
        StdDraw.pause(5000);
    }

    public void tileHovered(String a) {
        this.tileDescription = a;
    }
}
