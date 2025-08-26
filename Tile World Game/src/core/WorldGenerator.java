package core;

import tileengine.TETile;
import tileengine.Tileset;
import utils.RandomUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A class used to generate world.
 */
public class WorldGenerator {

    public static final int WIDTH = 80;
    public static final int HEIGHT = 45;

    // Minimum/Maximum number of rooms we plan to generate in the world
    private static final int MIN_ROOM_NUM = 14;
    private static final int MAX_ROOM_NUM = 25;
    // Minimum/maximum edge length of the room (room is always rectangular).
    private static final int MIN_ROOM_EDGE_LEN = 5;
    private static final int MAX_ROOM_EDGE_LEN = 8;

    private static final TETile WALL = Tileset.WALL;
    private static final TETile FLOOR = Tileset.FLOOR;
    private static final TETile NOTHING = Tileset.NOTHING;

    private final List<Room> roomList = new ArrayList<>(); // Save all rooms generated.
    private final Random random;

    private TETile[][] map;

    WorldGenerator(Random random) {
        this.random = random;
    }

    /**
     * Generate world and return it.
     *
     * <p>The generated world will consist of multiple rooms and the rooms are connected with hallways.
     *
     * <ul>
     *     <li>Generate rooms to populate the map</li>
     *     <li>Generate hallways to connect all rooms</li>
     *     <li>Add wall around rooms and hallways</li>
     * </ul>
     *
     * @return The world consists of all a valid map
     */
    World generate() {
        int numOfRoom = RandomUtils.uniform(random, MIN_ROOM_NUM, MAX_ROOM_NUM);
        map = new TETile[WIDTH][HEIGHT];

        fillWithNothing();
        generateRooms(numOfRoom);
        generateHallways();
        addWalls();
        return new World(map); // Now map should be filled with valid rooms and hallways.
    }

    private void fillWithNothing() {
        for (int x = 0; x < map.length; x++) {
            for (int y = 0; y < map[0].length; y++) {
                map[x][y] = NOTHING;
            }
        }
    }

    /**
     * This function generate the {@code numRooms} rooms.
     *
     * <p>For each room, we use random to determine its x, y, room_width, room_height
     * <ul>
     *     <li>x, y are bottom-left coordinate position of the room, constraint
     *         by [1, world_width), [1, world_height) respectively
     *     <li>room_width, room_height are also constraint by [MIN_ROOM_EDGE_LEN, MAX_ROOM_EDGE_LIN]</li>
     *     <li>Discard room if room touch/intercept with world border, in which case we regenerate</li>
     *     <li>Room is allowed to intercept/overlap with other rooms</li>
     *     <li>We will fill the map with valid rooms</li>
     * </ul>
     *
     * @param numRooms
     */
    private void generateRooms(int numRooms) {
        while (numRooms > 0) {
            int x = RandomUtils.uniform(random, 1, map.length - 1);
            int y = RandomUtils.uniform(random, 1, map[0].length - 1);
            int width = RandomUtils.uniform(random, MIN_ROOM_EDGE_LEN, MAX_ROOM_EDGE_LEN);
            int height = RandomUtils.uniform(random, MIN_ROOM_EDGE_LEN, MAX_ROOM_EDGE_LEN);
            Room room = new Room(x, y, width, height);
            if (isRoomValid(room)) {
                roomList.add(room); // save for later usage.
                drawRoom(room);
                --numRooms;
            }
        }
    }

    /**
     * Check whether {@code room} is valid or not.
     *
     * @param room The room to check
     * @return
     */
    private boolean isRoomValid(Room room) {
        if (room.x + room.width >= map.length || room.y + room.height >= map[0].length) {
            return false;
        }
        return true;
    }

    /**
     * Draw room on the map using {@link #FLOOR}.
     * <p>
     * The room is guaranteed to be within the boundary of the map, so no need to do boundary check.
     *
     * @param room
     */
    private void drawRoom(Room room) {
        for (int i = room.x; i < room.x + room.width; ++i) {
            for (int j = room.y; j < room.y + room.height; ++j) {
                map[i][j] = FLOOR;
            }
        }
    }

    /**
     * Generate hallways to connect all rooms.
     *
     * <p>The algorithm is simple: Loop each room start from the second room, we
     * try to connect the room with previous rooms.
     *
     * <p>We use some tricks to make the connect algorithm simple.
     */
    private void generateHallways() {
        boolean[][] connected = new boolean[WIDTH][HEIGHT];
        markConnected(connected, roomList.get(0));

        for (int i = 1; i < roomList.size(); ++i) {
            connectTwoRooms(roomList.get(i - 1), roomList.get(i), connected);
        }
    }

