package core;

import tileengine.TETile;

/**
 * A world for the game.
 *
 * <p>This class holds the main content of the world - TETile[][]
 */
public class World {

    private TETile[][] map;

    World(TETile[][] map) {
        this.map = map;
    }

    TETile[][] getWorldMap() {
        return map;
    }
}
