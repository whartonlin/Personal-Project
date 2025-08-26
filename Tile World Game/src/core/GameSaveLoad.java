package core;

import edu.princeton.cs.algs4.In;
import edu.princeton.cs.algs4.Out;

import javax.annotation.Nullable;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * A class for save and load game history.
 */
public class GameSaveLoad {

    static final String FILE_NAME = "save.txt";

    /**
     * A class holds the history of the game.
     * <p>
     * A valid GameHistory instance MUST have a valid seed, but could have empty move-history
     * since user might quit the game without moving avatar.
     */
    public static final class GameStatus {
        private long seed;
        private List<Character> moveHistory = new ArrayList<>();

        private GameStatus(long seed, String moves) {
            this.seed = seed;
            for (char c : moves.toCharArray()) {
                moveHistory.add(c);
            }
        }

        public long getSeed() {
            return seed;
        }

        public List<Character> getMoves() {
            return moveHistory;
        }
    }

    @Nullable
    GameStatus loadGameHistory() {
        File file = new File(FILE_NAME);
        // Step 1: Check if the file exists and read the saved name
        if (file.exists()) {
            In in = new In(file);
            if (!in.hasNextLine()) { // no content in the file.
                return null;
            }
            long seed = Long.parseLong(in.readLine());
            if (in.hasNextLine()) {
                return new GameStatus(seed, in.readLine());
            }
            return new GameStatus(seed, "");
        } else {
            return null; // file does not exist
        }
    }

    void saveGameStatus(long seed, List<Character> moves) {
        try {
            File file = new File(FILE_NAME);
            file.createNewFile();
            Out out = new Out(FILE_NAME);
            out.println(seed);
            StringBuilder sb = new StringBuilder();
            for (char c : moves) {
                sb.append(c);
            }
            out.println(sb.toString());
            out.close();
        } catch (Exception e) {
            // do nothing.
        }
    }
}