    /**
     *
     * <ul>
     *     <li>Check if the room already overlap with previous rooms, if yes we are good</li>
     *     <li>Try connect using horizontal hallway if possible
     *     <li>Try connect using vertical hallway if possible
     *     <li>Then we use either |___ or ___ or ____| or _____ shape hallway to connect rooms
     *                                      |            |
     * </ul>
     *
     * The hallways we talked above might intercept with other rooms which is fine. The algorithm we described
     * might end up creating multiple route(s) for two floors which are also fine.
     *
     * @param first The room already connected
     * @param second
     * @param connected
     */
    private void connectTwoRooms(Room first, Room second, boolean[][] connected) {
        boolean alreadyConnected = markConnected(connected, second);
        if (alreadyConnected) {
            return;
        }

        int horizontalRow = tryConnectHorizontally(first, second);
        if (horizontalRow != -1) {
            int minColumnIndex = Math.min(first.x, second.x);
            int maxColumnIndex = Math.max(first.x + first.width - 1, second.x + second.width - 1);
            for (int i = minColumnIndex; i <= maxColumnIndex; ++i) {
                map[i][horizontalRow] = FLOOR;
                connected[i][horizontalRow] = true;
            }
            return;
        }

        int verticalColumn = tryConnectVertically(first, second);
        if (verticalColumn != -1) {
            int minRowIndex = Math.min(first.y, second.y);
            int maxRowIndex = Math.max(first.y + first.height - 1, second.y + second.height - 1);
            for (int i = minRowIndex; i <= maxRowIndex; ++i) {
                map[verticalColumn][i] = FLOOR;
                connected[verticalColumn][i] = true;
            }
            return;
        }

        // We need to generate L shape hallway.
        // The algorithm is simple, we stick out a horizontal hallway from first room towards
        // the direction of the second room (NOTE: second room might be on the left side of the
        // first room or on the right side of the first room which we do not care).
        // Then stick a vertical hallway out from second room towards the first room.
        // The sticking out horizontal hallway and vertical hallway are guaranteed to meet each other finally.
        int intersectionPointX = second.x + second.width / 2;
        int intersectionPointY = first.y + first.height / 2;
        // Now draw horizontal hallway
        if (intersectionPointX < first.x) {
            for (int i = intersectionPointX; i <= first.x; ++i) {
                map[i][intersectionPointY] = FLOOR;
                connected[i][intersectionPointY] = true;
            }
        } else {
            for (int i = first.x; i <= intersectionPointX; ++i) {
                map[i][intersectionPointY] = FLOOR;
                connected[i][intersectionPointY] = true;
            }
        }
        // Now draw the vertical hallway
        if (intersectionPointY < second.y) {
            for (int i = intersectionPointY; i <= second.y; ++i) {
                map[intersectionPointX][i] = FLOOR;
                connected[intersectionPointX][i] = true;
            }
        } else {
            for (int i = second.y; i <= intersectionPointY; ++i) {
                map[intersectionPointX][i] = FLOOR;
                connected[intersectionPointX][i] = true;
            }
        }
    }

    /**
     * Fill the corresponding cell in {@code connected} to true for the cells occupied by the {@code room}.
     *
     * @param connected
     * @param room
     * @return true if some cell already marked as true
     */
    private boolean markConnected(boolean[][] connected, Room room) {
        boolean ret = false;
        for (int i = room.x; i < room.x + room.width; ++i) {
            for (int j = room.y; j < room.y + room.height; ++j) {
                if (connected[i][j]) {
                    ret = true;
                }
                connected[i][j] = true;
            }
        }
        return ret;
    }

    /**
     * Try to connect two rooms horizontally. Find the rowIndex we can build a horizontal hallway
     *
     * @param first
     * @param second
     * @return
     */
    private int tryConnectHorizontally(Room first, Room second) {
        // algorithm is simple, we just need to loop every rowIndex of firstRoom,
        // if the rowIndex of firstRoom is within the vertical boundary of secondRoom,
        // then they can connect horizontally
        for (int i = first.y; i < first.y + first.height; ++i) {
            if (i >= second.y && i < second.y + second.height) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Try to connect two rooms horizontally. Find the rowIndex we can build a vertical hallway
     *
     * @param first
     * @param second
     * @return
     */
    private int tryConnectVertically(Room first, Room second) {
        // algorithm is simple, we just need to loop every columnIndex of firstRoom,
        // if the columnIndex of firstRoom is within the horizontal boundary of secondRoom,
        // then they can connect vertically
        for (int i = first.x; i < first.x + first.width; ++i) {
            if (i >= second.x && i < second.x + second.width) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Add wall around the floors.
     */
    private void addWalls() {
        int[][] direction = {{-1, -1}, {-1, 0}, {-1, 1}, {0, -1}, {0, 1}, {1, -1}, {1, 0}, {1, 1}};
        for (int i = 0; i < WIDTH; ++i) {
            for (int j = 0; j < HEIGHT; ++j) {
                if (map[i][j].character() == FLOOR.character()) {
                    // Find a floor, then we visit the 8 cells around the floor cell,
                    // try to fill with WALL
                    for (int d = 0; d < direction.length; ++d) {
                        int neighborX = i + direction[d][0];
                        int neighborY = j + direction[d][1];
                        if (neighborX >= 0 && neighborX < WIDTH && neighborY >= 0 && neighborY < HEIGHT) {
                            if (map[neighborX][neighborY].character() == NOTHING.character()) {
                                map[neighborX][neighborY] = WALL;
                            }
                        }
                    }
                }
            }
        }
    }
}
