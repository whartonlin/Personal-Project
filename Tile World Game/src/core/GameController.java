package core;

import edu.princeton.cs.algs4.StdDraw;
import tileengine.TERenderer;
import tileengine.TETile;
import tileengine.Tileset;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class GameController {
    private static long SEED;
    private static Random RANDOM;
    private static List<Character> moveHistory = new ArrayList<>();

    private static GameSaveLoad gameSaveLoad = new GameSaveLoad();
    private static HeadsUpDisplay headsUpDisplay;
    private static final long ENEMYMOVEINTERVAL = 200;

    public static void startProgram() {
        MainMenu.showMainMenu();
        char c;
        while (true) {
            if (StdDraw.hasNextKeyTyped()) {
                c = StdDraw.nextKeyTyped();
                c = Character.toLowerCase(c);
                switch (c) {
                    case 'n':
                        SEED = NewGameMenu.showMenuAndGetSeed();
                        RANDOM = new Random(SEED);
                        startGame();
                        break;
                    case 'l':
                        GameSaveLoad.GameStatus gameStatus = gameSaveLoad.loadGameHistory();
                        if (gameStatus == null) {
                            StdDraw.text(0.5, 0.3, "No game history!!!");
                            StdDraw.text(0.5, 0.2, "Please select other option");
                        } else {
                            SEED = gameStatus.getSeed();
                            RANDOM = new Random(SEED);
                            moveHistory = gameStatus.getMoves();
                            startGame();
                        }
                        break;
                    case 'q':
                        System.exit(0);
                        break;
                    default:
                        break;
                }
            }
        }
    }

    private static void startGame() {
        WorldGenerator worldGenerator = new WorldGenerator(RANDOM);
        World world = worldGenerator.generate();
        //setavatar here
        Avatar avatar = createAvatar(world.getWorldMap());
        headsUpDisplay = new HeadsUpDisplay(avatar);
        // We need to replay the game to move the avatar to the previous position if needed
        // All the moves in moveHistory must be valid moves.
        replayHistory(avatar);
        world.getWorldMap()[avatar.x][avatar.y] = avatar.getAvatarTile();

        List<Food> foods = createFoods(world.getWorldMap(), avatar);
        List<Enemy> enemies = createEnemies(world.getWorldMap(), avatar, foods);
        List<Coin> coins = createCoins(world.getWorldMap(), avatar, foods, enemies);
        for (Food food : foods) {
            world.getWorldMap()[food.x][food.y] = Tileset.FOOD;
        }
        for (Enemy enemy : enemies) {
            world.getWorldMap()[enemy.x][enemy.y] = Tileset.ENEMY;
        }
        for (Coin coin : coins) {
            world.getWorldMap()[coin.x][coin.y] = Tileset.COIN;
        }

        TERenderer ter = new TERenderer();
        ter.initialize(WorldGenerator.WIDTH, WorldGenerator.HEIGHT + 3);
        ter.renderFrame(world.getWorldMap());
        //startMove contains while loop that moves the avatar, saves move in moveHistory, and re-render frame
        startMove(world.getWorldMap(), ter, avatar, enemies, foods, coins);
    }

    private static Avatar createAvatar(TETile[][] world) {
        for (int y = 0; y < WorldGenerator.HEIGHT; y++) {
            for (int x = 0; x < WorldGenerator.WIDTH; x++) {
                if (world[x][y] == Tileset.FLOOR) {
                    return new Avatar(x, y);
                }
            }
        }
        throw new RuntimeException();
    }

    private static List<Food> createFoods(TETile[][] world, Avatar avatar) {
        List<Food> foods = new ArrayList<>();
        int numFoods = 3;
        while (foods.size() < numFoods) {
            int x = RANDOM.nextInt(WorldGenerator.WIDTH);
            int y = RANDOM.nextInt(WorldGenerator.HEIGHT);
            if (world[x][y] == Tileset.FLOOR && (x != avatar.x || y != avatar.y)) {
                foods.add(new Food(x, y));
            }
        }
        return foods;
    }

    private static List<Enemy> createEnemies(TETile[][] world, Avatar avatar, List<Food> foods) {
        List<Enemy> enemies = new ArrayList<>();
        int numEnemies = 6;
        while (enemies.size() < numEnemies) {
            int x = RANDOM.nextInt(WorldGenerator.WIDTH);
            int y = RANDOM.nextInt(WorldGenerator.HEIGHT);
            boolean spawnCondition = true;

            for (Food food : foods) {
                if (food.x == x && food.y == y) {
                    spawnCondition = false;
                    break;
                }
            }
            if (world[x][y] == Tileset.FLOOR && (x != avatar.x || y != avatar.y) && spawnCondition) {
                enemies.add(new Enemy(x, y));
            }
        }
        return enemies;
    }

    private static List<Coin> createCoins(TETile[][] world, Avatar avatar, List<Food> foods, List<Enemy> enemies) {
        List<Coin> coins = new ArrayList<>();
        int numCoins = 5;
        while (coins.size() < numCoins) {
            int x = RANDOM.nextInt(WorldGenerator.WIDTH);
            int y = RANDOM.nextInt(WorldGenerator.HEIGHT);
            boolean spawnCondition = true;

            for (Food food : foods) {
                if (food.x == x && food.y == y) {
                    spawnCondition = false;
                    break;
                }
            }

            for (Enemy enemy : enemies) {
                if (enemy.x == x && enemy.y == y) {
                    spawnCondition = false;
                    break;
                }
            }

            if (world[x][y] == Tileset.FLOOR && (x != avatar.x || y != avatar.y) && spawnCondition) {
                coins.add(new Coin(x, y));
            }
        }
        return coins;
    }

    private static void startMove(TETile[][] world, TERenderer ter, Avatar avatar, List<Enemy> enemies,
                                  List<Food> foods, List<Coin> coins) {
        char previousChar = '0';
        char c;
        // @source the one line under was
        long lastEnemyMoveTime = System.currentTimeMillis();

        while (avatar.health > 0) {
            world[avatar.x][avatar.y] = avatar.getAvatarTile();
            while (StdDraw.hasNextKeyTyped()) {

                c = StdDraw.nextKeyTyped();
                c = Character.toLowerCase(c);
                switch (c) {
                    case 'w':
                        if (world[avatar.x][avatar.y + 1] == Tileset.FLOOR) {
                            moveHistory.add('w');
                            world[avatar.x][avatar.y] = Tileset.FLOOR;
                            world[avatar.x][avatar.y + 1] = avatar.getAvatarTile();
                            avatar.y++;
                            headsUpDisplay.moveUp();
                        }
                        break;
                    case 'a':
                        if (world[avatar.x - 1][avatar.y] == Tileset.FLOOR) {
                            moveHistory.add('a');
                            world[avatar.x][avatar.y] = Tileset.FLOOR;
                            world[avatar.x - 1][avatar.y] = avatar.getAvatarTile();
                            avatar.x--;
                            headsUpDisplay.moveLeft();
                        }
                        break;
                    case 's':
                        if (world[avatar.x][avatar.y - 1] == Tileset.FLOOR) {
                            moveHistory.add('s');
                            world[avatar.x][avatar.y] = Tileset.FLOOR;
                            world[avatar.x][avatar.y - 1] = avatar.getAvatarTile();
                            avatar.y--;
                            headsUpDisplay.moveDown();
                        }
                        break;
                    case 'd':
                        if (world[avatar.x + 1][avatar.y] == Tileset.FLOOR) {
                            moveHistory.add('d');
                            world[avatar.x][avatar.y] = Tileset.FLOOR;
                            world[avatar.x + 1][avatar.y] = avatar.getAvatarTile();
                            avatar.x++;
                            headsUpDisplay.moveRight();
                        }
                        break;
                    case 'e':
                        for (Food food : foods) {
                            if ((Math.abs(avatar.x - food.x) == 1 && avatar.y == food.y)
                                    || (Math.abs(avatar.y - food.y) == 1 && avatar.x == food.x)) {
                                world[food.x][food.y] = Tileset.FLOOR;
                                avatar.incrementHealth();
                                avatar.setWeapon();
                                world[avatar.x][avatar.y] = avatar.getAvatarTile();
                                food.pickedUp();
                            }
                        }
                        for (Coin coin : coins) {
                            if ((Math.abs(avatar.x - coin.x) == 1 && avatar.y == coin.y)
                                    || (Math.abs(avatar.y - coin.y) == 1 && avatar.x == coin.x)) {
                                world[coin.x][coin.y] = Tileset.FLOOR;
                                avatar.collectedCoin();
                                coin.pickedUp();
                            }
                        }
                        break;
                    case ':': // user plan to save and quit the game
                        break;
                    case 'q':
                        if (previousChar == ':') {
                            gameSaveLoad.saveGameStatus(SEED, moveHistory);
                            System.exit(0);
                        }
                        break;
                    case 'z': // user want to know tile description hovered by the mouse now
                    {
                        int xPos = (int) StdDraw.mouseX();
                        int yPos = (int) StdDraw.mouseY();
                        if (xPos >= 0 && xPos < world.length && yPos >= 0 && yPos < world[0].length) {
                            headsUpDisplay.tileHovered(world[xPos][yPos].description());
                        }
                    }
                    break;
                    default:
                        break;
                }
                previousChar = c; // record last character user typed
            }
            for (Enemy enemy : enemies) {
                if ((Math.abs(avatar.x - enemy.x) == 1 && avatar.y == enemy.y)
                        || (Math.abs(avatar.y - enemy.y) == 1 && avatar.x == enemy.x)) {
                    if (!avatar.isInvulnerable() && !avatar.isWeaponized()) {
                        avatar.decrementHealth();
                        avatar.setInvulnerable();
                        world[avatar.x][avatar.y] = avatar.getAvatarTile();
                    } else if (avatar.isWeaponized()) {
                        world[enemy.x][enemy.y] = Tileset.FLOOR;
                        enemy.killed();
                    }
                }
            }
            // @source The following 5 lines, as well as line 103, are what I learned from
            // https://www.tutorialspoint.com/java/lang/system_currenttimemillis.htm
            // System.currentTimeMillis() outputs the current real time, which I can use to move the enemies without
            // affecting the instant runtime and moves of the avatar
            long currentTime = System.currentTimeMillis();
            if (currentTime - lastEnemyMoveTime >= ENEMYMOVEINTERVAL) {
                moveEnemies(world, enemies);
                lastEnemyMoveTime = currentTime;
            }
            ter.renderFrame(world);
            headsUpDisplay.display();
            if (avatar.coinsCollected == coins.size()) {
                headsUpDisplay.victory();
                moveHistory.clear();
                StdDraw.clear(StdDraw.BLACK);
                StdDraw.show();
                startProgram();
                return;
            }
        }
        headsUpDisplay.gameOver();
        moveHistory.clear();
        startProgram();
    }


    private static void moveEnemies(TETile[][] world, List<Enemy> enemies) {
        for (Enemy enemy : enemies) {
            int direction = RANDOM.nextInt(4);
            int tempX = enemy.x; //temporary placeholder for enemy coordinate x
            int tempY = enemy.y; //for y

            switch (direction) {
                case 0:
                    tempX--; //left
                    break;
                case 1:
                    tempX++; //right
                    break;
                case 2:
                    tempY++; //up
                    break;
                case 3:
                    tempY--; //down
                    break;
                default:
                    break;
            }
            if (enemy.alive) {
                if (world[tempX][tempY] == Tileset.FLOOR) {
                    world[enemy.x][enemy.y] = Tileset.FLOOR;
                    world[tempX][tempY] = Tileset.ENEMY;
                    enemy.x = tempX;
                    enemy.y = tempY;
                }
            }
        }
    }

    private static void replayHistory(Avatar avatar) {
        for (char c : moveHistory) {
            c = Character.toLowerCase(c);
            switch (c) {
                case 'w':
                    avatar.y++;
                    break;
                case 'a':
                    avatar.x--;
                    break;
                case 's':
                    avatar.y--;
                    break;
                case 'd':
                    avatar.x++;
                    break;
                default:
                    break;
            }
        }
    }
}
