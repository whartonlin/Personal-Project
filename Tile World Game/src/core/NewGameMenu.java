package core;

import edu.princeton.cs.algs4.StdDraw;

import java.awt.*;


public class NewGameMenu {
    public static long showMenuAndGetSeed() {
        refresh();
        StringBuilder seedBuilder = new StringBuilder();
        char c;
        while (true) {
            while (StdDraw.hasNextKeyTyped()) {
                c = StdDraw.nextKeyTyped();
                c = Character.toLowerCase(c);

                if (Character.isDigit(c)) {
                    seedBuilder.append(c);
                    refresh();
                    StdDraw.setPenColor(StdDraw.YELLOW);
                    StdDraw.setFont(new Font("Monospaced", Font.PLAIN, 24));
                    StdDraw.text(0.5, 0.3, seedBuilder.toString());
                    StdDraw.show();
                } else if ((c == 's' && !seedBuilder.isEmpty())) {
                    return Long.parseLong(seedBuilder.toString());
                }
            }
        }
    }

    private static void refresh() {
        StdDraw.clear(StdDraw.BLACK);
        StdDraw.setPenColor(StdDraw.WHITE);
        StdDraw.setFont(new Font("Monospaced", Font.BOLD, 36));
        StdDraw.text(0.5, 0.8, "CS61B: BYOW");
        StdDraw.setFont(new Font("Monospaced", Font.PLAIN, 24));
        StdDraw.text(0.5, 0.5, "Enter seed followed by S");
        StdDraw.show();
    }
}
