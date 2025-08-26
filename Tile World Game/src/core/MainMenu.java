package core;

import edu.princeton.cs.algs4.StdDraw;

import java.awt.*;


public class MainMenu {

    public static void showMainMenu() {
        // This will reset to default canvas size.
        // Need to call this in case we get back from `Game Over` or `Win` state.
        StdDraw.setCanvasSize();
        StdDraw.clear(StdDraw.BLACK);
        StdDraw.setPenColor(StdDraw.WHITE);
        StdDraw.setFont(new Font("Monospaced", Font.BOLD, 36));
        StdDraw.text(0.5, 0.8, "CS61B: BYOW");
        StdDraw.setFont(new Font("Monospaced", Font.PLAIN, 24));
        StdDraw.text(0.5, 0.6, "(N) New Game");
        StdDraw.text(0.5, 0.5, "(L) Load Game");
        StdDraw.text(0.5, 0.4, "(Q) Quit Game");
        StdDraw.show();
    }
}
