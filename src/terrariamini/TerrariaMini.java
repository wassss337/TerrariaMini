package terrariamini;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import javax.sound.sampled.*;
import javax.swing.*;
import terrariamini.TerrariaMini.Achievement;
import terrariamini.TerrariaMini.AssignIdPacket;
import terrariamini.TerrariaMini.BgChangePacket;
import terrariamini.TerrariaMini.BlockChangePacket;
import terrariamini.TerrariaMini.BossBar;
import terrariamini.TerrariaMini.ChatMessage;
import terrariamini.TerrariaMini.ChatPacket;
import terrariamini.TerrariaMini.CommandCompleter;
import terrariamini.TerrariaMini.DamagePacket;
import terrariamini.TerrariaMini.DataPack;
import terrariamini.TerrariaMini.DataPackZip;
import terrariamini.TerrariaMini.DungeonRegistry;
import terrariamini.TerrariaMini.FloatingText;
import terrariamini.TerrariaMini.FuncRegistry;
import terrariamini.TerrariaMini.ModLoader;
import terrariamini.TerrariaMini.Modules;
import terrariamini.TerrariaMini.Music;
import terrariamini.TerrariaMini.PixelFont;
import terrariamini.TerrariaMini.Player;
import terrariamini.TerrariaMini.PlayerJoinPacket;
import terrariamini.TerrariaMini.PlayerLeavePacket;
import terrariamini.TerrariaMini.PlayerSave;
import terrariamini.TerrariaMini.Scoreboard;
import terrariamini.TerrariaMini.ServerList;
import terrariamini.TerrariaMini.Sound;
import terrariamini.TerrariaMini.Textures;
import terrariamini.TerrariaMini.World;
import terrariamini.TerrariaMini.WorldSave;

public class TerrariaMini extends JPanel implements ActionListener, KeyListener, MouseListener, MouseMotionListener, MouseWheelListener {
    public void apiChat(String text, Color color) { addChatMessage(text, color); }
    public Player apiPlayer() { return player; }
    public World apiWorld() { return world; }
    public List<Monster> apiMonsters() { return monsters; }
    public long apiGameTime() { return gameTime; }
    public void apiSetGameTime(long t) { gameTime = t; }
    public boolean apiIsNight() { return isNight(); }
    public void apiGiveItem(int id, int count) { addToInventory(ItemStack.of(id, count)); }
    public boolean apiIsCreative() { return mode == GameMode.CREATIVE; }
    public void apiSetCreative(boolean c) { mode = c ? GameMode.CREATIVE : GameMode.SURVIVAL; }

    public void apiSetState(GameState s) { state = s; }
    public void apiOpenGui(String name) {
        switch (name.toLowerCase()) {
            case "inventory": inventoryOpen = true; break;
            case "creative": mode = GameMode.CREATIVE; creativePaletteOpen = true; break;
            case "chest": openContainer((int)(player.x/TILE), (int)(player.y/TILE), World.CHEST); break;
            case "furnace": openContainer((int)(player.x/TILE), (int)(player.y/TILE), World.FURNACE); break;
            case "villager": if (!villagers.isEmpty()) activeVillager = villagers.get(0); break;
            case "settings": state = GameState.SETTINGS; break;
            case "character": state = GameState.CHARACTER; break;
            case "mods": state = GameState.MODS; break;
            case "language": state = GameState.LANGUAGE; break;
            case "datapacks": state = GameState.DATAPACKS; break;
        }
    }
    public void apiSetInventoryOpen(boolean open) { inventoryOpen = open; }

    public void apiAddParticle(String text, double x, double y, Color color) {
        floaters.add(new FloatingText(text, x, y, color));
    }
    public void apiAddXp(int a) { addXp(a); }
    public static final int TILE = 32;
    public static final int VIEW_W = 30;
    public static final int VIEW_H = 20;
    public static final int SCREEN_W = TILE * VIEW_W;
    public static final int SCREEN_H = TILE * VIEW_H;
    public static final int INV_COLS = 9;
    public static final int INV_ROWS = 4;
    public static final int SLOT = 44;
    public static final int WORLD_W = 2400;
    public static final int WORLD_H = 400;
    public static long currentGameTime = 0;
    private Monster activeBoss = null;
    private int bossMaxHp = 0;
    private static final int BOSS_SLIME = 100;
    private static final int BOSS_EYE = 101;
    private static final int BOSS_SKELETON = 102;
    private static final int BOSS_HELL = 103;
    private String playerName = "Игрок";
    private boolean typingName = false;
    private boolean isMultiplayer = false;
    private long lastSpacePress = 0;
    private volatile int myPlayerId = -1;
    private GameState prevState = GameState.MENU;
    private int spawnX = -1, spawnY = -1;
    public GameState getState() { return state; }
    private File currentWorldDir = null;  
    private int nextMobId = 1;
    private static final String[] CHANGELOG = {
        "TerrariaMini gamma 1.1",
        "",
        "=== ГЛАВНОЕ ===",
        "+ Полноценная система языков (lang/*.txt)",
        "+ Переключение языков в настройках",
        "+ Переведены ВСЕ экраны и кнопки",
        "+ Обновлённая модовая система",
        "",
        "=== ЯЗЫКИ ===",
        "+ Папка lang/ рядом с игрой",
        "+ Файлы ru.txt, en.txt (автосоздание)",
        "+ Формат: lang.key: значение",
        "+ Меню → Настройки → Язык",
        "+ Свой язык: положи свой .txt в lang/",
        "+ Переведены: меню, настройки, мультиплеер,",
        "  выбор мира, создание мира, пауза, смерть,",
        "  достижения, моды, персонаж, загрузка",
        "",
        "=== МОДЫ ===",
        "+ Расширенный TerrariaMiniAPI (30+ методов)",
        "+ Кастомные текстуры блоков",
        "+ Кастомные текстуры предметов",
        "+ Кастомные текстуры мобов",
        "+ Кастомный скин игрока",
        "+ Кастомные текстуры UI (сердечки, слоты)",
        "+ Кастомные звуки",
        "+ Кастомные цвета блоков",
        "+ Регистрация предметов с текстурой",
        "+ Регистрация блоков с текстурой",
        "+ Регистрация мобов",
        "+ Регистрация команд",
        "+ Регистрация рецептов",
        "+ Регистрация механик",
        "+ События: onKeyPress, onMouseClick",
        "+ Рендер: onPreRenderWorld, onPostRenderHUD",
        "+ Мод может менять ВСЁ в игре",
        "",
        "=== МУЛЬТИПЛЕЕР ===",
        "+ Синхронизация мобов (MonsterSyncPacket)",
        "+ Спавн мобов на клиенте (MonsterSpawnPacket)",
        "+ Синхронизация урона (MonsterDamagePacket)",
        "+ Синхронизация времени (TimeSyncPacket)",
        "+ Клиент видит мобов и их движение",
        "+ Урон по мобам синхронизирован",
        "",
        "=== ИНТЕРФЕЙС ===",
        "+ Ровная сетка кнопок в мультиплеере",
        "+ Поле IP с подсказкой",
        "+ Список сохранённых серверов",
        "+ Кнопка «Обновить» в модах",
        "+ Кнопка «Обновить» в скинах",
        "",
        "=== API (для модов) ===",
        "+ getBlockTexture(int)",
        "+ getMonsterTexture(int)",
        "+ getPlayerTexture()",
        "+ getUITexture(String)",
        "+ getItemTexture(int)",
        "+ getSound(int)",
        "+ getBlockColor(int)",
        "+ getItemColor(int)",
        "+ onPreRenderWorld / onPostRenderWorld",
        "+ onPreRenderHUD / onPostRenderHUD",
        "+ onKeyPress / onMouseClick",
        "+ onPlayerDeath / onWorldSave / onWorldLoad",
        "+ onItemPickup / onItemDrop / onCraft / onTrade",
        "+ onDamage / onHeal / onLevelUp",
        "",
        "=== ИСПРАВЛЕНИЯ ===",
        "+ Переводы работают на всех экранах",
        "+ Мультиплеер не теряет пакеты",
        "+ Кнопки не наезжают",
        "+ Моды загружаются без ошибок",
        "",
        "Спасибо за игру!"
    };
    private int changelogScroll = 0;

    enum GameState { MENU, WORLD_SELECT, WORLD_CREATE, PLAYING, PAUSED, DEAD, ACHIEVEMENTS, SETTINGS, MULTIPLAYER, LOADING, CHANGELOG, CHARACTER, MODS, LANGUAGE, DATAPACKS }
    enum GameMode { CREATIVE, SURVIVAL}

    private GameState state = GameState.MENU;
    private GameMode mode = GameMode.SURVIVAL;

    private final javax.swing.Timer timer;
    private World world;
    private Player player;
    private final List<Monster> monsters = new ArrayList<>();
    private final List<Villager> villagers = new ArrayList<>();
    private final List<FloatingText> floaters = new ArrayList<>();
    private final List<DroppedItem> droppedItems = new ArrayList<>();
    private final List<Achievement> achievements = new ArrayList<>();
    private final List<RemotePlayer> remotePlayers = new ArrayList<>();
    private final List<PeacefulMob> peacefulMobs = new ArrayList<>();

    private final boolean[] keys = new boolean[256];
    private int mouseX, mouseY;
    private boolean mouseDown, rightMouseDown;
    private boolean shiftPressed = false;

    private long gameTime = 0;
    private static final int DAY_LENGTH = 60 * 60 * 3;

    private final List<WorldSave> worldSaves = new ArrayList<>();
    private int selectedWorldIndex = 0;
    private String currentWorldName = "world";
    private String inputSeed = "";
    private boolean typingSeed = false;

    private final ItemStack[] inventory = new ItemStack[INV_COLS * INV_ROWS];
    private int selectedSlot = 0;
    private boolean inventoryOpen = false;
    private ItemStack draggedStack = null;
    private int draggedFromSlot = -1;

    private final ItemStack[] craftGrid = new ItemStack[9];
    private ItemStack craftResult = null;
    private Crafting.Recipe currentRecipe = null;
    private boolean nearWorkbench = false;

    private WorkBlock activeContainer = null;
    private ItemStack[] containerSlots = null;
    private Villager activeVillager = null;

    private int monsterSpawnCooldown = 0;

    private boolean fullscreen = false;
    private JFrame frame;
    private Rectangle windowedBounds;

    private int xp = 0, xpLevel = 0, xpToNext = 20;

    private long lastFpsTime = System.currentTimeMillis();
    private int framesThisSecond = 0;
    private int fps = 0;

    private boolean chatOpen = false;
    private String chatInput = "";
    private final List<ChatMessage> chatLog = new ArrayList<>();
    private int chatVisibleCount = 8;

    private int digX = -1, digY = -1;
    private int digProgress = 0;
    private int digRequired = 100;

    private MultiplayerManager mp = null;
    private boolean mpHost = false;
    private String mpAddress = "127.0.0.1";
    private boolean typingMpAddress = false;

    private boolean creativePaletteOpen = false;
    private int creativePaletteScroll = 0;
    private static final int[] CREATIVE_BLOCKS = {
        // Базовые блоки
        World.DIRT, World.STONE, World.GRASS, World.SAND, World.WOOD, World.LEAVES,
        World.SNOW, World.ICE, World.SANDSTONE, World.SNOW_PLANK, World.PLANK,
        // Руды
        World.COAL, World.IRON, World.GOLD, World.DIAMOND, World.COPPER_ORE, World.EMERALD,
        // Слитки и гемы
        World.IRON_INGOT, World.GOLD_INGOT, World.COPPER_INGOT, World.DIAMOND_GEM,
        World.EMERALD_GEM, World.COAL_ITEM, World.COIN_GOLD,
        // Декор
        World.TORCH, World.LANTERN, World.GLASS, World.LADDER, World.BED, World.SIGN,
        World.BOOKSHELF, World.BARREL, World.CAULDRON,
        // Контейнеры и станки
        World.CHEST, World.FURNACE, World.STONE_FURNACE, World.WORKBENCH, World.CRAFT_TABLE,
        World.BREWING_STAND,
        // Двери и стены
        World.DOOR_CLOSED, World.DOOR_OPEN,
        World.BG_STONE, World.BG_DIRT, World.BG_WOOD, World.BG_PLANK,
        // Инструменты
        World.SWORD_WOOD, World.SWORD_STONE, World.SWORD_IRON, World.SWORD_DIAMOND, World.SWORD_COPPER,
        World.PICK_WOOD, World.PICK_STONE, World.PICK_IRON, World.PICK_DIAMOND, World.PICK_COPPER,
        World.AXE_WOOD, World.AXE_STONE, World.AXE_IRON, World.AXE_DIAMOND, World.AXE_COPPER,
        // Разное
        World.STICK, World.CLOCK, World.FLASK,
        // Вёдра
        World.BUCKET_EMPTY, World.BUCKET_WATER, World.BUCKET_LAVA,
        // Еда
        World.WHEAT_ITEM, World.BREAD, World.APPLE, World.GOLDEN_APPLE, World.CARROT,
        World.MEAT_RAW, World.MEAT_COOKED, World.MUSHROOM, World.MUSHROOM_SOUP, World.WOOL_ITEM,
        // Зелья
        World.POTION_HEAL, World.POTION_STRENGTH, World.POTION_SPEED, World.POTION_NIGHT,
        World.POTION_REGEN, World.POTION_FIRE,
        // Броня
        World.LEATHER_HELMET, World.LEATHER_CHEST, World.LEATHER_LEGS, World.LEATHER_BOOTS,
        World.COPPER_HELMET, World.COPPER_CHEST, World.COPPER_LEGS, World.COPPER_BOOTS,
        World.IRON_HELMET, World.IRON_CHEST, World.IRON_LEGS, World.IRON_BOOTS,
        World.GOLD_HELMET, World.GOLD_CHEST, World.GOLD_LEGS, World.GOLD_BOOTS,
        World.DIAMOND_HELMET, World.DIAMOND_CHEST, World.DIAMOND_LEGS, World.DIAMOND_BOOTS,
        // Ад
        World.HELLSTONE, World.ASH, World.OBSIDIAN, World.DEMONITE
    };
    private final java.util.Set<Integer> defeatedBosses = new java.util.HashSet<>();
    private float panelFade = 0f;
    private TextureStyle selectedStyle = TextureStyle.CLASSIC;
    // общие размеры панели инвентаря
    private static final int INV_PANEL_ARMOR_W = 2 * SLOT + 20;
    private static final int INV_PANEL_CRAFT_W = 3 * SLOT + 80;
    private long lastAnimTime = System.currentTimeMillis();
    private BufferedImage screenBuffer;
    // цвет и причёска — работают и в меню, и в игре
    private Color charSkinColor  = new Color(240, 200, 160);
    private Color charShirtColor = new Color(80, 110, 200);
    private Color charPantsColor = new Color(50, 30, 20);
    private Color charHairColor  = new Color(80, 50, 30);
    private int   charHairStyle  = 0;
    static BufferedImage skinImage = null; // null = использовать цвета
    private boolean skinDropHover = false;   // курсор над drop-зоной
    private Rectangle skinDropZone = null;    // координаты зоны
    private boolean fileBrowserOpen = false;
    private File browserDir = new File("skins");
    private final java.util.List<File> browserFiles = new java.util.ArrayList<>();
    private int browserSelected = -1;
    private int browserScroll = 0;
    private BufferedImage browserPreview = null;
    private String browserPreviewPath = "";
    private final java.util.List<java.io.File> recentSkins = new java.util.ArrayList<>();
    private int skinMenuScroll = 0;
    private int skinPreviewIndex = -1;
    private int   charArmorHelmet = 0, charArmorChest = 0, charArmorLegs = 0, charArmorBoots = 0;
    private boolean wasInDungeon = false;
    private boolean skinMenuOpen = false;
    private final File SKIN_DIR = new File("skin");
    private final java.util.List<File> skinFiles = new java.util.ArrayList<>();
    private int skinSelected = -1;
    private int skinScroll = 0;

    public TerrariaMini(JFrame frame) {
        this.frame = frame;

        System.out.println("[Main] === START ===");
        Lang.loadFromFile();
        Lang.init();
        System.out.println("[Main] Test = " + Lang.t("menu.single"));
        System.out.println("[Main] === LANG OK ===");

        setPreferredSize(new Dimension(SCREEN_W, SCREEN_H));
        setBackground(Color.BLACK);
        setFocusable(true);
        setDoubleBuffered(true);
        addKeyListener(this);
        addMouseListener(this);
        addMouseMotionListener(this);
        addMouseWheelListener(this);
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentResized(java.awt.event.ComponentEvent e) {
                repaint();
            }
        });

        // Drag & drop .png в drop-зону на экране «Персонаж»
        setTransferHandler(new TransferHandler() {
            @Override
            public boolean canImport(TransferSupport support) {
                return support.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.javaFileListFlavor);
            }
            @Override
            public boolean importData(TransferSupport support) {
                try {
                    @SuppressWarnings("unchecked")
                    java.util.List<File> files = (java.util.List<File>)
                        support.getTransferable().getTransferData(java.awt.datatransfer.DataFlavor.javaFileListFlavor);

                    Point dropPoint = support.getDropLocation().getDropPoint();
                    int mx = dropPoint.x, my = dropPoint.y;

                    if (state == GameState.CHARACTER && skinDropZone != null) {
                        // координаты drop-зоны в буфере vs в панели — конвертим
                        int panelW = getWidth();
                        int panelH = getHeight();
                        if (panelW > 0 && panelH > 0) {
                            double sx = panelW / (double) SCREEN_W;
                            double sy = panelH / (double) SCREEN_H;
                            int bx = (int) (mx / sx);
                            int by = (int) (my / sy);
                            if (!skinDropZone.contains(bx, by)) {
                                addChatMessage("Перетащи файл в синюю зону", Color.YELLOW);
                                return false;
                            }
                        }
                    }

                    for (File f : files) {
                        if (f.getName().toLowerCase().endsWith(".png")) {
                            loadSkinFile(f);
                            return true;
                        }
                    }
                } catch (Exception ex) {
                    addChatMessage("Ошибка drag&drop: " + ex.getMessage(), Color.RED);
                }
                return false;
            }
        });

        setDropTarget(new java.awt.dnd.DropTarget(this,
            java.awt.dnd.DnDConstants.ACTION_COPY,
            new java.awt.dnd.DropTargetAdapter() {
                @Override
                public void dragEnter(java.awt.dnd.DropTargetDragEvent dtde) {
                    skinDropHover = true;
                    repaint();
                }
                @Override
                public void dragExit(java.awt.dnd.DropTargetEvent dte) {
                    skinDropHover = false;
                    repaint();
                }
                @Override
                public void drop(java.awt.dnd.DropTargetDropEvent dtde) {
                    skinDropHover = false;
                    repaint();
                }
            },
            true, null));

        ensureSavesDir();
        refreshWorldSaves();
        initAchievements();
        refreshDataPacks();
        Sound.init();
        GameContext ctx = new GameContext(this);
        ModManager.loadAll(ctx);
        timer = new javax.swing.Timer(16, this);
        timer.start();
        SwingUtilities.invokeLater(() -> {
            frame.setVisible(true);
            requestFocusInWindow();
            frame.toFront();
        });

        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (e.getID() == KeyEvent.KEY_PRESSED && e.getKeyCode() == KeyEvent.VK_F11) {
                toggleFullscreen();
                return true;
            }
            return false;
        });

        // ==== Автозагрузка скина из папки "skin" ====
        if (!SKIN_DIR.exists()) SKIN_DIR.mkdirs();

        // 1) skin.txt — если пользователь уже выбирал
        File skinFile = new File("skin.txt");
        if (skinFile.exists()) {
            try {
                String path = java.nio.file.Files.readString(skinFile.toPath()).trim();
                File png = new File(path);
                if (png.exists()) skinImage = javax.imageio.ImageIO.read(png);
            } catch (Exception ignored) {}
        }

        // 2) если skin.txt не сработал — берём первый .png из skin/
        if (skinImage == null) {
            File[] pngs = SKIN_DIR.listFiles((d, n) -> n.toLowerCase().endsWith(".png"));
            if (pngs != null && pngs.length > 0) {
                java.util.Arrays.sort(pngs, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
                try {
                    skinImage = javax.imageio.ImageIO.read(pngs[0]);
                    java.nio.file.Files.writeString(new File("skin.txt").toPath(), pngs[0].getAbsolutePath());
                    System.out.println("[Скин] Автозагружен: " + pngs[0].getName());
                } catch (Exception ignored) {}
            }
        }

        DungeonRegistry.registerDefault();
        // автозагрузка стиля
        try {
            File styleFile = new File("texture_style.txt");
            if (styleFile.exists()) {
                String name = java.nio.file.Files.readString(styleFile.toPath()).trim();
                for (TextureStyle s : TextureStyle.values()) {
                    if (s.name().equals(name)) { selectedStyle = s; TextureStyle.current = s; break; }
                }
            }
        } catch (Exception ignored) {}
    }
    // ==================== СТИЛИ ТЕКСТУР ====================
    enum TextureStyle {
        CLASSIC("Классика"),
        PIXEL("Пиксель"),
        NOISY("Шумный"),
        REALISTIC("Реализм");

        final String label;
        TextureStyle(String label) { this.label = label; }

        static TextureStyle current = CLASSIC;
    }

    private void refreshSkinList() {
        skinFiles.clear();
        if (!SKIN_DIR.exists()) SKIN_DIR.mkdirs();
        File[] files = SKIN_DIR.listFiles((d, n) -> n.toLowerCase().endsWith(".png"));
        if (files != null) {
            java.util.Arrays.sort(files, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
            for (File f : files) skinFiles.add(f);
        }
        skinScroll = 0;
    }

    private static String biomeName(int b) {
        switch (b) {
            case World.BIOME_DESERT: return "Пустыня";
            case World.BIOME_SNOW: return "Тундра";
            case World.BIOME_MOUNTAIN: return "Горы";
            case World.BIOME_JUNGLE: return "Джунгли";
            case World.BIOME_CORRUPTION: return "Искажение";
            case World.BIOME_HELL: return "Ад";
            default: return "Лес";
        }
    }
    private static int parseBiome(String s) {
        switch (s.toLowerCase()) {
            case "forest": return World.BIOME_FOREST;
            case "desert": return World.BIOME_DESERT;
            case "snow": case "tundra": return World.BIOME_SNOW;
            case "mountain": return World.BIOME_MOUNTAIN;
            case "jungle": return World.BIOME_JUNGLE;
            case "corruption": case "corrupt": return World.BIOME_CORRUPTION;
            case "hell": return World.BIOME_HELL;
            default: return -1;
        }
    }
    private void teleportToBiome(int targetBiome) {
        for (int x = 10; x < world.getWidth() - 10; x += 5) {
            if (world.biomeAt(x) == targetBiome) {
                int y = world.findSurface(x);
                player.x = x * TILE;
                player.y = (y - 3) * TILE;
                player.vx = 0; player.vy = 0;
                addChatMessage("Телепорт в биом: " + biomeName(targetBiome), Color.GREEN);
                return;
            }
        }
        addChatMessage("Биом не найден в этом мире", Color.RED);
    }
    private static final Map<Character, Color> MC_COLORS = new HashMap<>();
    static {
        MC_COLORS.put('0', new Color(0,0,0));       MC_COLORS.put('1', new Color(0,0,170));
        MC_COLORS.put('2', new Color(0,170,0));     MC_COLORS.put('3', new Color(0,170,170));
        MC_COLORS.put('4', new Color(170,0,0));     MC_COLORS.put('5', new Color(170,0,170));
        MC_COLORS.put('6', new Color(255,170,0));   MC_COLORS.put('7', new Color(170,170,170));
        MC_COLORS.put('8', new Color(85,85,85));    MC_COLORS.put('9', new Color(85,85,255));
        MC_COLORS.put('a', new Color(85,255,85));   MC_COLORS.put('b', new Color(85,255,255));
        MC_COLORS.put('c', new Color(255,85,85));   MC_COLORS.put('d', new Color(255,85,255));
        MC_COLORS.put('e', new Color(255,255,85));  MC_COLORS.put('f', new Color(255,255,255));
    }

    /** Возвращает [очищенный текст, цвет]. Если кодов нет — цвет по умолчанию. */
    private static Object[] parseMcColor(String text, Color def) {
        if (text == null) return new Object[]{"", def};
        Color color = def;
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                Color mc = MC_COLORS.get(Character.toLowerCase(text.charAt(i + 1)));
                if (mc != null) { color = mc; i++; continue; }
            }
            sb.append(c);
        }
        return new Object[]{sb.toString(), color};
    }

    private String playerDataFile(String playerId) {
        if (currentWorldDir == null) return null;
        return new File(new File(currentWorldDir, "playerdata"), playerId + ".dat").getPath();
    }
    private String currentPlayerId() {
        return (myPlayerId >= 0) ? String.valueOf(myPlayerId) : "host";
    }
    private void saveAchievements() {
            if (currentWorldDir == null) return;
            File dir = new File(currentWorldDir, "achievements"); dir.mkdirs();
            File f = new File(dir, currentPlayerId() + ".json");
            StringBuilder sb = new StringBuilder("{\"unlocked\":[");
            boolean first = true;
            for (Achievement a : achievements) if (a.unlocked) {
                if (!first) sb.append(','); first = false;
                sb.append('"').append(a.id).append('"');
            }
            sb.append("]}");
            try { java.nio.file.Files.writeString(f.toPath(), sb.toString()); } catch (Exception ignored) {}
        }

        private void loadAchievements() {
            if (currentWorldDir == null) return;
            File f = new File(new File(currentWorldDir, "achievements"), currentPlayerId() + ".json");
            if (!f.exists()) return;
            try {
                String c = java.nio.file.Files.readString(f.toPath());
                int s = c.indexOf('['), e = c.lastIndexOf(']');
                if (s < 0 || e < 0) return;
                Set<String> u = new HashSet<>();
                for (String x : c.substring(s + 1, e).split(","))
                    { String t = x.replace("\"","").trim(); if (!t.isEmpty()) u.add(t); }
                for (Achievement a : achievements) a.unlocked = u.contains(a.id);
            } catch (Exception ignored) {}
        }

    private void savePlayerProgress() {
        if (player == null || currentWorldDir == null) return;
        String path = playerDataFile(currentPlayerId());
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(path))) {
            PlayerSave ps = new PlayerSave();
            ps.x = player.x; ps.y = player.y;
            ps.hp = player.hp; ps.maxHp = player.maxHp;
            ps.hunger = player.hunger; ps.satiety = player.satiety;
            ps.xp = xp; ps.xpLevel = xpLevel; ps.xpToNext = xpToNext;
            ps.selectedSlot = selectedSlot;
            ps.name = playerName;
            ps.nbt = player.nbt.copy();
            ps.inventory = new ItemStack[inventory.length];
            for (int i = 0; i < inventory.length; i++)
                if (inventory[i] != null) ps.inventory[i] = inventory[i].copy();
            for (Achievement a : achievements)
                if (a.unlocked) ps.unlockedAchievements.add(a.id);
            out.writeObject(ps);
        } catch (Exception ex) { ex.printStackTrace(); }
        saveAchievements();
    }

    private void initAchievements() {
        achievements.add(new Achievement("first_block", "Первый блок", "Сломай первый блок"));
        achievements.add(new Achievement("wood", "Лесоруб", "Собери 10 дерева"));
        achievements.add(new Achievement("iron", "Железный человек", "Получи железный слиток"));
        achievements.add(new Achievement("gold", "Золотая жила", "Найди золото"));
        achievements.add(new Achievement("diamond", "Алмазный добытчик", "Найди алмаз"));
        achievements.add(new Achievement("first_monster", "Охотник", "Убей первого монстра"));
        achievements.add(new Achievement("village", "Путешественник", "Найди деревню"));
        achievements.add(new Achievement("night", "Ночной страж", "Переживи первую ночь"));
        achievements.add(new Achievement("smelt", "Плавка", "Переплавь руду в печи"));
        achievements.add(new Achievement("rich", "Богач", "Накопи 100 золотых монет"));
        achievements.add(new Achievement("level5", "Опытный", "Достигни 5 уровня"));
        achievements.add(new Achievement("craft", "Ремесленник", "Скрафти первый предмет"));
        achievements.add(new Achievement("trade", "Торговец", "Соверши первую сделку с жителем"));
        achievements.add(new Achievement("multiplayer", "Сетевой игрок", "Подключись к серверу"));
        achievements.add(new Achievement("boss_slime", "Слизнеед", "Победи Короля Слизней"));
        achievements.add(new Achievement("boss_eye", "Око за око", "Победи Глаз Ктулху"));
        achievements.add(new Achievement("boss_skeleton", "Костолом", "Победи Скелетрона"));
        achievements.add(new Achievement("boss_hell", "Покоритель Ада", "Победи Короля Ада"));
    }

    private void unlock(String id) {
        for (Achievement a : achievements) {
            if (a.id.equals(id) && !a.unlocked) {
                a.unlocked = true;
                if (player != null) floaters.add(new FloatingText("★ " + a.title, player.x, player.y - 50, new Color(255, 220, 100)));
                addChatMessage("★ Достижение: " + a.title, new Color(255, 220, 100));
                Sound.play(Sound.ACHIEVEMENT);
                saveAchievements();
            }
        }
    }

    private void spawnBoss(int type) {
        Monster boss = new Monster(player.x + 10 * TILE, player.y - 5 * TILE, type);
        monsters.add(boss);
        activeBoss = boss;
        bossMaxHp = (int) boss.maxHp;
        Sound.play(Sound.ACHIEVEMENT);
        String name = type == 100 ? "Король Слизней" : type == 101 ? "Глаз Ктулху" : type == 102 ? "Скелетрон" : "Король Ада";
        addChatMessage("⚠ БОСС: " + name + " появился!", new Color(255, 100, 100));
    }

    private boolean bossDefeated(int type) { return defeatedBosses.contains(type); }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (state != prevState) {
            if (state != prevState) {
                if (state == GameState.MENU) Music.play(Music.TRACK_MENU);
                else if (state == GameState.PLAYING) {
                    if (activeBoss != null) Music.play(Music.TRACK_BOSS);
                    else if (player != null && world != null
                            && player.y / TILE > world.getHeight() * 0.85) Music.play(Music.TRACK_HELL);
                    else if (isNight()) Music.play(Music.TRACK_NIGHT);
                    else Music.play(Music.TRACK_DAY);
                } else if (state == GameState.WORLD_SELECT || state == GameState.WORLD_CREATE
                        || state == GameState.MULTIPLAYER || state == GameState.SETTINGS
                        || state == GameState.CHANGELOG || state == GameState.ACHIEVEMENTS) {
                    // музыка меню продолжает играть
                } else {
                    Music.stop();
                }
                prevState = state;
            }
            // WORLD_SELECT / SETTINGS / CHANGELOG / ACHIEVEMENTS — музыку не трогаем,
            // она продолжает играть «в меню»
            prevState = state;
        }
        framesThisSecond++;
        long now = System.currentTimeMillis();
        if (now - lastFpsTime >= 1000) {
            fps = framesThisSecond;
            framesThisSecond = 0;
            lastFpsTime = now;
        }
        if (state == GameState.PLAYING) {
            gameTime++;
            updatePlaying();
        }
        repaint();
    }

    private void updatePlaying() {
        if (mode == GameMode.CREATIVE) {
            player.hp = player.maxHp;
            player.godMode = true;
        } else {
            player.godMode = false;
        }
        currentGameTime = gameTime;
        if (player == null || world == null) return;
        if (world.getWidth() <= 10) return;

        if (mp != null) {
            mp.tick(player);
            mp.updateRemotePlayers(remotePlayers);
        }

        nearWorkbench = false;
        int pxTile = (int) (player.x / TILE);
        int pyTile = (int) (player.y / TILE);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                int b = world.getBlock(pxTile + dx, pyTile + dy);
                if (b == World.WORKBENCH || b == World.CRAFT_TABLE) { nearWorkbench = true; break; }
            }
            if (nearWorkbench) break;
        }

        if (!chatOpen) {
            double dx = 0;
            if (keys[KeyEvent.VK_A] || keys[KeyEvent.VK_LEFT]) dx -= 1;
            if (keys[KeyEvent.VK_D] || keys[KeyEvent.VK_RIGHT]) dx += 1;
            boolean jump = keys[KeyEvent.VK_SPACE] || keys[KeyEvent.VK_W] || keys[KeyEvent.VK_UP];
            player.update(dx, jump, world);
            checkFallDamage();
        }

        world.tick();

        // проверка: игрок в данже?
        int playerTileX = (int) (player.x / TILE);
        int playerTileY = (int) (player.y / TILE);
        boolean inDungeon = false;
        for (int dx = -3; dx <= 3; dx++) for (int dy = -3; dy <= 3; dy++) {
            if (world.getBlock(playerTileX + dx, playerTileY + dy) == World.DUNGEON_BRICK) {
                inDungeon = true; break;
            }
        }
        if (inDungeon && !wasInDungeon) {
            addChatMessage("⚔ Вы вошли в данж!", new Color(180, 120, 255));
            wasInDungeon = true;
        } else if (!inDungeon && wasInDungeon) {
            wasInDungeon = false;
        }

        for (WorkBlock wb : world.workBlocks) {
            if (wb.type == World.FURNACE) {
                int before = wb.getResultCount();
                wb.tickFurnace();
                if (wb.getResultCount() > before) unlock("smelt");
            }
        }

        for (Iterator<Monster> it = monsters.iterator(); it.hasNext();) {
            Monster m = it.next();
            m.update(player, world, monsters);
            if (m.dead) it.remove();
        }

        for (Villager v : villagers) v.update(world);
        for (PeacefulMob pm : peacefulMobs) pm.update(player, world);

        // Спавн боссов
        boolean isHostOrSolo = (mp == null) || mp.isHost();
        if (isHostOrSolo) {
            if (activeBoss == null && !isNight() && gameTime > DAY_LENGTH * 1.5 && !bossDefeated(BOSS_SLIME)) spawnBoss(BOSS_SLIME);
            if (activeBoss == null && isNight() && gameTime > DAY_LENGTH * 2.5 && !bossDefeated(BOSS_EYE)) spawnBoss(BOSS_EYE);
            if (activeBoss == null && player.y / TILE > world.getHeight() * 0.85 && !bossDefeated(BOSS_HELL)) spawnBoss(BOSS_HELL);
        }
        // Ночной спавн — только у хоста
        boolean night = isNight();
        if (night && isHostOrSolo) {
            monsterSpawnCooldown--;
            if (monsterSpawnCooldown <= 0 && monsters.size() < 15) {
                spawnMonsterNearPlayer();
                monsterSpawnCooldown = 60 + new Random().nextInt(120);
            }
        }
        // Мирные мобы днём
        if (!isNight() && peacefulMobs.size() < 40 && gameTime % 200 == 0) {
            int mx = (int) ((player.x / TILE) + (new Random().nextInt(40) - 20));
            if (mx > 10 && mx < world.getWidth() - 10) {
                int my = world.findSurface(mx) - 2;
                if (world.getBlock(mx, my) == World.AIR) peacefulMobs.add(new PeacefulMob(mx * TILE, my * TILE, new Random().nextInt(4)));
            }
        }

        for (Iterator<FloatingText> it = floaters.iterator(); it.hasNext();) {
            FloatingText ft = it.next();
            ft.y -= 0.5;
            ft.life--;
            if (ft.life <= 0) it.remove();
        }

        // дропы
        for (Iterator<DroppedItem> it = droppedItems.iterator(); it.hasNext();) {
            DroppedItem d = it.next();
            d.tick(world);
            if (d.lifetime <= 0) { it.remove(); continue; }
            // подбор игроком
            if (d.pickupDelay == 0) {
                double dx = player.x - d.x, dy = player.y - d.y;
                if (dx * dx + dy * dy < 40 * 40) {
                    addToInventory(d.stack);
                    floaters.add(new FloatingText("+" + d.stack.count + " " + World.blockName(d.stack.id),
                            d.x, d.y - 20, new Color(120, 255, 120)));
                    Sound.play(Sound.TRADE);
                    it.remove();
                }
            }
        }

        if (mouseDown && !inventoryOpen && digX >= 0) continueDigging();
        else { digProgress = 0; digX = -1; }

        // Урон от лавы
        int pxT = (int) ((player.x + Player.W / 2) / TILE);
        int pyT = (int) ((player.y + Player.H / 2) / TILE);
        int lvl = world.getLiquid(pxT, pyT);
        if (lvl >= 8 && player.hurtCooldown == 0 && !player.godMode) {
            player.hp -= 15;
            player.hurtCooldown = 30;
            Sound.play(Sound.HURT);
            floaters.add(new FloatingText("-15 (лава)", player.x, player.y - 20, new Color(255, 100, 50)));
        }

        if (player.hp <= 0 && state == GameState.PLAYING) {
            state = GameState.DEAD;
            Sound.play(Sound.DEATH);
            addChatMessage("Ты умер!", new Color(255, 100, 100));
        }
        if (Modules.HUNGER_SYSTEM && player.hunger < 20 && !isNight()) {
            player.hunger += 0.02;
            if (player.hunger > player.maxHunger) player.hunger = player.maxHunger;
        }
        ModManager.tick();
    }

    private void checkFallDamage() {
        if (!Modules.FALL_DAMAGE || player == null) return;

        if (player.onGround) {
            if (player.wasInAir) {
                double fallDist = (player.fallStartY - player.y) / TILE;
                if (fallDist > 4.0 && !player.godMode) {
                    int dmg = (int) ((fallDist - 4.0) * 8);
                    if (dmg > 0) {
                        player.hp -= dmg;
                        player.hurtCooldown = 30;
                        floaters.add(new FloatingText("-" + dmg + " HP", player.x, player.y - 20, new Color(255, 80, 80)));
                        Sound.play(Sound.HURT);
                    }
                }
                player.wasInAir = false;
                player.fallStartY = player.y;
            }
        } else {
            // В воздухе — запоминаем только первую точку отрыва
            if (!player.wasInAir) {
                player.fallStartY = player.y;
                player.wasInAir = true;
            } else {
                // Обновляем верхнюю точку, если игрок поднялся выше
                if (player.y < player.fallStartY) {
                    player.fallStartY = player.y;
                }
            }
        }
    }

    private boolean isNight() { return (gameTime % DAY_LENGTH) / (double) DAY_LENGTH > 0.5; }
    private double dayProgress() { return (gameTime % DAY_LENGTH) / (double) DAY_LENGTH; }

    private void spawnMonsterNearPlayer() {
        Random rnd = new Random();
        int side = rnd.nextBoolean() ? 1 : -1;
        int dist = 15 + rnd.nextInt(10);
        double mx = player.x + side * dist * TILE;
        double my = player.y - rnd.nextInt(3) * TILE;
        int tx = (int) (mx / TILE);
        int ty = (int) (my / TILE);
        for (int i = 0; i < 20; i++) if (ty + i < world.getHeight() && world.isSolid(tx, ty + i)) { my = (ty + i) * TILE - Monster.H; break; }
        if (tx < 2 || tx > world.getWidth() - 2) return;
        Monster mob = new Monster(mx, my, rnd.nextInt(3));
        if (mp != null && mp.isHost()) {
            mob.mpId = nextMobId++;
            MonsterSpawnPacket sp = new MonsterSpawnPacket();
            sp.id = mob.mpId; sp.type = mob.type;
            sp.x = mob.x; sp.y = mob.y;
            sp.hp = mob.hp; sp.maxHp = mob.maxHp;
            sp.isBoss = mob.isBoss;
            sp.bossType = mob.bossType;
            mp.send(sp);
        }
        monsters.add(mob);
    }

    private void addToInventory(ItemStack stack) {
        for (int i = 0; i < inventory.length; i++) if (inventory[i] != null && inventory[i].id == stack.id && inventory[i].count < 999) { inventory[i].count += stack.count; return; }
        for (int i = 0; i < inventory.length; i++) if (inventory[i] == null) { inventory[i] = stack.copy(); return; }
    }

    private void addXp(int amount) {
        xp += amount;
        while (xp >= xpToNext) {
            xp -= xpToNext;
            xpLevel++;
            xpToNext = 20 + xpLevel * 10;
            if (xpLevel >= 5) unlock("level5");
        }
    }

    private int countItem(int id) {
        int n = 0;
        for (ItemStack s : inventory) if (s != null && s.id == id) n += s.count;
        return n;
    }

    private void addChatMessage(String text, Color color) {
        chatLog.add(new ChatMessage(text, color, System.currentTimeMillis()));
        if (chatLog.size() > 100) chatLog.remove(0);
    }

    private void startDigging(int wx, int wy) {
        int block = world.getBlock(wx, wy);
        if (block == World.AIR) return;
        double pdx = wx * TILE - player.x;
        double pdy = wy * TILE - player.y;
        if (pdx * pdx + pdy * pdy > (6 * TILE) * (6 * TILE)) return;
        if (block == World.CHEST || block == World.FURNACE || block == World.WORKBENCH || block == World.CRAFT_TABLE) return;
        digX = wx; digY = wy; digProgress = 0;
        ItemStack held = inventory[selectedSlot];
        int hardness = ToolUtil.getBlockHardness(block);
        int baseTicks = hardness * 10;
        int power = ToolUtil.getToolPower(held) + ToolUtil.getToolBonus(held, block);
        power += Enchant.getLevel(held, Enchant.EFFICIENCY) * 2;
        if (power < 1) power = 1;
        digRequired = Math.max(3, baseTicks / power);
        if (ToolUtil.isWrongTool(held, block)) digRequired *= 3;
    }

    private void continueDigging() {
        int block = world.getBlock(digX, digY);
        if (block == World.AIR) { digX = -1; digProgress = 0; return; }
        digProgress++;
        if (digProgress >= digRequired) {
            world.setBlock(digX, digY, World.AIR);
            ModManager.blockBreak(digX, digY, block);
            if (mode == GameMode.SURVIVAL) {
                ItemStack held = inventory[selectedSlot];
                int fortune = Enchant.getLevel(held, Enchant.FORTUNE);
                int extra = fortune > 0 ? (new Random().nextInt(fortune + 1)) : 0;
                if (block == World.GOLD) addToInventory(ItemStack.of(World.COIN_GOLD, 3));
                else if (block == World.DIAMOND) addToInventory(ItemStack.of(World.COIN_GOLD, 5));
                else if (block == World.IRON) addToInventory(ItemStack.of(World.COIN_GOLD, 1));
                addToInventory(ItemStack.of(block, 1 + extra));
                addXp(1);
            }
            if (mp != null) mp.sendBlockChange(digX, digY, World.AIR);
            Sound.play(Sound.MINE);
            unlock("first_block");
            digX = -1; digProgress = 0;
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        if (screenBuffer == null) {
            screenBuffer = new BufferedImage(SCREEN_W, SCREEN_H, BufferedImage.TYPE_INT_ARGB);
        }
        Graphics2D g2 = screenBuffer.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        switch (state) {
            case MENU: drawMenu(g2); break;
            case WORLD_SELECT: drawWorldSelect(g2); break;
            case WORLD_CREATE: drawWorldCreate(g2); break;
            case MULTIPLAYER: drawMultiplayer(g2); break;
            case LOADING: drawLoading(g2); break;
            case PLAYING: drawGame(g2); break;
            case PAUSED: drawGame(g2); drawPause(g2); break;
            case DEAD: drawGame(g2); drawDeath(g2); break;
            case ACHIEVEMENTS: drawAchievements(g2); break;
            case SETTINGS: drawSettings(g2); break;
            case CHANGELOG: drawChangelog(g2); break;
            case CHARACTER: drawCharacter(g2); break;
            case MODS: drawMods(g2); break;
            case LANGUAGE: drawLanguage(g2); break;
            case DATAPACKS: drawDatapacks(g2); break;
        }

        // файловый браузер — рисуем В БУФЕР, до dispose
        if (fileBrowserOpen) {
            drawFileBrowser(g2);
        }

        g2.dispose();

        int panelW = getWidth();
        int panelH = getHeight();
        if (panelW <= 0 || panelH <= 0) return;

        Graphics2D gOut = (Graphics2D) g;
        gOut.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        // заполняем весь экран (без letterbox)
        gOut.drawImage(screenBuffer, 0, 0, panelW, panelH, null);
    }

    private void drawCharacter(Graphics2D g) {
        drawPixelBackground(g);
        g.setFont(PixelFont.font(42, Font.BOLD));
        drawCenteredWithPixelShadow(g, "ПЕРСОНАЖ", SCREEN_W / 2, 50, new Color(255, 220, 100));

        if (player != null) {
            charArmorHelmet = player.armorHelmet;
            charArmorChest  = player.armorChest;
            charArmorLegs   = player.armorLegs;
            charArmorBoots  = player.armorBoots;
        }

        // ===== превью игрока =====
        int W = 24, H = 34;
        int previewScale = 3;
        int ppX = SCREEN_W / 2 - (W * previewScale) / 2;
        int ppY = 100;

        g.setColor(new Color(0, 0, 0, 60));
        g.fillRect(ppX - 10, ppY + H * previewScale, W * previewScale + 20, 6);

        if (skinImage != null) {
            g.drawImage(skinImage, ppX, ppY, W * previewScale, H * previewScale, null);
        } else {
            g.setColor(charPantsColor);
            g.fillRect(ppX + 5 * previewScale, ppY + (H - 10) * previewScale, 5 * previewScale, 10 * previewScale);
            g.fillRect(ppX + (W - 10) * previewScale, ppY + (H - 10) * previewScale, 5 * previewScale, 10 * previewScale);
            g.setColor(charShirtColor);
            g.fillRect(ppX + 3 * previewScale, ppY + 14 * previewScale, (W - 6) * previewScale, (H - 22) * previewScale);
            if (charArmorChest != 0) {
                g.setColor(armorColor(charArmorChest));
                g.fillRect(ppX + 3 * previewScale, ppY + 14 * previewScale, (W - 6) * previewScale, (H - 22) * previewScale);
            }
            g.setColor(charSkinColor);
            g.fillRect(ppX - 1 * previewScale, ppY + 16 * previewScale, 4 * previewScale, 12 * previewScale);
            g.fillRect(ppX + (W - 3) * previewScale, ppY + 16 * previewScale, 4 * previewScale, 12 * previewScale);
            g.fillRect(ppX + 3 * previewScale, ppY, (W - 6) * previewScale, 14 * previewScale);
            g.setColor(charHairColor);
            if (charHairStyle == 0) {
                g.fillRect(ppX + 3 * previewScale, ppY, (W - 6) * previewScale, 4 * previewScale);
                g.fillRect(ppX + 3 * previewScale, ppY, 3 * previewScale, 8 * previewScale);
                g.fillRect(ppX + (W - 6) * previewScale, ppY, 3 * previewScale, 8 * previewScale);
            } else if (charHairStyle == 1) {
                g.fillRect(ppX + 3 * previewScale, ppY, (W - 6) * previewScale, 4 * previewScale);
                g.fillRect(ppX + 3 * previewScale, ppY, 3 * previewScale, 14 * previewScale);
                g.fillRect(ppX + (W - 6) * previewScale, ppY, 3 * previewScale, 14 * previewScale);
            }
            if (charArmorHelmet != 0) {
                g.setColor(armorColor(charArmorHelmet));
                g.fillRect(ppX + 2 * previewScale, ppY - 2 * previewScale, (W - 4) * previewScale, 8 * previewScale);
            }
            if (charArmorBoots != 0) {
                g.setColor(armorColor(charArmorBoots));
                g.fillRect(ppX + 4 * previewScale, ppY + (H - 4) * previewScale, 6 * previewScale, 4 * previewScale);
                g.fillRect(ppX + (W - 10) * previewScale, ppY + (H - 4) * previewScale, 6 * previewScale, 4 * previewScale);
            }
            g.setColor(Color.WHITE);
            g.fillRect(ppX + 9 * previewScale, ppY + 6 * previewScale, 4 * previewScale, 4 * previewScale);
            g.fillRect(ppX + 15 * previewScale, ppY + 6 * previewScale, 4 * previewScale, 4 * previewScale);
        }

        // ===== палитры =====
        Color[] palette = {
            new Color(240, 200, 160), new Color(200, 150, 110), new Color(140, 90, 60),
            new Color(80, 50, 30),    new Color(240, 240, 240), new Color(200, 200, 210),
            new Color(80, 110, 200),  new Color(200, 60, 60),   new Color(60, 160, 80),
            new Color(255, 220, 60),  new Color(150, 80, 180),  new Color(30, 30, 30)
        };
        String[] labels = {"Кожа", "Рубашка", "Штаны", "Волосы"};
        Color[] current = {charSkinColor, charShirtColor, charPantsColor, charHairColor};

        int startY = 250;
        for (int row = 0; row < 4; row++) {
            int ry = startY + row * 60;
            g.setFont(PixelFont.font(14, Font.BOLD));
            g.setColor(Color.WHITE);
            g.drawString(labels[row], 80, ry + 14);
            for (int i = 0; i < palette.length; i++) {
                int cx = 200 + i * 45, cy = ry;
                boolean sel = current[row].equals(palette[i]);
                boolean hover = mouseX > cx && mouseX < cx + 36 && mouseY > cy && mouseY < cy + 36;
                g.setColor(sel ? Color.WHITE : (hover ? new Color(200,200,200) : new Color(100,100,100)));
                g.drawRect(cx - 2, cy - 2, 40, 40);
                g.setColor(palette[i]);
                g.fillRect(cx, cy, 36, 36);
            }
        }

        // ===== причёска =====
        int hairY = startY + 4 * 60 + 10;
        g.setFont(PixelFont.font(14, Font.BOLD));
        g.setColor(Color.WHITE);
        g.drawString("Причёска", 80, hairY + 14);
        String[] hairStyles = {"Короткие", "Длинные", "Лысый"};
        for (int i = 0; i < 3; i++) {
            int cx = 200 + i * 130, cy = hairY;
            boolean sel = charHairStyle == i;
            drawPixelButton(g, hairStyles[i], cx, cy, 120, 36,
                mouseX > cx && mouseX < cx + 120 && mouseY > cy && mouseY < cy + 36);
            if (sel) {
                g.setColor(Color.YELLOW);
                g.drawRect(cx - 2, cy - 2, 124, 40);
            }
        }

        // ===== кнопки внизу =====
        int bottomY = SCREEN_H - 70;
        int btnH = 50;
        int gap = 20;
        int totalW = 300 + 200 + 200 + gap * 2;
        int startX = (SCREEN_W - totalW) / 2;

        int loadX = startX;
        drawPixelButton(g, skinImage == null ? "Загрузить скин" : "Сменить скин",
            loadX, bottomY, 300, btnH,
            mouseX > loadX && mouseX < loadX + 300 && mouseY > bottomY && mouseY < bottomY + btnH);

        if (skinImage != null) {
            int clearX = startX + 300 + gap;
            drawPixelButton(g, "Убрать скин", clearX, bottomY, 200, btnH,
                mouseX > clearX && mouseX < clearX + 200 && mouseY > bottomY && mouseY < bottomY + btnH);
        }

        int backX = startX + 300 + (skinImage != null ? gap + 200 + gap : gap);
        drawPixelButton(g, "Назад [Esc]", backX, bottomY, 200, btnH,
            mouseX > backX && mouseX < backX + 200 && mouseY > bottomY && mouseY < bottomY + btnH);

        // ===== меню выбора скина (поверх) =====
        if (skinMenuOpen) drawSkinMenu(g);
    }

    private void drawSkinMenu(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 200));
        g.fillRect(0, 0, SCREEN_W, SCREEN_H);

        int panelW = 760, panelH = 620;
        int panelX = (SCREEN_W - panelW) / 2, panelY = (SCREEN_H - panelH) / 2;
        drawPixelPanel(g, panelX, panelY, panelW, panelH);

        // заголовок
        g.setFont(PixelFont.font(26, Font.BOLD));
        g.setColor(new Color(0, 0, 0));
        g.drawString("ВЫБОР СКИНА", panelX + 22, panelY + 34);
        g.setColor(new Color(255, 220, 100));
        g.drawString("ВЫБОР СКИНА", panelX + 20, panelY + 32);

        // путь к папке
        g.setFont(PixelFont.font(12, Font.PLAIN));
        g.setColor(new Color(160, 180, 210));
        g.drawString("Папка: " + SKIN_DIR.getAbsolutePath(), panelX + 20, panelY + 60);

        // подсказка
        g.setFont(PixelFont.font(13, Font.BOLD));
        g.setColor(new Color(255, 240, 150));
        g.drawString("Положи любой .png в папку /skin, чтобы он появился здесь", panelX + 20, panelY + 84);

        // кнопка «Обновить»
        int refX = panelX + panelW - 200, refY = panelY + 50;
        boolean refHover = mouseX > refX && mouseX < refX + 180 && mouseY > refY && mouseY < refY + 40;
        drawPixelButton(g, "Обновить", refX, refY, 180, 40, refHover);

        // ==== список скинов ====
        int listX = panelX + 20, listY = panelY + 110;
        int listW = panelW - 40, listH = panelH - 190;
        g.setColor(new Color(0, 0, 0, 150));
        g.fillRect(listX, listY, listW, listH);
        g.setColor(new Color(100, 100, 120));
        g.drawRect(listX, listY, listW, listH);

        if (skinFiles.isEmpty()) {
            g.setFont(PixelFont.font(16, Font.BOLD));
            g.setColor(new Color(200, 200, 220));
            drawCentered(g, "Скинов нет", listX + listW / 2, listY + listH / 2 - 20);

            g.setFont(PixelFont.font(12, Font.PLAIN));
            g.setColor(new Color(140, 140, 170));
            drawCentered(g, "Положи .png в " + SKIN_DIR.getAbsolutePath(), listX + listW / 2, listY + listH / 2 + 10);
        } else {
            int itemH = 70;
            int visible = listH / itemH;
            int maxScroll = Math.max(0, skinFiles.size() - visible);
            skinScroll = Math.max(0, Math.min(maxScroll, skinScroll));

            for (int i = 0; i < visible && i + skinScroll < skinFiles.size(); i++) {
                File f = skinFiles.get(i + skinScroll);
                int y = listY + i * itemH;
                int idx = i + skinScroll;
                boolean hover = mouseX > listX + 4 && mouseX < listX + listW - 4
                    && mouseY > y + 2 && mouseY < y + itemH - 4;
                boolean selected = skinSelected == idx;
                boolean active = skinImage != null && skinImage == loadCachedImage(f);

                g.setColor(selected ? new Color(120, 90, 40, 220)
                    : (hover ? new Color(60, 60, 80, 220) : new Color(40, 40, 55, 180)));
                g.fillRect(listX + 4, y + 2, listW - 8, itemH - 4);
                if (selected) {
                    g.setColor(new Color(255, 220, 100));
                    g.drawRect(listX + 4, y + 2, listW - 8, itemH - 4);
                }
                if (active) {
                    g.setColor(new Color(120, 255, 120));
                    g.drawRect(listX + 6, y + 4, listW - 12, itemH - 8);
                }

                // превью
                try {
                    BufferedImage thumb = loadCachedImage(f);
                    if (thumb != null) {
                        g.drawImage(thumb, listX + 14, y + 8, 56, 56, null);
                    }
                } catch (Exception ignored) {}

                // имя
                g.setFont(PixelFont.font(16, Font.BOLD));
                g.setColor(Color.WHITE);
                String name = f.getName();
                g.drawString(name, listX + 84, y + 28);

                // размер
                g.setFont(PixelFont.font(11, Font.PLAIN));
                g.setColor(new Color(160, 160, 180));
                long size = f.length();
                String sizeStr = size < 1024 ? size + " B" : (size / 1024) + " KB";
                g.drawString(sizeStr, listX + 84, y + 48);

                // «активен»
                if (active) {
                    g.setFont(PixelFont.font(12, Font.BOLD));
                    g.setColor(new Color(120, 255, 120));
                    g.drawString("✓ активен", listX + listW - 130, y + 28);
                }
            }

            // полоса прокрутки
            if (maxScroll > 0) {
                int barX = listX + listW - 8;
                int barH = listH;
                g.setColor(new Color(50, 50, 70));
                g.fillRect(barX, listY, 8, barH);
                int thumbH = Math.max(20, barH * visible / skinFiles.size());
                int thumbY = listY + (barH - thumbH) * skinScroll / maxScroll;
                g.setColor(new Color(160, 160, 200));
                g.fillRect(barX, thumbY, 8, thumbH);
            }
        }

        // ==== кнопки внизу ====
        int btnY = panelY + panelH - 60;
        int backX = panelX + 20;
        drawPixelButton(g, "Назад [Esc]", backX, btnY, 200, 44,
            mouseX > backX && mouseX < backX + 200 && mouseY > btnY && mouseY < btnY + 44);

        if (skinImage != null) {
            int clearX = panelX + 240;
            drawPixelButton(g, "Убрать скин", clearX, btnY, 200, 44,
                mouseX > clearX && mouseX < clearX + 200 && mouseY > btnY && mouseY < btnY + 44);
        }
    }

    private final java.util.Map<String, BufferedImage> skinCache = new java.util.HashMap<>();

    private BufferedImage loadCachedImage(File f) {
        String key = f.getAbsolutePath() + "_" + f.lastModified();
        BufferedImage img = skinCache.get(key);
        if (img != null) return img;
        try {
            img = javax.imageio.ImageIO.read(f);
            if (img != null) {
                if (skinCache.size() > 30) skinCache.clear();
                skinCache.put(key, img);
            }
        } catch (Exception ignored) {}
        return img;
    }

    private static Color armorColor(int id) {
        if (id == World.LEATHER_HELMET || id == World.LEATHER_CHEST || id == World.LEATHER_LEGS || id == World.LEATHER_BOOTS)
            return new Color(140, 90, 50);
        if (id == World.GOLD_HELMET || id == World.GOLD_CHEST || id == World.GOLD_LEGS || id == World.GOLD_BOOTS)
            return new Color(255, 215, 60);
        if (id == World.COPPER_HELMET || id == World.COPPER_CHEST || id == World.COPPER_LEGS || id == World.COPPER_BOOTS)
            return new Color(200, 120, 60);
        if (id == World.IRON_HELMET || id == World.IRON_CHEST || id == World.IRON_LEGS || id == World.IRON_BOOTS)
            return new Color(200, 200, 210);
        if (id == World.DIAMOND_HELMET || id == World.DIAMOND_CHEST || id == World.DIAMOND_LEGS || id == World.DIAMOND_BOOTS)
            return new Color(150, 240, 250);
        return Color.GRAY;
    }

    private void drawPixelBackground(Graphics2D g) {
        GradientPaint gp = new GradientPaint(0, 0, new Color(15, 25, 60), 0, SCREEN_H, new Color(5, 8, 20));
        g.setPaint(gp);
        g.fillRect(0, 0, SCREEN_W, SCREEN_H);
        long t = System.currentTimeMillis() / 300;
        Random rnd = new Random(12345);
        for (int i = 0; i < 100; i++) {
            int sx = rnd.nextInt(SCREEN_W);
            int sy = rnd.nextInt(SCREEN_H / 2);
            int bright = ((int) (t + i) % 4 == 0) ? 255 : 180;
            g.setColor(new Color(bright, bright, bright, 200));
            g.fillRect(sx, sy, 2, 2);
        }
    }

    private void drawPixelButton(Graphics2D g, String text, int x, int y, int w, int h, boolean hover) {
        drawPixelButtonWithIcon(g, text, x, y, w, h, hover, null);
    }

    private void drawPixelButtonWithIcon(Graphics2D g, String text, int x, int y, int w, int h, boolean hover, BufferedImage icon) {
        // внешняя тень
        g.setColor(new Color(0, 0, 0, 220));
        g.fillRect(x - 3, y - 3, w + 6, h + 6);

        // рамка
        Color border = hover ? new Color(255, 240, 130) : new Color(140, 140, 170);
        g.setColor(border);
        g.fillRect(x - 2, y - 2, w + 4, h + 4);

        // подсветка сверху
        g.setColor(hover ? new Color(255, 255, 200, 200) : new Color(200, 200, 230, 150));
        g.fillRect(x - 1, y - 1, w + 2, 1);
        g.fillRect(x - 1, y - 1, 1, h + 2);

        // тень снизу
        g.setColor(new Color(20, 20, 30, 220));
        g.fillRect(x - 1, y + h, w + 2, 1);
        g.fillRect(x + w, y - 1, 1, h + 2);

        // заливка (градиент камень→дерево)
        Color top = hover ? new Color(110, 140, 200) : new Color(70, 90, 130);
        Color bot = hover ? new Color(50, 80, 150)  : new Color(30, 45, 80);
        for (int i = 0; i < h; i++) {
            float f = i / (float) h;
            int r = (int) (top.getRed() * (1 - f) + bot.getRed() * f);
            int gr = (int) (top.getGreen() * (1 - f) + bot.getGreen() * f);
            int b = (int) (top.getBlue() * (1 - f) + bot.getBlue() * f);
            g.setColor(new Color(r, gr, b));
            g.fillRect(x, y + i, w, 1);
        }

        // блик
        g.setColor(new Color(255, 255, 255, 60));
        g.fillRect(x, y, w, 2);

        // иконка
        int iconOffset = 0;
        if (icon != null) {
            g.drawImage(icon, x + 10, y + (h - 28) / 2, 28, 28, null);
            iconOffset = 30;
        }

        // текст
        g.setFont(PixelFont.font(18, Font.BOLD));
        FontMetrics fm = g.getFontMetrics();
        int tx = x + iconOffset + (w - iconOffset - fm.stringWidth(text)) / 2;
        int ty = y + (h + fm.getAscent()) / 2 - 4;
        g.setColor(new Color(0, 0, 0, 220));
        g.drawString(text, tx + 2, ty + 2);
        g.setColor(hover ? new Color(255, 255, 200) : Color.WHITE);
        g.drawString(text, tx, ty);
    }

    private void drawPixelPanel(Graphics2D g, int x, int y, int w, int h) {
        int a = (int) (255 * panelFade);

        // внешняя тень
        g.setColor(new Color(0, 0, 0, (int)(220 * panelFade)));
        g.fillRect(x - 6, y - 6, w + 12, h + 12);

        // рамка (камень)
        g.setColor(new Color(70, 70, 90, a));
        g.fillRect(x - 4, y - 4, w + 8, h + 8);

        // подсветка сверху-слева
        g.setColor(new Color(160, 160, 190, a));
        g.fillRect(x - 3, y - 3, w + 6, 2);
        g.fillRect(x - 3, y - 3, 2, h + 6);

        // тень снизу-справа
        g.setColor(new Color(30, 30, 45, a));
        g.fillRect(x - 3, y + h + 1, w + 6, 2);
        g.fillRect(x + w + 1, y - 3, 2, h + 6);

        // фон (дерево)
        g.setColor(new Color(45, 32, 20, a));
        g.fillRect(x, y, w, h);

        // внутренняя тень
        g.setColor(new Color(20, 15, 10, (int)(120 * panelFade)));
        g.fillRect(x, y, w, 2);
        g.fillRect(x, y, 2, h);
    }

    private void drawChangelog(Graphics2D g) {
        drawPixelBackground(g);
        g.setFont(PixelFont.font(42, Font.BOLD));
        drawCenteredWithPixelShadow(g, "ЧТО НОВОГО", SCREEN_W / 2, 60, new Color(255, 220, 100));
        g.setFont(PixelFont.font(14, Font.PLAIN));
        int startY = 120;
        int lineH = 22;
        int visibleLines = (SCREEN_H - startY - 100) / lineH;
        int maxScroll = Math.max(0, CHANGELOG.length - visibleLines);
        changelogScroll = Math.max(0, Math.min(maxScroll, changelogScroll));
        for (int i = 0; i < visibleLines && i + changelogScroll < CHANGELOG.length; i++) {
            String line = CHANGELOG[i + changelogScroll];
            int y = startY + i * lineH;
            if (line.startsWith("===")) { g.setColor(new Color(255, 220, 100)); g.setFont(PixelFont.font(16, Font.BOLD)); }
            else if (line.startsWith("+")) { g.setColor(new Color(120, 255, 120)); g.setFont(PixelFont.font(14, Font.PLAIN)); }
            else { g.setColor(new Color(200, 200, 220)); g.setFont(PixelFont.font(14, Font.PLAIN)); }
            g.drawString(line, 80, y);
        }
        if (maxScroll > 0) {
            int barX = SCREEN_W - 30;
            int barY = startY;
            int barH = visibleLines * lineH;
            g.setColor(new Color(80, 80, 100));
            g.fillRect(barX, barY, 8, barH);
            int thumbH = Math.max(20, barH * visibleLines / CHANGELOG.length);
            int thumbY = barY + (barH - thumbH) * changelogScroll / maxScroll;
            g.setColor(new Color(200, 200, 220));
            g.fillRect(barX, thumbY, 8, thumbH);
        }
        drawPixelButton(g, "Назад [Esc]", SCREEN_W / 2 - 150, SCREEN_H - 70, 300, 50, mouseY > SCREEN_H - 70 && mouseY < SCREEN_H - 20 && mouseX > SCREEN_W / 2 - 150 && mouseX < SCREEN_W / 2 + 150);
        g.setFont(PixelFont.font(11, Font.PLAIN));
        g.setColor(new Color(160, 160, 180));
    }

    private void drawMenu(Graphics2D g) {
        drawPixelBackground(g);
        g.setFont(PixelFont.font(72, Font.BOLD));
        drawCenteredWithPixelShadow(g, Lang.t("menu.title"), SCREEN_W / 2, 110, new Color(255, 220, 80));
        g.setFont(PixelFont.font(20, Font.BOLD));
        drawCenteredWithPixelShadow(g, Lang.t("menu.subtitle"), SCREEN_W / 2, 145, new Color(180, 220, 255));

        int btnW = 280;
        int btnH = 46;
        int gapX = 20;
        int gapY = 12;

        int totalRowW = btnW * 2 + gapX;
        int rowStartX = (SCREEN_W - totalRowW) / 2;

        int topX = rowStartX;
        int topW = totalRowW;
        int topY = 200;

        boolean topHover = mouseX > topX && mouseX < topX + topW && mouseY > topY && mouseY < topY + btnH;
        drawPixelButtonWithIcon(g, Lang.t("menu.single"), topX, topY, topW, btnH, topHover, Textures.get(World.GRASS));

        String[][] rows = {
            { Lang.t("menu.multiplayer"), Lang.t("menu.changelog") },
            { Lang.t("menu.settings"),    Lang.t("menu.exit") }
        };
        BufferedImage[][] rowIcons = {
            { Textures.get(World.CHEST),      Textures.get(World.SIGN) },
            { Textures.get(World.WORKBENCH),  Textures.get(World.STONE) }
        };

        int firstRowY = topY + btnH + gapY + 16;
        for (int r = 0; r < rows.length; r++) {
            int rowY = firstRowY + r * (btnH + gapY);
            for (int c = 0; c < 2; c++) {
                int bx = rowStartX + c * (btnW + gapX);
                boolean hover = mouseX > bx && mouseX < bx + btnW && mouseY > rowY && mouseY < rowY + btnH;
                drawPixelButtonWithIcon(g, rows[r][c], bx, rowY, btnW, btnH, hover, rowIcons[r][c]);
            }
        }

        g.setColor(new Color(200, 200, 200));
        g.setFont(PixelFont.font(12, Font.PLAIN));
    }

    private void drawWorldSelect(Graphics2D g) {
        drawPixelBackground(g);
        g.setFont(PixelFont.font(42, Font.BOLD));
        drawCenteredWithPixelShadow(g, Lang.t("world.select"), SCREEN_W / 2, 60, new Color(255, 220, 80));
        int listX = 60, listY = 120, itemH = 60, listW = 520;
        if (worldSaves.isEmpty()) {
            g.setColor(new Color(200, 200, 220));
            g.setFont(PixelFont.font(18, Font.PLAIN));
            g.drawString(Lang.t("world.empty"), listX + 20, listY + 40);
        }
        for (int i = 0; i < Math.min(worldSaves.size(), 6); i++) {
            int y = listY + i * itemH;
            WorldSave ws = worldSaves.get(i);
            boolean sel = i == selectedWorldIndex;
            boolean hover = mouseY > y && mouseY < y + itemH - 6 && mouseX > listX && mouseX < listX + listW;
            g.setColor(sel ? new Color(120, 90, 40, 220) : (hover ? new Color(70, 60, 50, 200) : new Color(40, 35, 30, 200)));
            g.fillRect(listX, y, listW, itemH - 6);
            g.setColor(sel ? new Color(255, 220, 100) : new Color(120, 90, 60));
            g.drawRect(listX, y, listW, itemH - 6);
            g.setColor(sel ? new Color(255, 255, 200) : Color.WHITE);
            g.setFont(PixelFont.font(18, Font.BOLD));
            g.drawString((sel ? "> " : "  ") + ws.name, listX + 15, y + 24);
            g.setColor(new Color(180, 180, 200));
            g.setFont(PixelFont.font(12, Font.PLAIN));
            g.drawString(Lang.t("world.size") + ": " + ws.sizeW + "×" + ws.sizeH + "  ·  " + ws.dateStr, listX + 20, y + 44);
        }
        drawPixelButton(g, Lang.t("world.new"), 60, 520, 250, 50, mouseY > 520 && mouseY < 570 && mouseX > 60 && mouseX < 310);
        drawPixelButton(g, Lang.t("world.back"), 60, 580, 200, 50, mouseY > 580 && mouseY < 630 && mouseX > 60 && mouseX < 260);
        if (!worldSaves.isEmpty()) {
            drawPixelButton(g, Lang.t("world.play"), 330, 520, 250, 50, mouseY > 520 && mouseY < 570 && mouseX > 330 && mouseX < 580);
            drawPixelButton(g, Lang.t("world.delete"), 330, 580, 250, 50, mouseY > 580 && mouseY < 630 && mouseX > 330 && mouseX < 580);
        }
    }

    private void drawWorldCreate(Graphics2D g) {
        drawPixelBackground(g);
        g.setFont(PixelFont.font(42, Font.BOLD));
        drawCenteredWithPixelShadow(g, Lang.t("world.create"), SCREEN_W / 2, 100, new Color(255, 220, 80));
        g.setColor(Color.WHITE);
        g.setFont(PixelFont.font(18, Font.PLAIN));
        drawCentered(g, Lang.t("world.seed") + ":", SCREEN_W / 2, 210);
        int bx = SCREEN_W / 2 - 250;
        int by = 240;
        g.setColor(new Color(0, 0, 0, 220));
        g.fillRect(bx - 3, by - 3, 506, 56);
        g.setColor(typingSeed ? new Color(255, 240, 100) : new Color(150, 150, 180));
        g.drawRect(bx - 2, by - 2, 504, 54);
        g.setColor(new Color(30, 30, 50));
        g.fillRect(bx, by, 500, 50);
        g.setColor(Color.WHITE);
        g.setFont(PixelFont.font(22, Font.BOLD));
        String shown = inputSeed.isEmpty() ? "_" : inputSeed + (typingSeed ? "_" : "");
        g.drawString(shown, bx + 15, by + 33);
        drawPixelButton(g, Lang.t("world.create_btn"), SCREEN_W / 2 - 220, 380, 440, 55, mouseY > 380 && mouseY < 435 && mouseX > SCREEN_W / 2 - 220 && mouseX < SCREEN_W / 2 + 220);
        drawPixelButton(g, Lang.t("world.cancel"), SCREEN_W / 2 - 150, 460, 300, 50, mouseY > 460 && mouseY < 510 && mouseX > SCREEN_W / 2 - 150 && mouseX < SCREEN_W / 2 + 150);
        g.setColor(new Color(180, 200, 240));
        g.setFont(PixelFont.font(14, Font.PLAIN));
        drawCentered(g, Lang.t("world.hint"), SCREEN_W / 2, 570);
    }

    private void drawMultiplayer(Graphics2D g) {
        drawPixelBackground(g);
        g.setFont(PixelFont.font(42, Font.BOLD));
        drawCenteredWithPixelShadow(g, Lang.t("mp.title"), SCREEN_W / 2, 60, new Color(255, 220, 80));

        List<ServerList.Entry> servers = ServerList.load();
        g.setFont(PixelFont.font(16, Font.BOLD));
        g.setColor(Color.WHITE);
        g.drawString(Lang.t("mp.saved") + ":", 60, 130);

        if (servers.isEmpty()) {
            g.setFont(PixelFont.font(14, Font.PLAIN));
            g.setColor(new Color(150, 150, 170));
            g.drawString(Lang.t("mp.none"), 80, 170);
        } else {
            for (int i = 0; i < Math.min(servers.size(), 5); i++) {
                ServerList.Entry s = servers.get(i);
                int y = 160 + i * 50;
                boolean hover = mouseX > 60 && mouseX < 560 && mouseY > y && mouseY < y + 44;
                g.setColor(hover ? new Color(80, 70, 50, 220) : new Color(40, 35, 30, 200));
                g.fillRect(60, y, 500, 44);
                g.setColor(new Color(120, 90, 60));
                g.drawRect(60, y, 500, 44);
                g.setColor(Color.WHITE);
                g.setFont(PixelFont.font(16, Font.BOLD));
                g.drawString(s.name, 75, y + 20);
                g.setColor(new Color(180, 180, 200));
                g.setFont(PixelFont.font(11, Font.PLAIN));
                g.drawString(s.address + ":" + s.port, 75, y + 36);
                g.setFont(PixelFont.font(16, Font.BOLD));
                drawPixelButton(g, Lang.t("mp.join"), 470, y + 8, 80, 28, false);
            }
        }

        g.setFont(PixelFont.font(14, Font.PLAIN));
        g.setColor(Color.WHITE);
        g.drawString(Lang.t("mp.ip") + ": " + (typingMpAddress ? mpAddress + "_" : mpAddress), 60, 430);

        drawPixelButton(g, Lang.t("mp.add"), 60, 450, 240, 50,
            mouseX > 60 && mouseX < 300 && mouseY > 450 && mouseY < 500);
        drawPixelButton(g, Lang.t("mp.host"), 320, 450, 240, 50,
            mouseX > 320 && mouseX < 560 && mouseY > 450 && mouseY < 500);
        drawPixelButton(g, Lang.t("mp.back"), SCREEN_W / 2 - 150, SCREEN_H - 70, 300, 50,
            mouseY > SCREEN_H - 70 && mouseY < SCREEN_H - 20 && mouseX > SCREEN_W / 2 - 150 && mouseX < SCREEN_W / 2 + 150);

        g.setFont(PixelFont.font(11, Font.PLAIN));
        g.setColor(new Color(160, 180, 210));
        drawCentered(g, Lang.t("mp.hint"), SCREEN_W / 2, 540);
    }

    private void drawLoading(Graphics2D g) {
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, SCREEN_W, SCREEN_H);
        g.setColor(Color.WHITE);
        g.setFont(PixelFont.font(32, Font.BOLD));
        drawCentered(g, Lang.t("loading.title"), SCREEN_W / 2, SCREEN_H / 2 - 20);
        g.setFont(PixelFont.font(16, Font.PLAIN));
        g.setColor(new Color(180, 200, 240));
        drawCentered(g, Lang.t("loading.wait") + " " + mpAddress, SCREEN_W / 2, SCREEN_H / 2 + 30);
        int cx = SCREEN_W / 2, cy = SCREEN_H / 2 + 80;
        int dots = (int) (System.currentTimeMillis() / 300) % 4;
        for (int i = 0; i < 4; i++) {
            g.setColor(i <= dots ? Color.WHITE : new Color(80, 80, 100));
            g.fillRect(cx - 60 + i * 30, cy, 20, 20);
        }
    }

    private void drawGame(Graphics2D g) {
        if (world == null || player == null) return;
        if (world.getWidth() <= 10) { state = GameState.LOADING; return; }
        int camX = (int) player.cameraX;
        int camY = (int) player.cameraY;
        double t = dayProgress();
        Color skyTop, skyBot;
        if (t < 0.25) { skyTop = new Color(255, 140, 80); skyBot = new Color(255, 200, 140); }
        else if (t < 0.5) { skyTop = new Color(100, 170, 240); skyBot = new Color(180, 220, 255); }
        else if (t < 0.75) { skyTop = new Color(240, 110, 70); skyBot = new Color(200, 130, 130); }
        else { skyTop = new Color(10, 10, 40); skyBot = new Color(25, 25, 60); }
        g.setPaint(new GradientPaint(0, 0, skyTop, 0, SCREEN_H, skyBot));
        g.fillRect(0, 0, SCREEN_W, SCREEN_H);
        if (isNight()) {
            Random rnd = new Random(999);
            for (int i = 0; i < 60; i++) { g.setColor(new Color(255, 255, 255, 180)); g.fillRect(rnd.nextInt(SCREEN_W), rnd.nextInt(SCREEN_H / 2), 2, 2); }
        }
        int sunX = (int) (SCREEN_W * t * 2);
        if (sunX > SCREEN_W) sunX = SCREEN_W * 2 - sunX;
        int sunY = (int) (SCREEN_H * 0.15 + Math.sin(t * Math.PI * 2) * 100);
        if (isNight()) { g.setColor(new Color(240, 240, 220)); g.fillRect(sunX - 24, sunY, 48, 48); g.setColor(new Color(10, 10, 40)); g.fillRect(sunX - 8, sunY, 32, 48); }
        else { g.setColor(new Color(255, 240, 130)); g.fillRect(sunX - 24, sunY, 48, 48); g.setColor(new Color(255, 220, 80)); g.drawRect(sunX - 24, sunY, 48, 48); }

        int startX = Math.max(0, camX / TILE);
        int startY = Math.max(0, camY / TILE);
        int endX = Math.min(world.getWidth() - 1, (camX + SCREEN_W) / TILE + 1);
        int endY = Math.min(world.getHeight() - 1, (camY + SCREEN_H) / TILE + 1);

        // Фон
        for (int y = startY; y <= endY; y++) for (int x = startX; x <= endX; x++) {
            int bg = world.getBackground(x, y);
            if (bg == World.AIR || !Modules.SHOW_BACKGROUND) continue;
            g.drawImage(Textures.get(bg), x * TILE - camX, y * TILE - camY, null);
        }
        // Блоки
        for (int y = startY; y <= endY; y++) for (int x = startX; x <= endX; x++) {
            int b = world.getBlock(x, y);
            if (b == World.AIR) continue;
            g.drawImage(Textures.get(b), x * TILE - camX, y * TILE - camY, null);
        }
        // Жидкости
        for (int y = startY; y <= endY; y++) for (int x = startX; x <= endX; x++) {
            int lvl = world.getLiquid(x, y);
            if (lvl == 0) continue;
            int px = x * TILE - camX, py = y * TILE - camY;
            boolean isLava = lvl >= 8;
            int heightPx = (int) (TILE * (isLava ? 1.0 : lvl / 7.0));
            if (isLava) { g.setColor(new Color(255, 80, 20, 220)); g.fillRect(px, py + TILE - heightPx, TILE, heightPx); g.setColor(new Color(255, 180, 60, 180)); g.fillRect(px, py + TILE - heightPx, TILE, 3); }
            else { g.setColor(new Color(50, 120, 220, 180)); g.fillRect(px, py + TILE - heightPx, TILE, heightPx); g.setColor(new Color(150, 200, 255, 160)); g.fillRect(px, py + TILE - heightPx, TILE, 2); }
        }
        // Тени (ambient occlusion)
        for (int y = startY; y <= endY; y++) for (int x = startX; x <= endX; x++) {
            int b = world.getBlock(x, y);
            if (b == World.AIR) continue;
            int px = x * TILE - camX, py = y * TILE - camY;
            boolean airDown = world.getBlock(x, y + 1) == World.AIR;
            boolean airRight = world.getBlock(x + 1, y) == World.AIR;
            boolean airLeft = world.getBlock(x - 1, y) == World.AIR;
            boolean airUp = world.getBlock(x, y - 1) == World.AIR;
            if (airDown) for (int i = 0; i < 5; i++) { int a = 55 - i * 10; if (a <= 0) break; g.setColor(new Color(0, 0, 0, a)); g.fillRect(px, py + TILE - 5 + i, TILE, 1); }
            if (airRight) for (int i = 0; i < 4; i++) { int a = 45 - i * 10; if (a <= 0) break; g.setColor(new Color(0, 0, 0, a)); g.fillRect(px + TILE - 4 + i, py, 1, TILE); }
            if (airLeft) { g.setColor(new Color(0, 0, 0, 30)); g.fillRect(px, py, 3, TILE); }
            if (airUp) { g.setColor(new Color(0, 0, 0, 25)); g.fillRect(px, py, TILE, 3); }
        }
        boolean isNightTime = isNight();
        // Освещение
        for (int y = startY; y <= endY; y++) {
            for (int x = startX; x <= endX; x++) {
                int light = world.getLight(x, y);
                // Ночь: снаружи темно, в пещерах — всегда темно без света
                if (isNightTime && y < world.findSurface(x)) light = Math.max(0, light - 10);
                if (light >= 15) continue;
                int alpha = (15 - light) * 14; // 0..210
                if (alpha <= 0) continue;
                int px = x * TILE - camX;
                int py = y * TILE - camY;
                g.setColor(new Color(0, 0, 0, alpha));
                g.fillRect(px, py, TILE, TILE);
            }
        }

        for (DroppedItem d : droppedItems) d.draw(g, camX, camY);
        for (PeacefulMob pm : peacefulMobs) pm.draw(g, camX, camY);
        for (Villager v : villagers) v.draw(g, camX, camY);
        for (RemotePlayer rp : remotePlayers) rp.draw(g, camX, camY);
        for (Monster m : monsters) m.draw(g, camX, camY);
        player.draw(g, camX, camY);

        if (digX >= 0 && digProgress > 0) {
            int px = digX * TILE - camX, py = digY * TILE - camY;
            g.setColor(new Color(0, 0, 0, 180));
            g.fillRect(px + 4, py - 10, TILE - 8, 6);
            g.setColor(new Color(200, 255, 100));
            double ratio = Math.min(1.0, digProgress / (double) digRequired);
            g.fillRect(px + 4, py - 10, (int) ((TILE - 8) * ratio), 6);
        }

        g.setFont(PixelFont.font(12, Font.BOLD));
        for (FloatingText ft : floaters) {
            g.setColor(new Color(0, 0, 0, 220));
            g.drawString(ft.text, (int) (ft.x - camX) + 1, (int) (ft.y - camY) + 1);
            g.setColor(ft.color);
            g.drawString(ft.text, (int) (ft.x - camX), (int) (ft.y - camY));
        }

        int wx = (int) ((mouseX + camX) / TILE);
        int wy = (int) ((mouseY + camY) / TILE);
        int cx = wx * TILE - camX, cy = wy * TILE - camY;
        g.setColor(new Color(255, 255, 255, 220));
        for (int i = 0; i < TILE; i += 4) { g.fillRect(cx + i, cy, 2, 2); g.fillRect(cx + i, cy + TILE - 2, 2, 2); g.fillRect(cx, cy + i, 2, 2); g.fillRect(cx + TILE - 2, cy + i, 2, 2); }
        
        long now = System.currentTimeMillis();
        float dt = (now - lastAnimTime) / 1000f;
        lastAnimTime = now;

        panelFade = Math.min(1f, panelFade + dt * 4f);
        drawHUD(g);
        if (inventoryOpen) drawInventory(g);
        if (activeContainer != null) drawContainer(g);
        if (activeVillager != null) drawTrade(g);
        drawChat(g);
        if (creativePaletteOpen && mode == GameMode.CREATIVE) drawCreativePalette(g);

        if (draggedStack != null) {
            BufferedImage ic = Textures.get(draggedStack.id);
            g.drawImage(ic, mouseX - 20, mouseY - 20, 40, 40, null);
            if (draggedStack.count > 1) {
                g.setFont(PixelFont.font(13, Font.BOLD));
                g.setColor(Color.BLACK);
                g.drawString("" + draggedStack.count, mouseX + 4, mouseY + 20);
                g.setColor(Color.WHITE);
                g.drawString("" + draggedStack.count, mouseX + 3, mouseY + 19);
            }
        }
    }
    private void drawHUD(Graphics2D g) {
        int effectY = SCREEN_H - 80;
        g.setFont(PixelFont.font(11, Font.BOLD));
        if (player.strengthTimer > 0) { g.setColor(new Color(255, 100, 100)); g.drawString("STR " + (player.strengthTimer / 60) + "s", 12, effectY); effectY -= 16; }
        if (player.speedTimer > 0) { g.setColor(new Color(100, 255, 255)); g.drawString("SPD " + (player.speedTimer / 60) + "s", 12, effectY); effectY -= 16; }
        if (player.fireResistTimer > 0) { g.setColor(new Color(255, 200, 100)); g.drawString("FIRE " + (player.fireResistTimer / 60) + "s", 12, effectY); effectY -= 16; }
        if (player.nightVisionTimer > 0) { g.setColor(new Color(150, 150, 255)); g.drawString("NIGHT " + (player.nightVisionTimer / 60) + "s", 12, effectY); }

        int panelW = 240, panelH = 82;
        int panelX = 10, panelY = 10;
        g.setColor(new Color(0, 0, 0, 160));
        g.fillRect(panelX, panelY, panelW, panelH);
        g.setColor(new Color(200, 200, 220, 120));
        g.drawRect(panelX, panelY, panelW, panelH);

        int hearts = 10;
        double hpPerHeart = player.maxHp / (double) hearts;
        for (int i = 0; i < hearts; i++) {
            int hx = panelX + 10 + i * 21;
            int hy = panelY + 8;
            double hpInHeart = Math.max(0, Math.min(hpPerHeart, player.hp - i * hpPerHeart));
            drawPixelHeart(g, hx, hy, hpInHeart / hpPerHeart);
        }
        if (Modules.HUNGER_SYSTEM) {
            int hungerW = 200;
            int hungerX = panelX + 10;
            int hungerY = panelY + 34;
            g.setColor(new Color(0, 0, 0, 180));
            g.fillRect(hungerX - 1, hungerY - 1, hungerW + 2, 10);
            g.setColor(new Color(70, 45, 25));
            g.fillRect(hungerX, hungerY, hungerW, 8);
            g.setColor(new Color(210, 140, 50));
            int hFill = (int) (hungerW * (player.hunger / player.maxHunger));
            g.fillRect(hungerX, hungerY, hFill, 8);
            g.setColor(new Color(255, 200, 120));
            g.fillRect(hungerX, hungerY, hFill, 2);
        }
        if (activeBoss != null) {
            int bw = 400;
            int bx = (SCREEN_W - bw) / 2;
            int by = 80;
            g.setColor(new Color(0, 0, 0, 200));
            g.fillRect(bx - 4, by - 4, bw + 8, 24);
            g.setColor(new Color(80, 0, 0));
            g.fillRect(bx, by, bw, 16);
            g.setColor(new Color(200, 30, 30));
            int fill = (int) (bw * (activeBoss.hp / activeBoss.maxHp));
            g.fillRect(bx, by, fill, 16);
            g.setColor(Color.WHITE);
            g.setFont(PixelFont.font(14, Font.BOLD));
            String bossName = activeBoss.bossType == 100 ? "Король Слизней" : activeBoss.bossType == 101 ? "Глаз Ктулху" : activeBoss.bossType == 102 ? "Скелетрон" : "Король Ада";
            drawCentered(g, bossName + "  " + (int) activeBoss.hp + " / " + (int) activeBoss.maxHp, SCREEN_W / 2, by + 14);
        }

        int xpW = 200;
        int xpX = panelX + 10;
        int xpY = panelY + 52;
        g.setColor(new Color(0, 0, 0));
        g.fillRect(xpX - 2, xpY - 2, xpW + 4, 12);
        g.setColor(new Color(50, 25, 80));
        g.fillRect(xpX, xpY, xpW, 8);
        g.setColor(new Color(140, 80, 220));
        int xpFill = (int) (xpW * (xp / (double) xpToNext));
        g.fillRect(xpX, xpY, xpFill, 8);
        g.setColor(new Color(210, 160, 255));
        g.fillRect(xpX, xpY, xpFill, 2);
        g.setFont(PixelFont.font(11, Font.BOLD));
        g.setColor(Color.WHITE);
        g.drawString("Lv " + xpLevel, xpX + xpW + 6, xpY + 8);

        String timeStr = isNight() ? "НОЧЬ" : "ДЕНЬ";
        g.setFont(PixelFont.font(14, Font.BOLD));
        int rx = SCREEN_W - 110;
        g.setColor(new Color(0, 0, 0));
        g.drawString(timeStr, rx + 1, 27);
        g.setColor(isNight() ? new Color(180, 180, 255) : new Color(255, 240, 100));
        g.drawString(timeStr, rx, 26);
        if (mode == GameMode.CREATIVE) {
            g.setColor(new Color(0, 0, 0));
            g.drawString("КРЕАТИВ", rx + 1, 47);
            g.setColor(new Color(100, 240, 240));
            g.drawString("КРЕАТИВ", rx, 46);
        }
        if (mp != null) {
            g.setColor(new Color(0, 0, 0));
            g.drawString(mp.isHost() ? "ХОСТ" : "КЛИЕНТ", rx + 1, 67);
            g.setColor(new Color(120, 240, 120));
            g.drawString(mp.isHost() ? "ХОСТ" : "КЛИЕНТ", rx, 66);
        }
        int gold = countItem(World.COIN_GOLD);
        if (gold > 0) {
            g.setFont(PixelFont.font(14, Font.BOLD));
            g.setColor(new Color(0, 0, 0));
            g.drawString("* " + gold, 13, SCREEN_H - 12);
            g.setColor(new Color(255, 220, 80));
            g.drawString("* " + gold, 12, SCREEN_H - 13);
        }
        g.setFont(PixelFont.font(11, Font.PLAIN));
        g.setColor(new Color(0, 0, 0));
        g.drawString(fps + " FPS", 13, SCREEN_H - 30);
        g.setColor(new Color(180, 255, 180));
        g.drawString(fps + " FPS", 12, SCREEN_H - 31);

        int totalW = INV_COLS * SLOT;
        int startX = (SCREEN_W - totalW) / 2;
        int startY = SCREEN_H - SLOT - 10;

        // тень панели
        g.setColor(new Color(0, 0, 0, 200));
        g.fillRect(startX - 10, startY - 10, totalW + 20, SLOT + 20);

        // рамка
        g.setColor(new Color(70, 70, 90));
        g.fillRect(startX - 6, startY - 6, totalW + 12, SLOT + 12);

        // подсветка
        g.setColor(new Color(160, 160, 190));
        g.fillRect(startX - 6, startY - 6, totalW + 12, 2);
        g.fillRect(startX - 6, startY - 6, 2, SLOT + 12);

        // тень
        g.setColor(new Color(30, 30, 45));
        g.fillRect(startX - 6, startY + SLOT + 6, totalW + 12, 2);
        g.fillRect(startX + totalW + 6, startY - 6, 2, SLOT + 12);

        // фон
        g.setColor(new Color(45, 32, 20, 230));
        g.fillRect(startX - 4, startY - 4, totalW + 8, SLOT + 8);
        for (int i = 0; i < INV_COLS; i++) {
            int sx = startX + i * SLOT;
            drawMinecraftSlot(g, sx, startY, i == selectedSlot);
            if (inventory[i] != null) drawSlotItem(g, inventory[i], sx, startY);
        }
        // ===== СЛОТЫ БРОНИ (справа от хотбара) =====
        int armorX = startX + totalW + 16;
        int armorY = startY;
        g.setColor(new Color(0, 0, 0, 170));
        g.fillRect(armorX - 4, armorY - 4, SLOT * 4 + 8, SLOT + 8);
        g.setColor(new Color(160, 160, 180));
        g.drawRect(armorX - 4, armorY - 4, SLOT * 4 + 8, SLOT + 8);

        int[] equipped = {player.armorHelmet, player.armorChest, player.armorLegs, player.armorBoots};
        String[] armorLabels = {"Ш", "К", "Н", "Б"};
        for (int i = 0; i < 4; i++) {
            int sx = armorX + i * SLOT;
            boolean hover = mouseX >= sx && mouseX < sx + SLOT && mouseY >= armorY && mouseY < armorY + SLOT;
            drawMinecraftSlot(g, sx, armorY, hover);
            if (equipped[i] != 0) {
                drawSlotItem(g, ItemStack.of(equipped[i], 1), sx, armorY);
            } else {
                g.setFont(PixelFont.font(12, Font.PLAIN));
                g.setColor(new Color(120, 120, 140));
                g.drawString(armorLabels[i], sx + SLOT / 2 - 6, armorY + SLOT / 2 + 5);
            }
        }
        ItemStack hover = inventory[selectedSlot];
        if (hover != null) {
            String name = World.blockName(hover.id);
            StringBuilder tipBuilder = new StringBuilder(ToolUtil.getTooltip(hover.id));
            for (String e : Enchant.ALL) {
                int lvl = Enchant.getLevel(hover, e);
                if (lvl > 0) {
                    if (tipBuilder.length() > 0) tipBuilder.append(" | ");
                    tipBuilder.append(Enchant.name(e)).append(" ").append(lvl);
                }
            }
            String tip = tipBuilder.toString();
            g.setFont(PixelFont.font(12, Font.BOLD));
            FontMetrics fm = g.getFontMetrics();
            int tw = Math.max(fm.stringWidth(name), tip.isEmpty() ? 0 : fm.stringWidth(tip)) + 16;
            int tx = SCREEN_W / 2 - tw / 2;
            int ty = startY - 44;
            g.setColor(new Color(0, 0, 0, 200));
            g.fillRect(tx, ty, tw, tip.isEmpty() ? 24 : 40);
            g.setColor(new Color(220, 200, 100));
            g.drawRect(tx, ty, tw, 24);
            g.setColor(Color.WHITE);
            g.drawString(name, tx + 8, ty + 16);
            if (!tip.isEmpty()) { g.setFont(PixelFont.font(10, Font.PLAIN)); g.setColor(new Color(180, 200, 220)); g.drawString(tip, tx + 8, ty + 32); }
        }
    }

    private static final int TAB_ALL = 0, TAB_BLOCKS = 1, TAB_TOOLS = 2, TAB_ARMOR = 3, TAB_FOOD = 4;
    private int creativeTab = TAB_ALL;

    private void drawCreativePalette(Graphics2D g) {
        int cols = 9, rows = 5;
        int panelW = cols * SLOT + 40, panelH = rows * SLOT + 110;
        int panelX = (SCREEN_W - panelW) / 2, panelY = (SCREEN_H - panelH) / 2;
        drawPixelPanel(g, panelX, panelY, panelW, panelH);

        g.setFont(PixelFont.font(20, Font.BOLD));
        g.setColor(new Color(0, 0, 0));
        g.drawString("КРЕАТИВНЫЙ ИНВЕНТАРЬ", panelX + 22, panelY + 32);
        g.setColor(new Color(100, 240, 240));
        g.drawString("КРЕАТИВНЫЙ ИНВЕНТАРЬ", panelX + 20, panelY + 30);

        // табы
        String[] tabs = {"Все", "Блоки", "Инструменты", "Броня", "Еда"};
        int tabY = panelY + 40;
        for (int i = 0; i < tabs.length; i++) {
            int tx = panelX + 20 + i * 110;
            boolean sel = creativeTab == i;
            boolean hover = mouseX > tx && mouseX < tx + 100 && mouseY > tabY && mouseY < tabY + 26;
            g.setColor(sel ? new Color(120, 180, 240) : (hover ? new Color(80, 100, 140) : new Color(50, 60, 80)));
            g.fillRect(tx, tabY, 100, 26);
            g.setColor(sel ? Color.WHITE : new Color(180, 180, 200));
            g.setFont(PixelFont.font(12, Font.BOLD));
            g.drawString(tabs[i], tx + (100 - g.getFontMetrics().stringWidth(tabs[i])) / 2, tabY + 18);
        }

        int[] filtered = getCreativeFilteredItems();
        int startIdx = creativePaletteScroll * cols;
        int startX = panelX + 20, startY = panelY + 76;
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) {
            int idx = startIdx + r * cols + c;
            if (idx >= filtered.length) break;
            int sx = startX + c * SLOT, sy = startY + r * SLOT;
            boolean hover = mouseX >= sx && mouseX < sx + SLOT && mouseY >= sy && mouseY < sy + SLOT;
            drawMinecraftSlot(g, sx, sy, hover);
            g.drawImage(Textures.get(filtered[idx]), sx + 8, sy + 8, SLOT - 18, SLOT - 18, null);
        }
        g.setFont(PixelFont.font(11, Font.PLAIN));
        g.setColor(new Color(160, 160, 180));
        g.drawString("ЛКМ — взять · Колесо — прокрутка · C/Esc — закрыть", panelX + 20, panelY + panelH - 12);
    }

    private int[] getCreativeFilteredItems() {
        java.util.List<Integer> list = new java.util.ArrayList<>();
        for (int id : CREATIVE_BLOCKS) {
            boolean add = switch (creativeTab) {
                case TAB_BLOCKS -> isBlockItem(id);
                case TAB_TOOLS -> ToolUtil.isTool(id);
                case TAB_ARMOR -> isArmorItem(id);
                case TAB_FOOD -> isFoodItem(id);
                default -> true;
            };
            if (add) list.add(id);
        }
        return list.stream().mapToInt(Integer::intValue).toArray();
    }

    private static boolean isBlockItem(int id) {
        return !ToolUtil.isTool(id) && !isArmorItem(id) && !isFoodItem(id)
            && id != World.COIN_GOLD && id != World.COAL_ITEM
            && id != World.IRON_INGOT && id != World.GOLD_INGOT
            && id != World.COPPER_INGOT && id != World.DIAMOND_GEM
            && id != World.EMERALD_GEM && id != World.STICK;
    }
    private static boolean isArmorItem(int id) {
        return (id >= World.LEATHER_HELMET && id <= World.LEATHER_BOOTS)
            || (id >= World.GOLD_HELMET && id <= World.GOLD_BOOTS)
            || (id >= World.COPPER_HELMET && id <= World.COPPER_BOOTS)
            || (id >= World.IRON_HELMET && id <= World.IRON_BOOTS)
            || (id >= World.DIAMOND_HELMET && id <= World.DIAMOND_BOOTS);
    }
    private static boolean isFoodItem(int id) {
        switch (id) {
            case World.BREAD: case World.APPLE: case World.MEAT_RAW: case World.MEAT_COOKED:
            case World.MUSHROOM: case World.MUSHROOM_SOUP: case World.GOLDEN_APPLE:
            case World.CARROT: case World.WHEAT_ITEM:
                return true;
            default: return false;
        }
    }

    private void handleCreativePaletteClick(int mx, int my) {
        int cols = 9, rows = 5;
        int panelW = cols * SLOT + 40, panelH = rows * SLOT + 110;
        int panelX = (SCREEN_W - panelW) / 2, panelY = (SCREEN_H - panelH) / 2;

        // клик по табам
        int tabY = panelY + 40;
        for (int i = 0; i < 5; i++) {
            int tx = panelX + 20 + i * 110;
            if (mx > tx && mx < tx + 100 && my > tabY && my < tabY + 26) {
                creativeTab = i;
                creativePaletteScroll = 0;
                return;
            }
        }

        int[] filtered = getCreativeFilteredItems();
        int startX = panelX + 20, startY = panelY + 76;
        int startIdx = creativePaletteScroll * cols;
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) {
            int idx = startIdx + r * cols + c;
            if (idx >= filtered.length) return;
            int sx = startX + c * SLOT, sy = startY + r * SLOT;
            if (mx >= sx && mx < sx + SLOT && my >= sy && my < sy + SLOT) {
                // берём в руку, а не кладём в слот
                if (draggedStack == null) {
                    draggedStack = ItemStack.of(filtered[idx], 999);
                    draggedFromSlot = -1;
                } else {
                    // заменяем draggedStack
                    draggedStack = ItemStack.of(filtered[idx], 999);
                    draggedFromSlot = -1;
                }
                Sound.play(Sound.CLICK);
                return;
            }
        }
    }

    private static CompoundTag parseSnbt(String s) {
        CompoundTag tag = new CompoundTag();
        s = s.trim();
        if (s.startsWith("{")) s = s.substring(1);
        if (s.endsWith("}")) s = s.substring(0, s.length() - 1);
        for (String pair : s.split(",")) {
            String[] kv = pair.split(":", 2);
            if (kv.length != 2) continue;
            String k = kv[0].trim().replace("\"", "");
            String v = kv[1].trim();
            if (v.startsWith("\"") && v.endsWith("\"")) tag.putString(k, v.substring(1, v.length() - 1));
            else if (v.equals("true") || v.equals("false")) tag.putBoolean(k, Boolean.parseBoolean(v));
            else if (v.contains(".")) tag.putDouble(k, Double.parseDouble(v));
            else try { tag.putInt(k, Integer.parseInt(v)); } catch (Exception ex) { tag.putString(k, v); }
        }
        return tag;
    }

    private void drawPixelHeart(Graphics2D g, int x, int y, double fill) {
        int px = 2;
        int[][] heart = {
            {0, 1, 1, 0, 1, 1, 0}, {1, 1, 1, 1, 1, 1, 1}, {1, 1, 1, 1, 1, 1, 1},
            {0, 1, 1, 1, 1, 1, 0}, {0, 0, 1, 1, 1, 0, 0}, {0, 0, 0, 1, 0, 0, 0}
        };
        for (int row = 0; row < heart.length; row++) for (int col = 0; col < heart[row].length; col++) if (heart[row][col] == 1) { g.setColor(new Color(30, 0, 0)); g.fillRect(x + col * px, y + row * px, px, px); }
        if (fill > 0) {
            int filledCols = (int) Math.ceil(heart[0].length * fill);
            for (int row = 0; row < heart.length; row++) for (int col = 0; col < heart[row].length; col++) if (heart[row][col] == 1 && col < filledCols) { int shade = row < 2 ? 220 : 180; g.setColor(new Color(shade, 20, 20)); g.fillRect(x + col * px, y + row * px, px, px); }
            g.setColor(new Color(255, 180, 180));
            g.fillRect(x + 2 * px, y + 1 * px, px, px);
        }
    }

    private void drawInventory(Graphics2D g) {
        int totalW = INV_COLS * SLOT, totalH = INV_ROWS * SLOT;
        int armorW = 2 * SLOT + 20;
        int craftW = 3 * SLOT + 80;
        int panelW = totalW + armorW + craftW + 60;
        int panelH = totalH + 120;
        int panelX = (SCREEN_W - panelW) / 2, panelY = (SCREEN_H - panelH) / 2;
        drawPixelPanel(g, panelX, panelY, panelW, panelH);

        g.setFont(PixelFont.font(22, Font.BOLD));
        g.setColor(new Color(0, 0, 0));
        g.drawString("ИНВЕНТАРЬ", panelX + 22, panelY + 32);
        g.setColor(new Color(255, 220, 100));
        g.drawString("ИНВЕНТАРЬ", panelX + 20, panelY + 30);

        int startX = panelX + 20, startY = panelY + 50;

        // сетка инвентаря 9×4
        for (int r = 0; r < INV_ROWS; r++) for (int c = 0; c < INV_COLS; c++) {
            int i = r * INV_COLS + c;
            int sx = startX + c * SLOT, sy = startY + r * SLOT;
            drawMinecraftSlot(g, sx, sy, i == selectedSlot);
            if (inventory[i] != null && i != draggedFromSlot) drawSlotItem(g, inventory[i], sx, sy);
        }

        // ==== БРОНЯ 2×2 слева от крафта ====
        int armorColX = panelX + totalW + 20;
        int armorColY = panelY + 50;
        g.setFont(PixelFont.font(16, Font.BOLD));
        g.setColor(new Color(0, 0, 0));
        g.drawString("БРОНЯ", armorColX + 2, armorColY - 8);
        g.setColor(new Color(255, 220, 100));
        g.drawString("БРОНЯ", armorColX, armorColY - 10);

        int[] equipped = {player.armorHelmet, player.armorChest, player.armorLegs, player.armorBoots};
        String[] armorLabels = {"Ш", "К", "Н", "Б"};
        for (int i = 0; i < 4; i++) {
            int sx = armorColX + (i % 2) * (SLOT + 4);
            int sy = armorColY + (i / 2) * (SLOT + 4);
            boolean hover = mouseX >= sx && mouseX < sx + SLOT && mouseY >= sy && mouseY < sy + SLOT;
            drawMinecraftSlot(g, sx, sy, hover);
            if (equipped[i] != 0) {
                drawSlotItem(g, ItemStack.of(equipped[i], 1), sx, sy);
            } else {
                g.setFont(PixelFont.font(10, Font.PLAIN));
                g.setColor(new Color(120, 120, 140));
                g.drawString(armorLabels[i], sx + SLOT / 2 - 4, sy + SLOT / 2 + 4);
            }
        }

        // ==== КРАФТ 3×3 справа от брони ====
        int craftX = panelX + totalW + armorW + 40, craftY = startY;
        g.setFont(PixelFont.font(18, Font.BOLD));
        g.setColor(new Color(0, 0, 0));
        g.drawString("КРАФТ", craftX + 2, craftY - 8);
        g.setColor(new Color(255, 220, 100));
        g.drawString("КРАФТ", craftX, craftY - 10);

        for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) {
            int i = r * 3 + c;
            int sx = craftX + c * SLOT, sy = craftY + r * SLOT;
            drawMinecraftSlot(g, sx, sy, false);
            if (craftGrid[i] != null) drawSlotItem(g, craftGrid[i], sx, sy);
        }

        int arrowX = craftX + 3 * SLOT + 15, arrowY = craftY + SLOT + 10;
        g.setColor(new Color(200, 200, 220));
        g.fillRect(arrowX, arrowY, 30, 4);
        Polygon p = new Polygon();
        p.addPoint(arrowX + 30, arrowY - 12);
        p.addPoint(arrowX + 30, arrowY + 16);
        p.addPoint(arrowX + 42, arrowY + 2);
        g.fillPolygon(p);

        int resX = arrowX + 50, resY = craftY + SLOT;
        drawMinecraftSlot(g, resX, resY, false);
        updateCraftResult();
        if (craftResult != null) drawSlotItem(g, craftResult, resX, resY);

        g.setFont(PixelFont.font(12, Font.BOLD));
        if (nearWorkbench) {
            g.setColor(new Color(120, 255, 120));
            g.drawString("Верстак рядом", craftX, craftY + 3 * SLOT + 30);
        } else {
            g.setColor(new Color(180, 180, 200));
            g.drawString("Нужен верстак", craftX, craftY + 3 * SLOT + 30);
        }

        g.setFont(PixelFont.font(11, Font.PLAIN));
        g.setColor(new Color(160, 160, 180));
        g.drawString("ЛКМ — взять/положить · ПКМ — половина · Esc — закрыть", panelX + 20, panelY + panelH - 12);
    }

    private void drawMinecraftSlot(Graphics2D g, int sx, int sy, boolean selected) {
        // фон слота
        g.setColor(new Color(40, 40, 55, 230));
        g.fillRect(sx, sy, SLOT - 2, SLOT - 2);

        // внутренняя тень
        g.setColor(new Color(20, 20, 30, 220));
        g.fillRect(sx + 2, sy + 2, SLOT - 6, SLOT - 6);

        // подсветка сверху-слева
        g.setColor(new Color(140, 140, 170, 180));
        g.drawLine(sx + 1, sy + 1, sx + SLOT - 3, sy + 1);
        g.drawLine(sx + 1, sy + 1, sx + 1, sy + SLOT - 3);

        // тень снизу-справа
        g.setColor(new Color(10, 10, 15, 220));
        g.drawLine(sx + 1, sy + SLOT - 3, sx + SLOT - 3, sy + SLOT - 3);
        g.drawLine(sx + SLOT - 3, sy + 1, sx + SLOT - 3, sy + SLOT - 3);

        // выделение
        if (selected) {
            g.setColor(new Color(255, 240, 120));
            g.drawRect(sx - 2, sy - 2, SLOT + 2, SLOT + 2);
            g.setColor(new Color(255, 255, 200, 120));
            g.drawRect(sx - 1, sy - 1, SLOT, SLOT);
        }
    }

    private void updateCraftResult() {
        currentRecipe = Crafting.findRecipe(craftGrid, nearWorkbench);
        if (currentRecipe != null) craftResult = ItemStack.of(currentRecipe.resultId, currentRecipe.resultCount);
        else craftResult = null;
    }

    private void drawContainer(Graphics2D g) {
        if (containerSlots == null || activeContainer == null) return;
        boolean isFurnace = activeContainer.type == World.FURNACE;
        int cols = activeContainer.type == World.CHEST ? 9 : 3;
        int rows = 3;
        int totalW = cols * SLOT, totalH = rows * SLOT;
        int startX = (SCREEN_W - totalW) / 2;
        int startY = (SCREEN_H - totalH) / 2 - 200;
        drawPixelPanel(g, startX - 20, startY - 55, totalW + 40, totalH + 75);
        g.setFont(PixelFont.font(20, Font.BOLD));
        String title = activeContainer.type == World.CHEST ? "СУНДУК" : isFurnace ? "ПЕЧЬ" : "ВЕРСТАК";
        g.setColor(new Color(0, 0, 0)); g.drawString(title, startX + 2, startY - 30);
        g.setColor(new Color(255, 220, 100)); g.drawString(title, startX, startY - 32);
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) {
            int i = r * cols + c;
            int sx = startX + c * SLOT, sy = startY + r * SLOT;
            drawMinecraftSlot(g, sx, sy, false);
            if (containerSlots[i] != null) drawSlotItem(g, containerSlots[i], sx, sy);
            if (isFurnace) {
                g.setColor(new Color(180, 180, 220)); g.setFont(PixelFont.font(10, Font.PLAIN));
                if (i == 0) g.drawString("РУДА", sx + 8, sy + 14);
                if (i == 1) g.drawString("ТОПЛ", sx + 8, sy + 14);
                if (i == 2) g.drawString("ТОПЛ", sx + 8, sy + 14);
                if (i == 8) g.drawString("РЕЗ.", sx + 10, sy + 14);
            }
        }
        int hotbarY = SCREEN_H - SLOT - 10;
        int hotbarX = (SCREEN_W - INV_COLS * SLOT) / 2;
        g.setColor(new Color(0, 0, 0, 170)); g.fillRect(hotbarX - 6, hotbarY - 6, INV_COLS * SLOT + 12, SLOT + 12);
        g.setColor(new Color(160, 160, 180)); g.drawRect(hotbarX - 6, hotbarY - 6, INV_COLS * SLOT + 12, SLOT + 12);
        for (int i = 0; i < INV_COLS; i++) {
            int sx = hotbarX + i * SLOT;
            drawMinecraftSlot(g, sx, hotbarY, i == selectedSlot);
            if (inventory[i] != null) drawSlotItem(g, inventory[i], sx, hotbarY);
        }
    }

    private void drawSlotItem(Graphics2D g, ItemStack stack, int sx, int sy) {
        BufferedImage icon = Textures.get(stack.id);
        g.drawImage(icon, sx + 8, sy + 8, SLOT - 18, SLOT - 18, null);
        if (stack.count > 1) {
            g.setFont(PixelFont.font(13, Font.BOLD));
            g.setColor(new Color(0, 0, 0)); g.drawString("" + stack.count, sx + SLOT - 20, sy + SLOT - 6);
            g.setColor(Color.WHITE); g.drawString("" + stack.count, sx + SLOT - 21, sy + SLOT - 7);
        }
    }

    private void drawTrade(Graphics2D g) {
        if (activeVillager == null) return;
        Villager v = activeVillager;
        int panelW = 600;
        int panelH = 100 + v.trades.length * 62;
        int panelX = (SCREEN_W - panelW) / 2, panelY = (SCREEN_H - panelH) / 2;
        drawPixelPanel(g, panelX, panelY, panelW, panelH);
        g.setFont(PixelFont.font(22, Font.BOLD));
        g.setColor(new Color(0, 0, 0)); g.drawString("ТОРГОВЛЯ · " + v.profession.toUpperCase(), panelX + 22, panelY + 32);
        g.setColor(new Color(255, 220, 100)); g.drawString("ТОРГОВЛЯ · " + v.profession.toUpperCase(), panelX + 20, panelY + 30);
        int rowY = panelY + 55;
        for (int i = 0; i < v.trades.length; i++) {
            int[] t = v.trades[i];
            int giveId = t[0], giveCnt = t[1], getId = t[2], getCnt = t[3];
            int rowX = panelX + 20, rowW = panelW - 40, rowH = 54;
            boolean hover = mouseX > rowX && mouseX < rowX + rowW && mouseY > rowY && mouseY < rowY + rowH - 8;
            boolean canTrade = v.canTrade(i, inventory);
            g.setColor(hover ? new Color(80, 70, 45, 220) : new Color(40, 35, 30, 200));
            g.fillRect(rowX, rowY, rowW, rowH - 8);
            g.setColor(canTrade ? new Color(150, 200, 120) : new Color(120, 90, 60));
            g.drawRect(rowX, rowY, rowW, rowH - 8);
            g.drawImage(Textures.get(giveId), rowX + 8, rowY + 6, 32, 32, null);
            g.setFont(PixelFont.font(14, Font.BOLD)); g.setColor(Color.WHITE);
            g.drawString("x" + giveCnt, rowX + 46, rowY + 26);
            g.setFont(PixelFont.font(10, Font.PLAIN)); g.setColor(new Color(200, 200, 220));
            g.drawString(World.blockName(giveId), rowX + 8, rowY + 44);
            g.setFont(PixelFont.font(20, Font.BOLD)); g.setColor(new Color(220, 220, 240));
            g.drawString("->", rowX + 150, rowY + 30);
            int gx = rowX + 200;
            g.drawImage(Textures.get(getId), gx, rowY + 6, 32, 32, null);
            g.setFont(PixelFont.font(14, Font.BOLD)); g.setColor(new Color(140, 255, 140));
            g.drawString("x" + getCnt, gx + 38, rowY + 26);
            g.setFont(PixelFont.font(10, Font.PLAIN)); g.setColor(new Color(200, 200, 220));
            g.drawString(World.blockName(getId), gx, rowY + 44);
            int have = 0;
            for (ItemStack s : inventory) if (s != null && s.id == giveId) have += s.count;
            g.setFont(PixelFont.font(12, Font.BOLD));
            if (have >= giveCnt) { g.setColor(new Color(140, 255, 140)); g.drawString("OK " + have + "/" + giveCnt, rowX + rowW - 90, rowY + 26); }
            else { g.setColor(new Color(255, 120, 120)); g.drawString("X " + have + "/" + giveCnt, rowX + rowW - 90, rowY + 26); }
            rowY += rowH;
        }
        g.setFont(PixelFont.font(11, Font.PLAIN)); g.setColor(new Color(160, 160, 180));
        g.drawString("ЛКМ по сделке — обмен · ПКМ / Esc — закрыть", panelX + 20, panelY + panelH - 10);
    }

    private void drawChat(Graphics2D g) {
        int startY = SCREEN_H - SLOT - 60;
        g.setFont(PixelFont.font(13, Font.PLAIN));
        int count = Math.min(chatVisibleCount, chatLog.size());
        for (int i = 0; i < count; i++) {
            ChatMessage msg = chatLog.get(chatLog.size() - count + i);
            int y = startY - (count - i) * 18;
            g.setColor(new Color(0, 0, 0, 120));
            FontMetrics fm = g.getFontMetrics();
            g.fillRect(10, y - 14, fm.stringWidth(msg.text) + 12, 18);
            g.setColor(msg.color);
            g.drawString(msg.text, 16, y);
        }
        if (chatOpen) {
            g.setColor(new Color(0, 0, 0, 200)); g.fillRect(10, startY, SCREEN_W - 20, 30);
            g.setColor(new Color(255, 255, 255)); g.drawRect(10, startY, SCREEN_W - 20, 30);
            g.setColor(Color.WHITE); g.setFont(PixelFont.font(16, Font.BOLD));
            g.drawString("> " + chatInput + "_", 20, startY + 22);
        }
    }

    private void drawPause(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 200));
        g.fillRect(0, 0, SCREEN_W, SCREEN_H);
        g.setFont(PixelFont.font(58, Font.BOLD));
        drawCenteredWithPixelShadow(g, Lang.t("pause.title"), SCREEN_W / 2, SCREEN_H / 2 - 120, new Color(255, 220, 100));
        drawPixelButton(g, Lang.t("pause.resume"), SCREEN_W / 2 - 200, SCREEN_H / 2 - 40, 400, 55,
            mouseY > SCREEN_H / 2 - 40 && mouseY < SCREEN_H / 2 + 15 && mouseX > SCREEN_W / 2 - 200 && mouseX < SCREEN_W / 2 + 200);
        drawPixelButton(g, Lang.t("pause.save"), SCREEN_W / 2 - 200, SCREEN_H / 2 + 30, 400, 55,
            mouseY > SCREEN_H / 2 + 30 && mouseY < SCREEN_H / 2 + 85 && mouseX > SCREEN_W / 2 - 200 && mouseX < SCREEN_W / 2 + 200);
        drawPixelButton(g, Lang.t("pause.menu"), SCREEN_W / 2 - 200, SCREEN_H / 2 + 100, 400, 55,
            mouseY > SCREEN_H / 2 + 100 && mouseY < SCREEN_H / 2 + 155 && mouseX > SCREEN_W / 2 - 200 && mouseX < SCREEN_W / 2 + 200);
    }

    private void drawDeath(Graphics2D g) {
        g.setColor(new Color(100, 0, 0, 210));
        g.fillRect(0, 0, SCREEN_W, SCREEN_H);
        g.setFont(PixelFont.font(58, Font.BOLD));
        drawCenteredWithPixelShadow(g, Lang.t("death.title"), SCREEN_W / 2, SCREEN_H / 2 - 60, new Color(255, 100, 100));
        g.setFont(PixelFont.font(20, Font.PLAIN));
        g.setColor(Color.WHITE);
        drawCentered(g, Lang.t("death.keys"), SCREEN_W / 2, SCREEN_H / 2 + 30);
    }

    private void drawAchievements(Graphics2D g) {
        drawPixelBackground(g);
        g.setFont(PixelFont.font(42, Font.BOLD));
        drawCenteredWithPixelShadow(g, Lang.t("ach.title"), SCREEN_W / 2, 70, new Color(255, 220, 100));
        int px = 90, py = 140, colW = 400;
        for (int i = 0; i < achievements.size(); i++) {
            Achievement a = achievements.get(i);
            int col = i / 7, row = i % 7;
            int x = px + col * colW, y = py + row * 55;
            g.setColor(a.unlocked ? new Color(40, 80, 40) : new Color(30, 30, 45));
            g.fillRect(x, y, colW - 20, 48);
            g.setColor(a.unlocked ? new Color(120, 220, 120) : new Color(90, 90, 120));
            g.drawRect(x, y, colW - 20, 48);
            g.setColor(a.unlocked ? new Color(255, 240, 100) : new Color(180, 180, 200));
            g.setFont(PixelFont.font(16, Font.BOLD));
            g.drawString((a.unlocked ? "* " : "- ") + a.title, x + 15, y + 22);
            g.setColor(Color.WHITE);
            g.setFont(PixelFont.font(12, Font.PLAIN));
            g.drawString(a.description, x + 15, y + 40);
        }
        int unlockedCount = 0;
        for (Achievement a : achievements) if (a.unlocked) unlockedCount++;
        g.setColor(new Color(255, 220, 100));
        g.setFont(PixelFont.font(20, Font.BOLD));
        drawCentered(g, Lang.t("ach.unlocked") + ": " + unlockedCount + " / " + achievements.size(), SCREEN_W / 2, SCREEN_H - 80);
        drawPixelButton(g, Lang.t("ach.back"), SCREEN_W / 2 - 150, SCREEN_H - 70, 300, 50, mouseY > SCREEN_H - 70 && mouseY < SCREEN_H - 20 && mouseX > SCREEN_W / 2 - 150 && mouseX < SCREEN_W / 2 + 150);
    }

    private void drawMods(Graphics2D g) {
        drawPixelBackground(g);
        g.setFont(PixelFont.font(42, Font.BOLD));
        drawCenteredWithPixelShadow(g, Lang.t("mods.title"), SCREEN_W / 2, 60, new Color(255, 220, 100));

        int count = ModManager.getLoadedMods().size();
        g.setFont(PixelFont.font(16, Font.BOLD));
        g.setColor(new Color(200, 220, 255));
        drawCentered(g, Lang.t("mods.loaded") + ": " + count, SCREEN_W / 2, 100);

        if (count == 0) {
            g.setFont(PixelFont.font(20, Font.BOLD));
            g.setColor(new Color(180, 180, 200));
            drawCentered(g, Lang.t("mods.none"), SCREEN_W / 2, SCREEN_H / 2 - 40);
            g.setFont(PixelFont.font(14, Font.PLAIN));
            g.setColor(new Color(140, 140, 160));
            drawCentered(g, Lang.t("mods.hint"), SCREEN_W / 2, SCREEN_H / 2);
        } else {
            int listX = 100, listY = 130, itemH = 90;
            int listW = SCREEN_W - 200;
            int visible = (SCREEN_H - 280) / itemH;

            int startIdx = modsScroll;
            for (int i = 0; i < visible && i + startIdx < count; i++) {
                TerrariaMiniAPI mod = ModManager.getLoadedMods().get(i + startIdx);
                int y = listY + i * itemH;
                drawModCard(g, mod, listX, y, listW, itemH - 10);
            }

            if (count > visible) {
                int barX = SCREEN_W - 40;
                int barY = listY;
                int barH = visible * itemH;
                g.setColor(new Color(40, 40, 60));
                g.fillRect(barX, barY, 10, barH);
                int thumbH = Math.max(20, barH * visible / count);
                int thumbY = barY + (barH - thumbH) * modsScroll / Math.max(1, count - visible);
                g.setColor(new Color(180, 180, 220));
                g.fillRect(barX, thumbY, 10, thumbH);
            }
        }

        drawPixelButton(g, Lang.t("btn.refresh"), SCREEN_W / 2 - 150, SCREEN_H - 140, 300, 50,
            mouseY > SCREEN_H - 140 && mouseY < SCREEN_H - 90 && mouseX > SCREEN_W / 2 - 150 && mouseX < SCREEN_W / 2 + 150);

        drawPixelButton(g, Lang.t("settings.back"), SCREEN_W / 2 - 150, SCREEN_H - 70, 300, 50,
            mouseY > SCREEN_H - 70 && mouseY < SCREEN_H - 20 && mouseX > SCREEN_W / 2 - 150 && mouseX < SCREEN_W / 2 + 150);
    }

    private int modsScroll = 0;

    private void drawModCard(Graphics2D g, TerrariaMiniAPI mod, int x, int y, int w, int h) {
        // фон
        g.setColor(new Color(0, 0, 0, 200));
        g.fillRect(x, y, w, h);
        g.setColor(new Color(70, 70, 90));
        g.drawRect(x, y, w, h);
        g.setColor(new Color(160, 160, 190));
        g.drawLine(x + 1, y + 1, x + w - 2, y + 1);

        // иконка
        BufferedImage icon = mod.getIcon();
        if (icon != null) {
            g.drawImage(icon, x + 10, y + 10, 64, 64, null);
        } else {
            // дефолтная
            g.setColor(new Color(50, 50, 70));
            g.fillRect(x + 10, y + 10, 64, 64);
            g.setColor(new Color(100, 100, 140));
            g.drawRect(x + 10, y + 10, 64, 64);
            g.setFont(PixelFont.font(24, Font.BOLD));
            g.setColor(new Color(150, 150, 180));
            g.drawString("?", x + 34, y + 50);
        }

        // название
        g.setFont(PixelFont.font(20, Font.BOLD));
        g.setColor(new Color(255, 220, 100));
        g.drawString(mod.getName(), x + 90, y + 30);

        // версия
        g.setFont(PixelFont.font(12, Font.PLAIN));
        g.setColor(new Color(160, 160, 200));
        g.drawString("v" + mod.getVersion(), x + 90, y + 50);

        // автор
        g.setColor(new Color(140, 180, 220));
        g.drawString("Автор: " + mod.getAuthor(), x + 90, y + 66);

        // описание
        g.setFont(PixelFont.font(12, Font.PLAIN));
        g.setColor(new Color(200, 200, 220));
        String desc = mod.getDescription();
        if (desc.length() > 80) desc = desc.substring(0, 77) + "...";
        g.drawString(desc, x + 90, y + 82);
    }

    private void drawSettings(Graphics2D g) {
        drawPixelBackground(g);
        g.setFont(PixelFont.font(42, Font.BOLD));
        drawCenteredWithPixelShadow(g, Lang.t("settings.title"), SCREEN_W / 2, 70, new Color(255, 220, 100));

        int btnW = 380, btnH = 60;
        int gapX = 20, gapY = 16;
        int totalW = btnW * 2 + gapX;
        int startX = (SCREEN_W - totalW) / 2;
        int startY = 140;

        String[] labels = {
            Lang.t("settings.datapacks"),
            Lang.t("settings.language"),
            Lang.t("settings.character"),
            Lang.t("settings.mods"),
            Lang.t("settings.achievements"),
            Lang.t("settings.texture")
        };
        BufferedImage[] icons = {
            Textures.get(World.BOOKSHELF),
            Textures.get(World.SIGN),
            Textures.get(World.LEATHER_CHEST),
            Textures.get(World.BARREL),
            Textures.get(World.DIAMOND_GEM),
            Textures.get(World.STONE)
        };

        for (int i = 0; i < labels.length; i++) {
            int col = i % 2;
            int row = i / 2;
            int bx = startX + col * (btnW + gapX);
            int by = startY + row * (btnH + gapY);
            boolean hover = mouseX > bx && mouseX < bx + btnW && mouseY > by && mouseY < by + btnH;
            drawPixelButtonWithIcon(g, labels[i], bx, by, btnW, btnH, hover, icons[i]);
        }

        g.setFont(PixelFont.font(14, Font.BOLD));
        g.setColor(new Color(200, 200, 220));
        g.drawString(Lang.t("settings.name") + ": " + playerName, startX, startY + 3 * (btnH + gapY) + 30);

        drawPixelButton(g, Lang.t("settings.back"), SCREEN_W / 2 - 150, SCREEN_H - 70, 300, 50,
            mouseY > SCREEN_H - 70 && mouseY < SCREEN_H - 20 && mouseX > SCREEN_W / 2 - 150 && mouseX < SCREEN_W / 2 + 150);
    }

    private void drawCentered(Graphics2D g, String s, int cx, int y) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(s, cx - fm.stringWidth(s) / 2, y);
    }

    private void drawCenteredWithPixelShadow(Graphics2D g, String s, int cx, int y, Color color) {
        FontMetrics fm = g.getFontMetrics();
        int x = cx - fm.stringWidth(s) / 2;
        g.setColor(new Color(0, 0, 0, 220));
        g.drawString(s, x + 4, y + 4);
        g.setColor(color);
        g.drawString(s, x, y);
    }

    @Override
    public void keyPressed(KeyEvent e) {
        int code = e.getKeyCode();
        if (code < 256) keys[code] = true;
        if (code == KeyEvent.VK_SHIFT) shiftPressed = true;

        if (fileBrowserOpen) {
            if (code == KeyEvent.VK_ENTER) openSelectedBrowserFile();
            if (code == KeyEvent.VK_ESCAPE) fileBrowserOpen = false;
            if (code == KeyEvent.VK_UP) {
                browserSelected = Math.max(0, browserSelected - 1);
                if (browserSelected >= 0 && browserSelected < browserFiles.size()
                        && !browserFiles.get(browserSelected).isDirectory()) {
                    try { browserPreview = javax.imageio.ImageIO.read(browserFiles.get(browserSelected)); } catch (Exception ignored) {}
                }
            }
            if (code == KeyEvent.VK_DOWN) {
                browserSelected = Math.min(browserFiles.size() - 1, browserSelected + 1);
                if (browserSelected >= 0 && browserSelected < browserFiles.size()
                        && !browserFiles.get(browserSelected).isDirectory()) {
                    try { browserPreview = javax.imageio.ImageIO.read(browserFiles.get(browserSelected)); } catch (Exception ignored) {}
                }
            }
            return;
        }

        if (typingName) {
            if (code == KeyEvent.VK_ENTER || code == KeyEvent.VK_ESCAPE) { typingName = false; return; }
            if (code == KeyEvent.VK_BACK_SPACE) { if (!playerName.isEmpty()) playerName = playerName.substring(0, playerName.length() - 1); return; }
            char ch = e.getKeyChar();
            if ((Character.isLetterOrDigit(ch) || ch == '_' || ch == ' ') && playerName.length() < 16) playerName += ch;
            return;
        }
        if (chatOpen) {
            if (code == KeyEvent.VK_TAB) {
                List<String> s = CommandCompleter.complete(chatInput);
                if (!s.isEmpty()) {
                    if (s.size() == 1) chatInput = s.get(0);
                    else {
                        String common = commonPrefix(s);
                        if (common.length() > chatInput.length()) chatInput = common;
                        addChatMessage("§7" + String.join("  ", s), new Color(150, 150, 150));
                    }
                }
                return;
            }
            if (code == KeyEvent.VK_ENTER) { if (!chatInput.trim().isEmpty()) executeChatCommand(chatInput); chatInput = ""; chatOpen = false; return; }
            if (code == KeyEvent.VK_ESCAPE) { chatOpen = false; chatInput = ""; return; }
            if (code == KeyEvent.VK_BACK_SPACE) { if (!chatInput.isEmpty()) chatInput = chatInput.substring(0, chatInput.length() - 1); return; }
            char ch = e.getKeyChar();
            if (ch >= 32 && ch < 127 && chatInput.length() < 100) chatInput += ch;
            return;
        }
        if (state == GameState.WORLD_CREATE && typingSeed) {
            if (code == KeyEvent.VK_ENTER) { createWorldWithSeed(); return; }
            if (code == KeyEvent.VK_ESCAPE) { state = GameState.WORLD_SELECT; typingSeed = false; return; }
            if (code == KeyEvent.VK_BACK_SPACE) { if (!inputSeed.isEmpty()) inputSeed = inputSeed.substring(0, inputSeed.length() - 1); return; }
            char ch = e.getKeyChar();
            if (Character.isLetterOrDigit(ch) || ch == '_' || ch == '-') if (inputSeed.length() < 40) inputSeed += ch;
            return;
        }
        if (state == GameState.MULTIPLAYER && typingMpAddress) {
            if (code == KeyEvent.VK_ENTER) { typingMpAddress = false; return; }
            if (code == KeyEvent.VK_ESCAPE) { typingMpAddress = false; return; }
            if (code == KeyEvent.VK_BACK_SPACE) { if (!mpAddress.isEmpty()) mpAddress = mpAddress.substring(0, mpAddress.length() - 1); return; }
            char ch = e.getKeyChar();
            if (Character.isLetterOrDigit(ch) || ch == '.' || ch == ':') if (mpAddress.length() < 40) mpAddress += ch;
            return;
        }
        switch (state) {
            case MODS: if (code == KeyEvent.VK_ESCAPE) state = GameState.SETTINGS; break;
            case LANGUAGE: if (code == KeyEvent.VK_ESCAPE) state = GameState.SETTINGS; break;
            case DATAPACKS: if (code == KeyEvent.VK_ESCAPE) state = GameState.SETTINGS; break;
            case MENU: if (code == KeyEvent.VK_ESCAPE) System.exit(0); break;
            case WORLD_SELECT:
                if (code == KeyEvent.VK_ESCAPE) state = GameState.MENU;
                if (code == KeyEvent.VK_UP) selectedWorldIndex = Math.max(0, selectedWorldIndex - 1);
                if (code == KeyEvent.VK_DOWN) selectedWorldIndex = Math.min(Math.max(0, worldSaves.size() - 1), selectedWorldIndex + 1);
                if (code == KeyEvent.VK_N) { state = GameState.WORLD_CREATE; inputSeed = ""; typingSeed = true; }
                if (code == KeyEvent.VK_DELETE && !worldSaves.isEmpty()) deleteWorld();
                if (code == KeyEvent.VK_ENTER && !worldSaves.isEmpty()) loadSelectedWorld();
                break;
            case MULTIPLAYER: if (code == KeyEvent.VK_ESCAPE) { state = GameState.MENU; typingMpAddress = false; } break;
            case LOADING: if (code == KeyEvent.VK_ESCAPE) { if (mp != null) { mp.close(); mp = null; } state = GameState.MULTIPLAYER; } break;
            case PLAYING:
                if (code == KeyEvent.VK_ESCAPE && activeVillager != null) { activeVillager = null; return; }
                if (code == KeyEvent.VK_T) { chatOpen = true; chatInput = ""; return; }
                if (code == KeyEvent.VK_ESCAPE) {
                    if (activeContainer != null) { activeContainer = null; containerSlots = null; }
                    else if (inventoryOpen) { inventoryOpen = false; returnDragged(); returnCraftGrid(); }
                    else state = GameState.PAUSED;
                }
                if (code == KeyEvent.VK_E) {
                    if (mode == GameMode.CREATIVE) {
                        creativePaletteOpen = !creativePaletteOpen;
                        if (!creativePaletteOpen) { returnDragged(); }
                    } else {
                        inventoryOpen = !inventoryOpen;
                        if (!inventoryOpen) { returnDragged(); returnCraftGrid(); }
                    }
                }
                if (code == KeyEvent.VK_M) mode = mode == GameMode.SURVIVAL ? GameMode.CREATIVE : GameMode.SURVIVAL;
                if (code >= KeyEvent.VK_1 && code <= KeyEvent.VK_9) selectedSlot = code - KeyEvent.VK_1;
                if (code == KeyEvent.VK_F5) saveCurrentWorld();
                if (code == KeyEvent.VK_C && mode == GameMode.CREATIVE) { creativePaletteOpen = !creativePaletteOpen; return; }
                if (code == KeyEvent.VK_SHIFT && mode == GameMode.CREATIVE && player.flyMode) { player.flyDown = true; return; }
                if (code == KeyEvent.VK_SPACE && mode == GameMode.CREATIVE) {
                    long now = System.currentTimeMillis();
                    if (now - lastSpacePress < 300) {
                        player.flyMode = !player.flyMode;
                        addChatMessage("Полёт: " + (player.flyMode ? "ВКЛ" : "ВЫКЛ"), new Color(120, 255, 120));
                    }
                    lastSpacePress = now;
                }
                if (code == KeyEvent.VK_Q && !inventoryOpen) {
                    ItemStack held = inventory[selectedSlot];
                    if (held != null) {
                        double dir = player.facing;
                        droppedItems.add(new DroppedItem(held.copy(), player.x, player.y - 8, dir * 3, -4));
                        inventory[selectedSlot] = null;
                        Sound.play(Sound.CLICK);
                    }
                }
                break;
            case PAUSED:
                if (code == KeyEvent.VK_ESCAPE) state = GameState.PLAYING;
                if (code == KeyEvent.VK_S) saveCurrentWorld();
                if (code == KeyEvent.VK_Q) backToMenu();
                break;
            case DEAD:
                if (code == KeyEvent.VK_R) respawn();
                if (code == KeyEvent.VK_Q) backToMenu();
                break;
            case ACHIEVEMENTS: if (code == KeyEvent.VK_ESCAPE) state = GameState.MENU; break;
            case SETTINGS: if (code == KeyEvent.VK_ESCAPE) state = GameState.MENU; break;
            case WORLD_CREATE: if (code == KeyEvent.VK_ESCAPE) state = GameState.WORLD_SELECT; break;
            case CHANGELOG: if (code == KeyEvent.VK_ESCAPE) state = GameState.MENU; break;
            case CHARACTER:
                if (code == KeyEvent.VK_ESCAPE) {
                    if (skinMenuOpen) skinMenuOpen = false;
                    else state = GameState.MENU;
                }
                break;
        }
    }

    private static String commonPrefix(List<String> s) {
        if (s.isEmpty()) return "";
        String p = s.get(0);
        for (String x : s) while (!x.startsWith(p)) p = p.substring(0, p.length() - 1);
        return p;
    }

    @Override
    public void keyReleased(KeyEvent e) {
        if (e.getKeyCode() < 256) keys[e.getKeyCode()] = false;
        if (e.getKeyCode() == KeyEvent.VK_SHIFT) {
            shiftPressed = false;
            if (player != null) player.flyDown = false;
        }
        if (e.getKeyCode() == KeyEvent.VK_SPACE && player != null) player.flyUp = false;
    }

    @Override public void keyTyped(KeyEvent e) {}

    @Override
    public void mousePressed(MouseEvent e) {
        updateMouseScaled(e.getX(), e.getY());
        boolean isLeft = SwingUtilities.isLeftMouseButton(e);
        boolean isRight = SwingUtilities.isRightMouseButton(e);
        if (isLeft) mouseDown = true;
        if (isRight) rightMouseDown = true;

        if (fileBrowserOpen) {
            handleFileBrowserClick();
            return;
        }
        if (state == GameState.PLAYING && activeContainer != null) {
            if (handleContainerClick(mouseX, mouseY, isRight)) return;
            if (handleInventoryClickInContainer(mouseX, mouseY, isRight)) return;
            return;
        }
        if (state == GameState.PLAYING && inventoryOpen) {
            if (!handleInventoryClick(mouseX, mouseY, isRight)) {
                handleGameClick(e);
            }
            return;
        }
        handleClick(e);
    }

    private boolean handleInventoryClick(int mx, int my, boolean isRight) {
        int totalW = INV_COLS * SLOT, totalH = INV_ROWS * SLOT;
        int armorW = 2 * SLOT + 20;
        int craftW = 3 * SLOT + 80;
        int panelW = totalW + armorW + craftW + 60;
        int panelH = totalH + 120;
        int panelX = (SCREEN_W - panelW) / 2, panelY = (SCREEN_H - panelH) / 2;
        int startX = panelX + 20, startY = panelY + 50;

        // ==== броня ====
        int armorColX = panelX + totalW + 20;
        int armorColY = panelY + 50;
        for (int i = 0; i < 4; i++) {
            int sx = armorColX + (i % 2) * (SLOT + 4);
            int sy = armorColY + (i / 2) * (SLOT + 4);
            if (mx >= sx && mx < sx + SLOT && my >= sy && my < sy + SLOT) {
                int[] armor = {player.armorHelmet, player.armorChest, player.armorLegs, player.armorBoots};
                if (armor[i] != 0) {
                    if (draggedStack == null) {
                        draggedStack = ItemStack.of(armor[i], 1);
                        draggedFromSlot = -1;
                    } else {
                        addToInventory(ItemStack.of(armor[i], 1));
                    }
                    switch (i) {
                        case 0: player.armorHelmet = 0; break;
                        case 1: player.armorChest  = 0; break;
                        case 2: player.armorLegs   = 0; break;
                        case 3: player.armorBoots  = 0; break;
                    }
                    Sound.play(Sound.CLICK);
                    return true;
                }
                if (draggedStack != null && getArmorSlot(draggedStack.id) == i) {
                    if (i == 0) player.armorHelmet = draggedStack.id;
                    if (i == 1) player.armorChest  = draggedStack.id;
                    if (i == 2) player.armorLegs   = draggedStack.id;
                    if (i == 3) player.armorBoots  = draggedStack.id;
                    draggedStack.count--;
                    if (draggedStack.count <= 0) draggedStack = null;
                    draggedFromSlot = -1;
                    Sound.play(Sound.CLICK);
                    return true;
                }
                ItemStack heldItem = inventory[selectedSlot];
                if (draggedStack == null && heldItem != null && getArmorSlot(heldItem.id) == i) {
                    if (i == 0) player.armorHelmet = heldItem.id;
                    if (i == 1) player.armorChest  = heldItem.id;
                    if (i == 2) player.armorLegs   = heldItem.id;
                    if (i == 3) player.armorBoots  = heldItem.id;
                    heldItem.count--;
                    if (heldItem.count <= 0) inventory[selectedSlot] = null;
                    Sound.play(Sound.CLICK);
                    return true;
                }
                return true;
            }
        }

        // ==== крафт ====
        int craftX = panelX + totalW + armorW + 40, craftY = startY;
        for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) {
            int i = r * 3 + c;
            int sx = craftX + c * SLOT, sy = craftY + r * SLOT;
            if (mx >= sx && mx < sx + SLOT && my >= sy && my < sy + SLOT) {
                handleSlotClick(craftGrid, i, isRight);
                return true;
            }
        }
        int arrowX = craftX + 3 * SLOT + 15;
        int resX = arrowX + 50, resY = craftY + SLOT;
        if (mx >= resX && mx < resX + SLOT && my >= resY && my < resY + SLOT) {
            if (craftResult != null && currentRecipe != null) {
                addToInventory(craftResult.copy());
                Crafting.consumeRecipe(currentRecipe, craftGrid);
                Sound.play(Sound.MINE);
                unlock("craft");
                return true;
            }
        }

        // ==== сетка инвентаря ====
        for (int r = 0; r < INV_ROWS; r++) for (int c = 0; c < INV_COLS; c++) {
            int i = r * INV_COLS + c;
            int sx = startX + c * SLOT, sy = startY + r * SLOT;
            if (mx >= sx && mx < sx + SLOT && my >= sy && my < sy + SLOT) {
                handleSlotClick(inventory, i, isRight);
                return true;
            }
        }
        return false;
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (SwingUtilities.isLeftMouseButton(e)) mouseDown = false;
        if (SwingUtilities.isRightMouseButton(e)) rightMouseDown = false;
        if (state == GameState.PLAYING) digProgress = 0;
    }

    @Override public void mouseMoved(MouseEvent e) { updateMouseScaled(e.getX(), e.getY()); }
    @Override public void mouseDragged(MouseEvent e) { updateMouseScaled(e.getX(), e.getY()); }
    @Override public void mouseClicked(MouseEvent e) {}
    @Override public void mouseEntered(MouseEvent e) {}
    @Override public void mouseExited(MouseEvent e) {}

    @Override
    public void mouseWheelMoved(MouseWheelEvent e) {
        if (state == GameState.MODS) {
            int count = ModManager.getLoadedMods().size();
            int itemH = 90;
            int visible = (SCREEN_H - 200) / itemH;
            int maxScroll = Math.max(0, count - visible);
            modsScroll = Math.max(0, Math.min(maxScroll, modsScroll + e.getWheelRotation()));
            return;
        }
        if (fileBrowserOpen) {
            int listH = 640 - 200;
            int visible = listH / 40;
            int maxScroll = Math.max(0, browserFiles.size() - visible);
            browserScroll = Math.max(0, Math.min(maxScroll, browserScroll + e.getWheelRotation()));
            return;
        }
        if (state == GameState.CHANGELOG) { changelogScroll += e.getWheelRotation(); return; }
        if (state == GameState.CHARACTER && skinMenuOpen) {
            int panelW = 760, panelH = 620;
            int panelX = (SCREEN_W - panelW) / 2, panelY = (SCREEN_H - panelH) / 2;
            int listX = panelX + 20, listY = panelY + 110;
            int listW = panelW - 40, listH = panelH - 190;
            if (mouseX > listX && mouseX < listX + listW && mouseY > listY && mouseY < listY + listH) {
                int visible = listH / 70;
                int maxScroll = Math.max(0, skinFiles.size() - visible);
                skinScroll = Math.max(0, Math.min(maxScroll, skinScroll + e.getWheelRotation()));
                return;
            }
        }
        if (state != GameState.PLAYING) return;
        if (creativePaletteOpen && mode == GameMode.CREATIVE) {
            int total = getCreativeFilteredItems().length;
            int totalRows = (total + 8) / 9;
            int maxScroll = Math.max(0, totalRows - 5);
            creativePaletteScroll = Math.max(0, Math.min(maxScroll, creativePaletteScroll + e.getWheelRotation()));
            return;
        }
        int notches = e.getWheelRotation();
        selectedSlot = (selectedSlot + notches + INV_COLS) % INV_COLS;
    }

    private void handleClick(MouseEvent e) {
        if (state == GameState.PLAYING && chatOpen) return;
        Sound.play(Sound.CLICK);
        switch (state) {
            case MENU: handleMenuClick(); break;
            case MODS:
                if (mouseY > SCREEN_H - 140 && mouseY < SCREEN_H - 90
                    && mouseX > SCREEN_W / 2 - 150 && mouseX < SCREEN_W / 2 + 150) {
                    ModManager.loadAll(new GameContext(this));
                    addChatMessage("Mods reloaded", Color.GREEN);
                    return;
                }
                if (mouseY > SCREEN_H - 70 && mouseY < SCREEN_H - 20) state = GameState.SETTINGS;
                break;
            case WORLD_SELECT: handleWorldSelectClick(); break;
            case WORLD_CREATE: handleWorldCreateClick(); break;
            case MULTIPLAYER: handleMultiplayerClick(); break;
            case PLAYING: handleGameClick(e); break;
            case PAUSED: handlePauseClick(); break;
            case LANGUAGE: handleLanguageClick(); break;
            case ACHIEVEMENTS: if (mouseY > SCREEN_H - 70 && mouseY < SCREEN_H - 20) state = GameState.MENU; break;
            case SETTINGS: {
                int btnW = 380, btnH = 60;
                int gapX = 20, gapY = 16;
                int totalW = btnW * 2 + gapX;
                int startX = (SCREEN_W - totalW) / 2;
                int startY = 140;

                GameState[] targets = {
                    GameState.DATAPACKS,
                    GameState.LANGUAGE,
                    GameState.CHARACTER,
                    GameState.MODS,
                    GameState.ACHIEVEMENTS,
                    null  // стиль текстур — переключение
                };

                for (int i = 0; i < targets.length; i++) {
                    int col = i % 2;
                    int row = i / 2;
                    int bx = startX + col * (btnW + gapX);
                    int by = startY + row * (btnH + gapY);
                    if (mouseX > bx && mouseX < bx + btnW && mouseY > by && mouseY < by + btnH) {
                        if (i == 5) {
                            TextureStyle[] styles = TextureStyle.values();
                            selectedStyle = styles[(selectedStyle.ordinal() + 1) % styles.length];
                            TextureStyle.current = selectedStyle;
                            Textures.clearCache();
                            addChatMessage("Texture style: " + selectedStyle.label, Color.GREEN);
                            try { java.nio.file.Files.writeString(new File("texture_style.txt").toPath(), selectedStyle.name()); } catch (Exception ignored) {}
                        } else {
                            state = targets[i];
                        }
                        return;
                    }
                }

                if (mouseY > SCREEN_H - 70 && mouseY < SCREEN_H - 20) state = GameState.MENU;
                break;
            }
            case CHANGELOG: if (mouseY > SCREEN_H - 70 && mouseY < SCREEN_H - 20) state = GameState.MENU; break;
            case CHARACTER: handleCharacterClick(); break;
        }
    }

    private void drawLanguage(Graphics2D g) {
        drawPixelBackground(g);
        g.setFont(PixelFont.font(42, Font.BOLD));
        drawCenteredWithPixelShadow(g, Lang.t("lang.title"), SCREEN_W / 2, 70, new Color(255, 220, 100));

        g.setFont(PixelFont.font(14, Font.PLAIN));
        g.setColor(new Color(200, 200, 220));
        drawCentered(g, Lang.t("lang.current") + ": " + Lang.getCurrentLang(), SCREEN_W / 2, 110);
        drawCentered(g, Lang.t("lang.hint"), SCREEN_W / 2, 135);

        List<String> langs = Lang.availableLanguages();
        int startY = 180;
        int btnH = 50;
        int gap = 10;

        for (int i = 0; i < langs.size(); i++) {
            String code = langs.get(i);
            String display = code.equals("ru") ? "Русский (ru)"
                           : code.equals("en") ? "English (en)" : code;
            int bx = SCREEN_W / 2 - 200;
            int by = startY + i * (btnH + gap);
            boolean sel = Lang.getCurrentLang().equals(code);
            drawPixelButton(g, display, bx, by, 400, btnH,
                mouseX > bx && mouseX < bx + 400 && mouseY > by && mouseY < by + btnH);
            if (sel) {
                g.setColor(new Color(255, 240, 100));
                g.drawRect(bx - 4, by - 4, 408, btnH + 8);
            }
        }

        drawPixelButton(g, Lang.t("settings.back"), SCREEN_W / 2 - 150, SCREEN_H - 70, 300, 50,
            mouseY > SCREEN_H - 70 && mouseY < SCREEN_H - 20 && mouseX > SCREEN_W / 2 - 150 && mouseX < SCREEN_W / 2 + 150);
    }

    private void handleLanguageClick() {
        List<String> langs = Lang.availableLanguages();
        int startY = 180;
        int btnH = 50;
        int gap = 10;

        for (int i = 0; i < langs.size(); i++) {
            String code = langs.get(i);
            int bx = SCREEN_W / 2 - 200;
            int by = startY + i * (btnH + gap);
            if (mouseX > bx && mouseX < bx + 400 && mouseY > by && mouseY < by + btnH) {
                Lang.setCurrentLang(code);
                addChatMessage("Language: " + code, Color.GREEN);
                System.out.println("[Lang] Switched to " + code + " (" + Lang.t("menu.single") + ")");
                repaint();
                return;
            }
        }

        if (mouseY > SCREEN_H - 70 && mouseY < SCREEN_H - 20
            && mouseX > SCREEN_W / 2 - 150 && mouseX < SCREEN_W / 2 + 150) {
            state = GameState.SETTINGS;
        }
    }

    private void drawDatapacks(Graphics2D g) {
        drawPixelBackground(g);
        g.setFont(PixelFont.font(42, Font.BOLD));
        drawCenteredWithPixelShadow(g, Lang.t("settings.datapacks"), SCREEN_W / 2, 70, new Color(255, 220, 100));

        g.setFont(PixelFont.font(14, Font.PLAIN));
        g.setColor(new Color(200, 200, 220));
        drawCentered(g, "datapacks/ folder", SCREEN_W / 2, SCREEN_H / 2 - 20);
        drawCentered(g, "Put .json files there", SCREEN_W / 2, SCREEN_H / 2 + 10);

        drawPixelButton(g, Lang.t("settings.back"), SCREEN_W / 2 - 150, SCREEN_H - 70, 300, 50,
            mouseY > SCREEN_H - 70 && mouseY < SCREEN_H - 20 && mouseX > SCREEN_W / 2 - 150 && mouseX < SCREEN_W / 2 + 150);
    }

    private void loadSkinFromFile() {
        fileBrowserOpen = true;
        browserDir = new File("skins");
        if (!browserDir.exists()) browserDir.mkdirs();
        refreshBrowserList();
        browserSelected = -1;
        browserScroll = 0;
        browserPreview = null;
    }

    private void refreshBrowserList() {
        browserFiles.clear();
        File[] files = browserDir.listFiles();
        if (files != null) {
            java.util.Arrays.sort(files, (a, b) -> {
                if (a.isDirectory() && !b.isDirectory()) return -1;
                if (!a.isDirectory() && b.isDirectory()) return 1;
                return a.getName().compareToIgnoreCase(b.getName());
            });
            for (File f : files) {
                if (f.isDirectory()) browserFiles.add(f);
                else if (f.getName().toLowerCase().endsWith(".png")) browserFiles.add(f);
            }
        }
    }

    private void drawFileBrowser(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 200));
        g.fillRect(0, 0, SCREEN_W, SCREEN_H);

        int panelW = 900, panelH = 640;
        int panelX = (SCREEN_W - panelW) / 2, panelY = (SCREEN_H - panelH) / 2;
        drawPixelPanel(g, panelX, panelY, panelW, panelH);

        g.setFont(PixelFont.font(24, Font.BOLD));
        g.setColor(new Color(0, 0, 0));
        g.drawString("ВЫБОР СКИНА", panelX + 22, panelY + 34);
        g.setColor(new Color(255, 220, 100));
        g.drawString("ВЫБОР СКИНА", panelX + 20, panelY + 32);

        g.setFont(PixelFont.font(12, Font.PLAIN));
        g.setColor(new Color(180, 180, 200));
        String path = browserDir.getAbsolutePath();
        if (path.length() > 70) path = "..." + path.substring(path.length() - 67);
        g.drawString(path, panelX + 20, panelY + 58);

        int upX = panelX + panelW - 260, upY = panelY + 40;
        drawPixelButton(g, "↑ Вверх", upX, upY, 120, 32,
            mouseX > upX && mouseX < upX + 120 && mouseY > upY && mouseY < upY + 32);

        int refX = panelX + panelW - 130, refY = panelY + 40;
        drawPixelButton(g, "Обновить", refX, refY, 110, 32,
            mouseX > refX && mouseX < refX + 110 && mouseY > refY && mouseY < refY + 32);

        int listX = panelX + 20, listY = panelY + 85;
        int listW = 520, listH = panelH - 200;
        g.setColor(new Color(30, 30, 45));
        g.fillRect(listX, listY, listW, listH);
        g.setColor(new Color(100, 100, 130));
        g.drawRect(listX, listY, listW, listH);

        int itemH = 40;
        int visible = listH / itemH;
        int maxScroll = Math.max(0, browserFiles.size() - visible);
        browserScroll = Math.max(0, Math.min(maxScroll, browserScroll));

        for (int i = 0; i < visible && i + browserScroll < browserFiles.size(); i++) {
            File f = browserFiles.get(i + browserScroll);
            int y = listY + i * itemH;
            boolean hover = mouseX > listX + 4 && mouseX < listX + listW - 4
                && mouseY > y + 2 && mouseY < y + itemH - 2;
            boolean selected = browserSelected == i + browserScroll;

            g.setColor(selected ? new Color(120, 90, 40, 220)
                : (hover ? new Color(60, 60, 80, 220) : new Color(40, 40, 55, 180)));
            g.fillRect(listX + 4, y + 2, listW - 8, itemH - 4);
            if (selected) {
                g.setColor(new Color(255, 220, 100));
                g.drawRect(listX + 4, y + 2, listW - 8, itemH - 4);
            }

            if (f.isDirectory()) {
                g.drawImage(Textures.get(World.CHEST), listX + 12, y + 6, 28, 28, null);
            } else {
                try {
                    BufferedImage thumb = javax.imageio.ImageIO.read(f);
                    if (thumb != null) g.drawImage(thumb, listX + 12, y + 6, 28, 28, null);
                } catch (Exception ignored) {}
            }

            g.setFont(PixelFont.font(14, Font.BOLD));
            g.setColor(f.isDirectory() ? new Color(180, 220, 255) : Color.WHITE);
            String name = f.getName();
            if (name.length() > 40) name = name.substring(0, 37) + "...";
            g.drawString(name, listX + 50, y + 26);

            if (!f.isDirectory()) {
                g.setFont(PixelFont.font(10, Font.PLAIN));
                g.setColor(new Color(140, 140, 160));
                long size = f.length();
                String sizeStr = size < 1024 ? size + " B" : (size / 1024) + " KB";
                g.drawString(sizeStr, listX + listW - 80, y + 26);
            }
        }

        if (maxScroll > 0) {
            int barX = listX + listW - 10, barY = listY, barH = listH;
            g.setColor(new Color(60, 60, 80));
            g.fillRect(barX, barY, 8, barH);
            int thumbH = Math.max(20, barH * visible / browserFiles.size());
            int thumbY = barY + (barH - thumbH) * browserScroll / maxScroll;
            g.setColor(new Color(160, 160, 200));
            g.fillRect(barX, thumbY, 8, thumbH);
        }

        int prevX = panelX + 560, prevY = panelY + 85;
        int prevW = 320, prevH = 320;
        g.setColor(new Color(20, 20, 30));
        g.fillRect(prevX, prevY, prevW, prevH);
        g.setColor(new Color(100, 100, 130));
        g.drawRect(prevX, prevY, prevW, prevH);

        if (browserPreview != null) {
            int pw = browserPreview.getWidth(), ph = browserPreview.getHeight();
            double s = Math.min((prevW - 20) / (double) pw, (prevH - 20) / (double) ph);
            int dw = (int) (pw * s), dh = (int) (ph * s);
            int dx = prevX + (prevW - dw) / 2, dy = prevY + (prevH - dh) / 2;
            g.drawImage(browserPreview, dx, dy, dw, dh, null);

            g.setFont(PixelFont.font(11, Font.PLAIN));
            g.setColor(new Color(180, 180, 200));
            g.drawString(pw + "×" + ph, prevX + 10, prevY + prevH - 10);
        } else {
            g.setFont(PixelFont.font(14, Font.BOLD));
            g.setColor(new Color(120, 120, 140));
            g.drawString("Превью", prevX + 20, prevY + 40);
            g.setFont(PixelFont.font(11, Font.PLAIN));
            g.drawString("Выберите PNG", prevX + 20, prevY + 60);
        }

        if (browserSelected >= 0 && browserSelected < browserFiles.size()) {
            File f = browserFiles.get(browserSelected);
            g.setFont(PixelFont.font(13, Font.BOLD));
            g.setColor(Color.WHITE);
            String n = f.getName();
            if (n.length() > 40) n = n.substring(0, 37) + "...";
            g.drawString(n, prevX, prevY + prevH + 30);
        }

        int btnY = panelY + panelH - 60;
        int openX = panelX + 20;
        drawPixelButton(g, "Открыть [Enter]", openX, btnY, 220, 48,
            mouseX > openX && mouseX < openX + 220 && mouseY > btnY && mouseY < btnY + 48);

        int cancelX = panelX + 260;
        drawPixelButton(g, "Отмена [Esc]", cancelX, btnY, 200, 48,
            mouseX > cancelX && mouseX < cancelX + 200 && mouseY > btnY && mouseY < btnY + 48);
    }

    private void handleCharacterClick() {
        System.out.println("[SKIN] handleCharacterClick, skinMenuOpen=" + skinMenuOpen);
        if (skinMenuOpen) {
            handleSkinMenuClick();
            return;
        }

        int bottomY = SCREEN_H - 70;
        int btnH = 50;
        int gap = 20;
        int totalW = 300 + 200 + 200 + gap * 2;
        int startX = (SCREEN_W - totalW) / 2;

        // «Загрузить/Сменить скин» → открывает меню скинов
        int loadX = startX;
        if (mouseX > loadX && mouseX < loadX + 300 && mouseY > bottomY && mouseY < bottomY + btnH) {
            refreshSkinList();
            skinMenuOpen = true;
            skinSelected = -1;
            return;
        }

        if (skinImage != null) {
            int clearX = startX + 300 + gap;
            if (mouseX > clearX && mouseX < clearX + 200 && mouseY > bottomY && mouseY < bottomY + btnH) {
                skinImage = null;
                try { java.nio.file.Files.deleteIfExists(new File("skin.txt").toPath()); } catch (Exception ignored) {}
                addChatMessage("Скин убран — используется дефолтный", Color.GREEN);
                return;
            }
        }

        int backX = startX + 300 + (skinImage != null ? gap + 200 + gap : gap);
        if (mouseX > backX && mouseX < backX + 200 && mouseY > bottomY && mouseY < bottomY + btnH) {
            state = GameState.MENU;
            return;
        }

        Color[] palette = {
            new Color(240, 200, 160), new Color(200, 150, 110), new Color(140, 90, 60),
            new Color(80, 50, 30),    new Color(240, 240, 240), new Color(200, 200, 210),
            new Color(80, 110, 200),  new Color(200, 60, 60),   new Color(60, 160, 80),
            new Color(255, 220, 60),  new Color(150, 80, 180),  new Color(30, 30, 30)
        };
        int startY = 250;
        for (int row = 0; row < 4; row++) {
            int ry = startY + row * 60;
            for (int i = 0; i < palette.length; i++) {
                int cx = 200 + i * 45;
                if (mouseX > cx && mouseX < cx + 36 && mouseY > ry && mouseY < ry + 36) {
                    switch (row) {
                        case 0: charSkinColor  = palette[i]; break;
                        case 1: charShirtColor = palette[i]; break;
                        case 2: charPantsColor = palette[i]; break;
                        case 3: charHairColor  = palette[i]; break;
                    }
                    Sound.play(Sound.CLICK);
                    return;
                }
            }
        }

        int hairY = startY + 4 * 60 + 10;
        for (int i = 0; i < 3; i++) {
            int cx = 200 + i * 130;
            if (mouseX > cx && mouseX < cx + 120 && mouseY > hairY && mouseY < hairY + 36) {
                charHairStyle = i;
                Sound.play(Sound.CLICK);
                return;
            }
        }
    }

    private void handleFileBrowserClick() {
        int panelW = 900, panelH = 640;
        int panelX = (SCREEN_W - panelW) / 2, panelY = (SCREEN_H - panelH) / 2;

        int upX = panelX + panelW - 260, upY = panelY + 40;
        if (mouseX > upX && mouseX < upX + 120 && mouseY > upY && mouseY < upY + 32) {
            File parent = browserDir.getParentFile();
            if (parent != null && parent.exists()) {
                browserDir = parent;
                refreshBrowserList();
                browserSelected = -1;
                browserScroll = 0;
                browserPreview = null;
            }
            return;
        }

        int refX = panelX + panelW - 130, refY = panelY + 40;
        if (mouseX > refX && mouseX < refX + 110 && mouseY > refY && mouseY < refY + 32) {
            refreshBrowserList();
            browserSelected = -1;
            browserScroll = 0;
            browserPreview = null;
            return;
        }

        int listX = panelX + 20, listY = panelY + 85;
        int listW = 520, listH = panelH - 200;
        int itemH = 40;
        if (mouseX > listX && mouseX < listX + listW && mouseY > listY && mouseY < listY + listH) {
            int idx = (mouseY - listY) / itemH + browserScroll;
            if (idx >= 0 && idx < browserFiles.size()) {
                browserSelected = idx;
                File f = browserFiles.get(idx);
                if (f.isDirectory()) {
                    browserDir = f;
                    refreshBrowserList();
                    browserSelected = -1;
                    browserScroll = 0;
                    browserPreview = null;
                } else {
                    try { browserPreview = javax.imageio.ImageIO.read(f); } catch (Exception ignored) {}
                }
            }
            return;
        }

        int btnY = panelY + panelH - 60;
        int openX = panelX + 20;
        if (mouseX > openX && mouseX < openX + 220 && mouseY > btnY && mouseY < btnY + 48) {
            openSelectedBrowserFile();
            return;
        }
        int cancelX = panelX + 260;
        if (mouseX > cancelX && mouseX < cancelX + 200 && mouseY > btnY && mouseY < btnY + 48) {
            fileBrowserOpen = false;
            return;
        }
    }

    private void openSelectedBrowserFile() {
        if (browserSelected < 0 || browserSelected >= browserFiles.size()) return;
        File f = browserFiles.get(browserSelected);
        if (f.isDirectory()) {
            browserDir = f;
            refreshBrowserList();
            browserSelected = -1;
            browserScroll = 0;
            browserPreview = null;
            return;
        }
        loadSkinFile(f);
        fileBrowserOpen = false;
    }

    private void handleSkinMenuClick() {
        System.out.println("[SKIN] handleSkinMenuClick, mouseX=" + mouseX + " mouseY=" + mouseY + " skinFiles=" + skinFiles.size());
        int panelW = 760, panelH = 620;
        int panelX = (SCREEN_W - panelW) / 2, panelY = (SCREEN_H - panelH) / 2;

        // кнопка «Обновить»
        int refX = panelX + panelW - 200, refY = panelY + 50;
        if (mouseX > refX && mouseX < refX + 180 && mouseY > refY && mouseY < refY + 40) {
            refreshSkinList();
            addChatMessage("Список скинов обновлён (" + skinFiles.size() + ")", Color.GREEN);
            return;
        }

        // клик по списку
        int listX = panelX + 20, listY = panelY + 110;
        int listW = panelW - 40, listH = panelH - 190;
        int itemH = 70;
        if (mouseX > listX && mouseX < listX + listW && mouseY > listY && mouseY < listY + listH) {
            int idx = (mouseY - listY) / itemH + skinScroll;
            if (idx >= 0 && idx < skinFiles.size()) {
                skinSelected = idx;
                loadSkinFile(skinFiles.get(idx));
                return;
            }
        }

        // кнопки внизу
        int btnY = panelY + panelH - 60;
        int backX = panelX + 20;
        if (mouseX > backX && mouseX < backX + 200 && mouseY > btnY && mouseY < btnY + 44) {
            skinMenuOpen = false;
            return;
        }
        if (skinImage != null) {
            int clearX = panelX + 240;
            if (mouseX > clearX && mouseX < clearX + 200 && mouseY > btnY && mouseY < btnY + 44) {
                skinImage = null;
                try { java.nio.file.Files.deleteIfExists(new File("skin.txt").toPath()); } catch (Exception ignored) {}
                addChatMessage("Скин убран — используется дефолтный", Color.GREEN);
                return;
            }
        }

        // клик мимо — закрыть
        if (mouseX < panelX || mouseX > panelX + panelW || mouseY < panelY || mouseY > panelY + panelH) {
            skinMenuOpen = false;
        }
    }

    private void loadSkinFile(File f) {
        System.out.println("[SKIN] loadSkinFile вызван: " + f.getAbsolutePath());
        try {
            BufferedImage img = javax.imageio.ImageIO.read(f);
            System.out.println("[SKIN] read = " + (img == null ? "null" : img.getWidth() + "x" + img.getHeight()));
            if (img == null) { addChatMessage("Не удалось прочитать PNG", Color.RED); return; }
            skinImage = img;
            System.out.println("[SKIN] skinImage = " + (skinImage != null ? "OK" : "null"));
            addChatMessage("Скин загружен: " + f.getName(), Color.GREEN);
            java.nio.file.Files.writeString(new File("skin.txt").toPath(), f.getAbsolutePath());
        } catch (Exception ex) {
            System.out.println("[SKIN] exception: " + ex);
            ex.printStackTrace();
            addChatMessage("Ошибка: " + ex.getMessage(), Color.RED);
        }
    }

    private void handleMenuClick() {
        int btnW = 280;
        int btnH = 46;
        int gapX = 20;
        int gapY = 12;

        int totalRowW = btnW * 2 + gapX;
        int rowStartX = (SCREEN_W - totalRowW) / 2;

        int topX = rowStartX;
        int topW = totalRowW;
        int topY = 200;

        if (mouseX > topX && mouseX < topX + topW && mouseY > topY && mouseY < topY + btnH) {
            state = GameState.WORLD_SELECT;
            return;
        }

        GameState[][] targets = {
            { GameState.MULTIPLAYER, GameState.CHANGELOG },
            { GameState.SETTINGS,    null }
        };

        int firstRowY = topY + btnH + gapY + 16;
        for (int r = 0; r < targets.length; r++) {
            int rowY = firstRowY + r * (btnH + gapY);
            for (int c = 0; c < 2; c++) {
                int bx = rowStartX + c * (btnW + gapX);
                if (mouseX > bx && mouseX < bx + btnW && mouseY > rowY && mouseY < rowY + btnH) {
                    if (targets[r][c] == null) System.exit(0);
                    else state = targets[r][c];
                    return;
                }
            }
        }
    }

    private void handleWorldSelectClick() {
        int listX = 60, listY = 120, itemH = 60, listW = 520;
        for (int i = 0; i < Math.min(worldSaves.size(), 6); i++) {
            int y = listY + i * itemH;
            if (mouseY > y && mouseY < y + itemH - 6 && mouseX > listX && mouseX < listX + listW) { selectedWorldIndex = i; loadSelectedWorld(); return; }
        }
        if (mouseY > 520 && mouseY < 570) {
            if (mouseX > 60 && mouseX < 310) { state = GameState.WORLD_CREATE; inputSeed = ""; typingSeed = true; return; }
            if (mouseX > 330 && mouseX < 580 && !worldSaves.isEmpty()) { loadSelectedWorld(); return; }
        }
        if (mouseY > 580 && mouseY < 630) {
            if (mouseX > 60 && mouseX < 260) { state = GameState.MENU; return; }
            if (mouseX > 330 && mouseX < 580 && !worldSaves.isEmpty()) { deleteWorld(); return; }
        }
    }

    private void handleWorldCreateClick() {
        if (mouseY > 240 && mouseY < 290 && mouseX > SCREEN_W / 2 - 250 && mouseX < SCREEN_W / 2 + 250) { typingSeed = true; return; }
        if (mouseY > 380 && mouseY < 435 && mouseX > SCREEN_W / 2 - 220 && mouseX < SCREEN_W / 2 + 220) { createWorldWithSeed(); return; }
        if (mouseY > 460 && mouseY < 510 && mouseX > SCREEN_W / 2 - 150 && mouseX < SCREEN_W / 2 + 150) { state = GameState.WORLD_SELECT; typingSeed = false; return; }
        typingSeed = false;
    }

    private void handleMultiplayerClick() {
        List<ServerList.Entry> servers = ServerList.load();
        for (int i = 0; i < Math.min(servers.size(), 5); i++) {
            int y = 160 + i * 50;
            if (mouseX > 470 && mouseX < 550 && mouseY > y + 8 && mouseY < y + 36) {
                mpAddress = servers.get(i).address;
                startMultiplayerClient();
                return;
            }
            if (mouseX > 60 && mouseX < 560 && mouseY > y && mouseY < y + 44) {
                mpAddress = servers.get(i).address;
                return;
            }
        }
        if (mouseY > 430 && mouseY < 460 && mouseX > 60 && mouseX < 560) {
            typingMpAddress = true;
            return;
        }
        if (mouseX > 60 && mouseX < 300 && mouseY > 450 && mouseY < 500) {
            List<ServerList.Entry> list = ServerList.load();
            list.add(new ServerList.Entry("Server " + (list.size() + 1), mpAddress, 25565));
            ServerList.save(list);
            addChatMessage("Server added", Color.GREEN);
            return;
        }
        if (mouseX > 320 && mouseX < 560 && mouseY > 450 && mouseY < 500) {
            startMultiplayerHost();
            return;
        }
        if (mouseY > SCREEN_H - 70 && mouseY < SCREEN_H - 20
            && mouseX > SCREEN_W / 2 - 150 && mouseX < SCREEN_W / 2 + 150) {
            state = GameState.MENU;
            typingMpAddress = false;
            return;
        }
        typingMpAddress = false;
    }

    private void handlePauseClick() {
        if (mouseX < SCREEN_W / 2 - 200 || mouseX > SCREEN_W / 2 + 200) return;
        if (mouseY > SCREEN_H / 2 - 40 && mouseY < SCREEN_H / 2 + 15) state = GameState.PLAYING;
        else if (mouseY > SCREEN_H / 2 + 30 && mouseY < SCREEN_H / 2 + 85) saveCurrentWorld();
        else if (mouseY > SCREEN_H / 2 + 100 && mouseY < SCREEN_H / 2 + 155) backToMenu();
    }

    private void handleGameClick(MouseEvent e) {
        if (player == null || world == null) return;
        boolean isHostOrSolo = (mp == null) || mp.isHost();
        boolean isLeft = SwingUtilities.isLeftMouseButton(e);
        boolean isRight = SwingUtilities.isRightMouseButton(e);

        // ---- житель (торговля) ----
        if (activeVillager != null) {
            if (isRight) { activeVillager = null; return; }
            if (isLeft) { handleTradeClick(mouseX, mouseY); return; }
        }

        // ---- креативная палитра ----
        if (creativePaletteOpen && mode == GameMode.CREATIVE) {
            if (isRight) { creativePaletteOpen = false; return; }
            if (isLeft) { handleCreativePaletteClick(mouseX, mouseY); return; }
        }

        // ---- инвентарь / контейнер ----
        if (inventoryOpen && handleInventoryClick(mouseX, mouseY, isRight)) return;
        if (activeContainer != null && handleContainerClick(mouseX, mouseY, isRight)) return;

        ItemStack held = inventory[selectedSlot];

        // ---- клик по хотбару ----
        int totalW = INV_COLS * SLOT;
        int startX = (SCREEN_W - totalW) / 2;
        int startY = SCREEN_H - SLOT - 10;
        if (mouseY >= startY && mouseY < startY + SLOT) {
            int idx = (mouseX - startX) / SLOT;
            if (idx >= 0 && idx < INV_COLS) {
                if (draggedStack != null) {
                    // кладём предмет из руки в слот
                    if (inventory[idx] == null) {
                        inventory[idx] = draggedStack;
                        draggedStack = null;
                        draggedFromSlot = -1;
                    } else if (inventory[idx].id == draggedStack.id) {
                        int space = 999 - inventory[idx].count;
                        int move = Math.min(space, draggedStack.count);
                        inventory[idx].count += move;
                        draggedStack.count -= move;
                        if (draggedStack.count <= 0) { draggedStack = null; draggedFromSlot = -1; }
                    } else {
                        // обмен
                        ItemStack tmp = inventory[idx];
                        inventory[idx] = draggedStack;
                        draggedStack = tmp;
                    }
                } else {
                    selectedSlot = idx;
                }
                return;
            }
        }

        // ---- клик по слотам брони ----
        int armorX = startX + totalW + 16;
        int armorY = startY;
        if (mouseY >= armorY && mouseY < armorY + SLOT && mouseX >= armorX) {
            int idx = (mouseX - armorX) / SLOT;
            if (idx >= 0 && idx < 4) {
                int[] armor = {player.armorHelmet, player.armorChest, player.armorLegs, player.armorBoots};

                // слот занят → снять в инвентарь
                if (armor[idx] != 0) {
                    addToInventory(ItemStack.of(armor[idx], 1));
                    switch (idx) {
                        case 0: player.armorHelmet = 0; break;
                        case 1: player.armorChest  = 0; break;
                        case 2: player.armorLegs   = 0; break;
                        case 3: player.armorBoots  = 0; break;
                    }
                    Sound.play(Sound.CLICK);
                    return;
                }

                // слот пуст → надеть из руки
                if (held != null && getArmorSlot(held.id) == idx) {
                    if (idx == 0) player.armorHelmet = held.id;
                    if (idx == 1) player.armorChest  = held.id;
                    if (idx == 2) player.armorLegs   = held.id;
                    if (idx == 3) player.armorBoots  = held.id;
                    held.count--;
                    if (held.count <= 0) inventory[selectedSlot] = null;
                    Sound.play(Sound.CLICK);
                    return;
                }
                return; // клик по слоту брони — больше ничего не делаем
            }
        }

        // ---- мировые координаты ----
        int wx = (int) ((mouseX + player.cameraX) / TILE);
        int wy = (int) ((mouseY + player.cameraY) / TILE);
        if (!world.inBounds(wx, wy)) return;

        // ---- радиус взаимодействия ----
        double pdx = wx * TILE - player.x;
        double pdy = wy * TILE - player.y;
        if (pdx * pdx + pdy * pdy > (6 * TILE) * (6 * TILE)) return;

        // =====================================================================
        // ПКМ
        // =====================================================================
        if (isRight) {
            // 1) Житель — открыть торговлю
            for (Villager v : villagers) {
                if (wx * TILE >= v.x - 10 && wx * TILE <= v.x + Player.W + 10
                        && wy * TILE >= v.y - 10 && wy * TILE <= v.y + Player.H + 10) {
                    activeVillager = v;
                    return;
                }
            }

            int clickedBlock = world.getBlock(wx, wy);

            if (clickedBlock == World.BARREL) { openContainer(wx, wy, World.BARREL); return; }
            if (clickedBlock == World.CAULDRON) { openContainer(wx, wy, World.CAULDRON); return; }
            if (clickedBlock == World.STONE_FURNACE) { openContainer(wx, wy, World.FURNACE); return; }
            if (clickedBlock == World.BED) {
                spawnX = wx; spawnY = wy;
                addChatMessage("Точка спавна установлена", Color.GREEN);
                return;
            }

            // 2) Дверь — открыть/закрыть
            if (clickedBlock == World.DOOR_CLOSED || clickedBlock == World.DOOR_OPEN) {
                int newState = clickedBlock == World.DOOR_CLOSED ? World.DOOR_OPEN : World.DOOR_CLOSED;
                world.setBlock(wx, wy, newState);
                if (mp != null) mp.sendBlockChange(wx, wy, newState);
                return;
            }

            // 3) Контейнеры — открыть
            if (clickedBlock == World.CHEST || clickedBlock == World.FURNACE
                    || clickedBlock == World.WORKBENCH || clickedBlock == World.CRAFT_TABLE) {
                openContainer(wx, wy, clickedBlock);
                return;
            }

            // 4) Установка фона (стены)
            ItemStack heldCheck = inventory[selectedSlot];
            if (heldCheck != null && isBgBlock(heldCheck.id)
                    && world.getBackground(wx, wy) == World.AIR) {
                world.setBackground(wx, wy, heldCheck.id);
                if (mode == GameMode.SURVIVAL) {
                    heldCheck.count--;
                    if (heldCheck.count <= 0) inventory[selectedSlot] = null;
                }
                if (mp != null) mp.sendBgChange(wx, wy, heldCheck.id);
                return;
            }

            // 5) Установка блока
            if (heldCheck != null && world.getBlock(wx, wy) == World.AIR
                    && !ToolUtil.isTool(heldCheck.id)) {
                int bx = (int) (player.x / TILE);
                int by = (int) (player.y / TILE);
                boolean inside = (wx == bx || wx == bx + (Player.W / TILE))
                        && (wy == by || wy == by + 1);
                if (!inside) {
                    if (mode == GameMode.CREATIVE) {
                        world.setBlock(wx, wy, heldCheck.id);
                        if (mp != null) mp.sendBlockChange(wx, wy, heldCheck.id);
                        ModManager.blockPlace(wx, wy, heldCheck.id);
                    } else if (heldCheck.count > 0) {
                        world.setBlock(wx, wy, heldCheck.id);
                        if (mp != null) mp.sendBlockChange(wx, wy, heldCheck.id);
                        ModManager.blockPlace(wx, wy, heldCheck.id);
                        heldCheck.count--;
                        if (heldCheck.count <= 0) inventory[selectedSlot] = null;
                    }
                }
            }
            return;
        }

        if (!isLeft) return;

        // =====================================================================
        // ЛКМ
        // =====================================================================

        // 1) Атака других игроков
        for (RemotePlayer rp : remotePlayers) {
            if (wx * TILE >= rp.x - 4 && wx * TILE <= rp.x + Player.W + 4
                    && wy * TILE >= rp.y - 4 && wy * TILE <= rp.y + Player.H + 4) {
                int dmg = ToolUtil.getSwordDamage(held);
                if (mp != null) mp.sendDamage(rp.id, dmg);
                floaters.add(new FloatingText("-" + dmg, rp.x, rp.y - 10, new Color(255, 100, 100)));
                return;
            }
        }

        // 2) Атака мирных мобов
        for (Iterator<PeacefulMob> it = peacefulMobs.iterator(); it.hasNext();) {
            PeacefulMob pm = it.next();
            if (wx * TILE >= pm.x - 4 && wx * TILE <= pm.x + PeacefulMob.W + 4
                    && wy * TILE >= pm.y - 4 && wy * TILE <= pm.y + PeacefulMob.H + 4) {
                it.remove();
                Random rnd = new Random();
                switch (pm.type) {
                    case 0: addToInventory(ItemStack.of(World.MEAT_RAW, 2 + rnd.nextInt(2))); break;
                    case 1: addToInventory(ItemStack.of(World.MEAT_RAW, 1)); break;
                    case 2: addToInventory(ItemStack.of(World.MEAT_RAW, 1)); break;
                    case 3: addToInventory(ItemStack.of(World.WOOL_ITEM, 2)); break;
                    case PeacefulMob.TYPE_COW: addToInventory(ItemStack.of(World.MEAT_RAW, 2 + rnd.nextInt(2))); break;
                    case PeacefulMob.TYPE_PIG: addToInventory(ItemStack.of(World.MEAT_RAW, 1 + rnd.nextInt(2))); break;
                    case PeacefulMob.TYPE_CHICKEN: addToInventory(ItemStack.of(World.MEAT_RAW, 1)); break;
                }
                addXp(2);
                Sound.play(Sound.HIT);
                return;
            }
        }

        // 3) Атака монстров
        Monster target = null;
        for (Monster m : monsters) {
            if (wx * TILE >= m.x - 4 && wx * TILE <= m.x + Monster.W + 4
                    && wy * TILE >= m.y - 4 && wy * TILE <= m.y + Monster.H + 4) {
                target = m;
                break;
            }
        }
        if (target != null && isHostOrSolo) {
            int dmg2 = ToolUtil.getSwordDamage(held);
            int sharp = Enchant.getLevel(held, Enchant.SHARPNESS);
            if (sharp > 0) dmg2 += sharp * 3;
            if (player.strengthTimer > 0) dmg2 = (int) (dmg2 * 1.5);
            int fire = Enchant.getLevel(held, Enchant.FIRE_ASPECT);
            if (fire > 0) {
                target.fireTicks = fire * 60;
            }
            if (mp != null && target.mpId >= 0) {
                MonsterDamagePacket dp = new MonsterDamagePacket();
                dp.id = target.mpId;
                dp.dmg = dmg2;
                mp.send(dp);
            }
            target.hp -= dmg2;
            floaters.add(new FloatingText("-" + dmg2, target.x, target.y - 10, new Color(255, 100, 100)));
            Sound.play(Sound.HIT);
            if (target.hp <= 0) {
                target.dead = true;
                ModManager.monsterKilled(target.type);
                if (target.isBoss) {
                    defeatedBosses.add(target.bossType);
                    activeBoss = null;
                    if (target.bossType == 100) {
                        addToInventory(ItemStack.of(World.COIN_GOLD, 50));
                        addToInventory(ItemStack.of(World.IRON_INGOT, 10));
                        unlock("boss_slime");
                    } else if (target.bossType == 101) {
                        addToInventory(ItemStack.of(World.COIN_GOLD, 100));
                        addToInventory(ItemStack.of(World.GOLD_INGOT, 10));
                        unlock("boss_eye");
                    } else if (target.bossType == 102) {
                        addToInventory(ItemStack.of(World.COIN_GOLD, 200));
                        addToInventory(ItemStack.of(World.DIAMOND_GEM, 5));
                        unlock("boss_skeleton");
                    } else if (target.bossType == 103) {
                        addToInventory(ItemStack.of(World.COIN_GOLD, 1000));
                        addToInventory(ItemStack.of(World.HELL_CROWN, 1));
                        unlock("boss_hell");
                        addChatMessage("КОРОЛЬ АД ПОВЕРЖЕН! Игра пройдена!", new Color(255, 220, 100));
                    }
                    addChatMessage("Босс побеждён!", new Color(255, 220, 100));
                }
                Random rnd = new Random();
                addToInventory(ItemStack.of(World.COIN_GOLD, 1 + rnd.nextInt(3)));
                ItemStack loot = target.type == 0 ? ItemStack.of(World.STONE, 1 + rnd.nextInt(2))
                        : target.type == 1 ? ItemStack.of(World.DIRT, 1 + rnd.nextInt(2))
                        : ItemStack.of(World.GRASS, 1);
                addToInventory(loot);
                addXp(3 + rnd.nextInt(3));
                unlock("first_monster");
            }
            return;
        }

        // 4) Ведро — набрать жидкость
        if (held != null && held.id == World.BUCKET_EMPTY && world.getLiquid(wx, wy) > 0) {
            int lvl = world.getLiquid(wx, wy);
            boolean isLava = lvl >= 8;
            world.setLiquid(wx, wy, 0);
            held.id = isLava ? World.BUCKET_LAVA : World.BUCKET_WATER;
            if (mp != null) mp.sendBlockChange(wx, wy, World.AIR);
            Sound.play(Sound.CLICK);
            return;
        }
        if (held != null && (held.id == World.BUCKET_WATER || held.id == World.BUCKET_LAVA)) {
            if (world.getBlock(wx, wy) == World.AIR && world.getLiquid(wx, wy) == 0) {
                boolean isLava = held.id == World.BUCKET_LAVA;
                world.setLiquid(wx, wy, isLava ? 8 : 7);
                held.id = World.BUCKET_EMPTY;
                Sound.play(Sound.CLICK);
                return;
            }
        }

        // 5) Еда
        if (isRight && held != null) {
            // (эта ветка недостижима — isRight уже вернулся выше, оставлено для совместимости)
        }
        if (held != null) {
            int heal = 0, sat = 0;
            switch (held.id) {
                case World.BREAD: heal = 5; sat = 30; break;
                case World.APPLE: heal = 3; sat = 20; break;
                case World.MEAT_COOKED: heal = 10; sat = 50; break;
                case World.MEAT_RAW: heal = 3; sat = 15; break;
                case World.MUSHROOM_SOUP: heal = 8; sat = 40; break;
                case World.GOLDEN_APPLE: heal = 50; sat = 100; break;
                case World.CARROT: heal = 2; sat = 10; break;
            }
            if (heal > 0) {
                player.hp = Math.min(player.maxHp, player.hp + heal);
                player.satiety = Math.min(player.satietyMax, player.satiety + sat);
                player.hunger = Math.min(player.maxHunger, player.hunger + sat * 0.5);
                held.count--;
                if (held.count <= 0) inventory[selectedSlot] = null;
                Sound.play(Sound.TRADE);
                floaters.add(new FloatingText("+" + heal + " HP, +" + sat + " еды",
                        player.x, player.y - 30, new Color(120, 255, 120)));
                return;
            }
        }

        // 6) Зелья
        if (held != null) {
            int effect = 0;
            switch (held.id) {
                case World.POTION_HEAL:
                    player.hp = Math.min(player.maxHp, player.hp + 50);
                    floaters.add(new FloatingText("+50 HP", player.x, player.y - 30, new Color(255, 100, 200)));
                    break;
                case World.POTION_STRENGTH: player.strengthTimer = 600; break;
                case World.POTION_SPEED:    player.speedTimer = 600; break;
                case World.POTION_REGEN:    player.regenTimer = -100; break;
                case World.POTION_NIGHT:    player.nightVisionTimer = 1200; break;
                case World.POTION_FIRE:     player.fireResistTimer = 1200; break;
                default: effect = -1;
            }
            if (effect != -1) {
                held.count--;
                if (held.count <= 0) inventory[selectedSlot] = null;
                Sound.play(Sound.TRADE);
                return;
            }
        }

        // 7) Дверь — сломать (ЛКМ)
        int clickedBlock = world.getBlock(wx, wy);
        if (clickedBlock == World.DOOR_CLOSED || clickedBlock == World.DOOR_OPEN) {
            int otherY = (world.getBlock(wx, wy - 1) == World.DOOR_CLOSED
                    || world.getBlock(wx, wy - 1) == World.DOOR_OPEN) ? wy - 1
                    : (world.getBlock(wx, wy + 1) == World.DOOR_CLOSED
                    || world.getBlock(wx, wy + 1) == World.DOOR_OPEN) ? wy + 1
                    : wy;
            world.setBlock(wx, wy, World.AIR);
            world.setBlock(wx, otherY, World.AIR);
            if (mode == GameMode.SURVIVAL) addToInventory(ItemStack.of(World.DOOR_CLOSED, 1));
            if (mp != null) {
                mp.sendBlockChange(wx, wy, World.AIR);
                mp.sendBlockChange(wx, otherY, World.AIR);
            }
            Sound.play(Sound.MINE);
            return;
        }

        // 8) Копать
        startDigging(wx, wy);
    }

    private void handleTradeClick(int mx, int my) {
        if (activeVillager == null) return;
        Villager v = activeVillager;
        int panelW = 600;
        int panelH = 100 + v.trades.length * 62;
        int panelX = (SCREEN_W - panelW) / 2, panelY = (SCREEN_H - panelH) / 2;
        int rowY = panelY + 55;
        for (int i = 0; i < v.trades.length; i++) {
            int rowX = panelX + 20, rowW = panelW - 40, rowH = 54;
            if (mx > rowX && mx < rowX + rowW && my > rowY && my < rowY + rowH - 8) { performTrade(v, i); return; }
            rowY += rowH;
        }
    }

    private void performTrade(Villager v, int tradeIndex) {
        int[] t = v.trades[tradeIndex];
        int giveId = t[0], giveCnt = t[1], getId = t[2], getCnt = t[3];
        int have = 0;
        for (ItemStack s : inventory) if (s != null && s.id == giveId) have += s.count;
        if (have < giveCnt) { addChatMessage("Недостаточно: " + World.blockName(giveId) + " (" + have + "/" + giveCnt + ")", new Color(255, 120, 120)); Sound.play(Sound.HURT); return; }
        Villager.removeItems(inventory, giveId, giveCnt);
        addToInventory(ItemStack.of(getId, getCnt));
        floaters.add(new FloatingText("+" + getCnt + " " + World.blockName(getId), player.x, player.y - 40, new Color(140, 255, 140)));
        addChatMessage("Обмен: " + giveCnt + "x " + World.blockName(giveId) + " -> " + getCnt + "x " + World.blockName(getId), new Color(120, 255, 120));
        Sound.play(Sound.TRADE);
        unlock("trade");
    }

    private boolean handleInventoryClickInContainer(int mx, int my, boolean isRight) {
        int totalW = INV_COLS * SLOT;
        int startX = (SCREEN_W - totalW) / 2;
        int startY = SCREEN_H - SLOT - 10;
        if (mx < startX || mx >= startX + totalW) return false;
        if (my < startY || my >= startY + SLOT) return false;
        int idx = (mx - startX) / SLOT;
        if (idx < 0 || idx >= INV_COLS) return false;
        handleSlotClick(inventory, idx, isRight);
        return true;
    }

    private void handleSlotClick(ItemStack[] container, int i, boolean isRight) {
        if (container == null || i < 0 || i >= container.length) return;

        if (container[i] == null) {
            if (draggedStack != null) {
                if (isRight) {
                    container[i] = ItemStack.of(draggedStack.id, 1);
                    draggedStack.count--;
                    if (draggedStack.count <= 0) { draggedStack = null; draggedFromSlot = -1; }
                } else {
                    container[i] = draggedStack;
                    draggedStack = null;
                    draggedFromSlot = -1;
                }
            }
            return;
        }

        if (draggedStack == null) {
            if (isRight) {
                int take = shiftPressed ? 1 : (container[i].count + 1) / 2;
                draggedStack = ItemStack.of(container[i].id, take);
                container[i].count -= take;
                draggedFromSlot = i;
                if (container[i].count <= 0) container[i] = null;
            } else {
                draggedStack = container[i];
                draggedFromSlot = i;
                container[i] = null;
            }
            return;
        }

        if (container[i].id == draggedStack.id) {
            int space = 999 - container[i].count;
            if (space > 0) {
                int move = Math.min(space, draggedStack.count);
                container[i].count += move;
                draggedStack.count -= move;
                if (draggedStack.count <= 0) { draggedStack = null; draggedFromSlot = -1; }
            }
            return;
        }

        ItemStack tmp = container[i];
        container[i] = draggedStack;
        draggedStack = tmp;
        draggedFromSlot = i;

        if (container == inventory && i < INV_COLS * INV_ROWS && isRight) {
            ItemStack s = inventory[i];
            if (s != null) {
                int slotType = getArmorSlot(s.id);
                if (slotType >= 0) {
                    int old = 0;
                    switch (slotType) {
                        case 0: old = player.armorHelmet; player.armorHelmet = s.id; break;
                        case 1: old = player.armorChest;  player.armorChest  = s.id; break;
                        case 2: old = player.armorLegs;   player.armorLegs   = s.id; break;
                        case 3: old = player.armorBoots;  player.armorBoots  = s.id; break;
                    }
                    inventory[i] = old == 0 ? null : ItemStack.of(old, 1);
                }
            }
        }
    }

    private static int getArmorSlot(int id) {
        if (id == World.LEATHER_HELMET || id == World.GOLD_HELMET || id == World.COPPER_HELMET
            || id == World.IRON_HELMET || id == World.DIAMOND_HELMET) return 0;
        if (id == World.LEATHER_CHEST || id == World.GOLD_CHEST || id == World.COPPER_CHEST
            || id == World.IRON_CHEST || id == World.DIAMOND_CHEST) return 1;
        if (id == World.LEATHER_LEGS || id == World.GOLD_LEGS || id == World.COPPER_LEGS
            || id == World.IRON_LEGS || id == World.DIAMOND_LEGS) return 2;
        if (id == World.LEATHER_BOOTS || id == World.GOLD_BOOTS || id == World.COPPER_BOOTS
            || id == World.IRON_BOOTS || id == World.DIAMOND_BOOTS) return 3;
        return -1;
    }

    private boolean handleContainerClick(int mx, int my, boolean isRight) {
        if (containerSlots == null || activeContainer == null) return false;
        int cols = activeContainer.type == World.CHEST ? 9 : 3;
        int rows = 3;
        int totalW = cols * SLOT, totalH = rows * SLOT;
        int startX = (SCREEN_W - totalW) / 2;
        int startY = (SCREEN_H - totalH) / 2 - 200;

        if (containerSlots.length < cols * rows) {
            ItemStack[] extended = new ItemStack[cols * rows];
            System.arraycopy(containerSlots, 0, extended, 0, containerSlots.length);
            containerSlots = extended;
            activeContainer.slots = extended;
        }

        if (mx < startX || my < startY || mx >= startX + totalW || my >= startY + totalH) {
            return false;
        }
        int c = (mx - startX) / SLOT;
        int r = (my - startY) / SLOT;
        int i = r * cols + c;
        if (i < 0 || i >= containerSlots.length) return false;
        if (activeContainer.type == World.FURNACE && i == 8) {
            ItemStack res = containerSlots[8];
            if (res != null) {
                if (draggedStack == null) { draggedStack = res; containerSlots[8] = null; draggedFromSlot = -1; }
                else if (draggedStack.id == res.id) { draggedStack.count += res.count; containerSlots[8] = null; }
            }
            return true;
        }
        handleSlotClick(containerSlots, i, isRight);
        return true;
    }

    private void returnDragged() { if (draggedStack != null) { addToInventory(draggedStack); draggedStack = null; } draggedFromSlot = -1; }
    private void returnCraftGrid() { for (int i = 0; i < craftGrid.length; i++) if (craftGrid[i] != null) { addToInventory(craftGrid[i]); craftGrid[i] = null; } }

    private void openContainer(int wx, int wy, int type) {
        for (WorkBlock wb : world.workBlocks) {
            if (wb.x == wx && wb.y == wy) {
                // если старый сундук — расширяем до 27 слотов
                if (wb.slots == null || (wb.slots.length < 27 && (type == World.CHEST || type == World.BARREL))) {
                    ItemStack[] extended = new ItemStack[27];
                    if (wb.slots != null) System.arraycopy(wb.slots, 0, extended, 0, wb.slots.length);
                    wb.slots = extended;
                }
                activeContainer = wb;
                containerSlots = wb.slots;
                return;
            }
        }
        int size = (type == World.CHEST || type == World.BARREL) ? 27 : 9;
        WorkBlock wb = new WorkBlock(wx, wy, type, size);
        world.workBlocks.add(wb);
        activeContainer = wb;
        containerSlots = wb.slots;
    }

    private boolean isBgBlock(int id) { return id == World.BG_STONE || id == World.BG_DIRT || id == World.BG_WOOD || id == World.BG_PLANK; }
    public void executeChatCommand(String text) {
        addChatMessage("<" + playerName + "> " + text, Color.WHITE);
        if (!text.startsWith("/")) { if (mp != null) mp.sendChat("<" + playerName + "> " + text); return; }
        String[] parts = text.substring(1).split("\\s+");
        String cmd = parts[0].toLowerCase();
        try {
            switch (cmd) {
                case "help":
                    addChatMessage("/give <блок> [N] /heal /healall /god /godmode /fly /tp x y", Color.YELLOW);
                    addChatMessage("/time day|night /weather clear|rain /setspawn /spawnpoint", Color.YELLOW);
                    addChatMessage("/spawn zombie|slime|skeleton [N] /summon slime|eye|skeleton|hell", Color.YELLOW);
                    addChatMessage("/killall /clear /clearinv /giveall /clean /fill <блок> [R]", Color.YELLOW);
                    addChatMessage("/seed /coords /where /biome <имя> /save /xp N /unlock all", Color.YELLOW);
                    addChatMessage("/speed N /jump N /nightvision /bossreset /gamemode survival|creative", Color.YELLOW);
                    break;
                case "give": {
                    if (parts.length < 2) { addChatMessage("Использование: /give <блок> [N]", Color.RED); break; }
                    int id = parseBlockIdPublic(parts[1]);
                    int cnt = parts.length >= 3 ? Integer.parseInt(parts[2]) : 1;
                    if (id < 0) { addChatMessage("Неизвестный блок", Color.RED); break; }
                    if (id == World.WATER || id == World.LAVA) {
                        addChatMessage("Воду/лаву нельзя выдать как предмет — используй ведро", Color.RED);
                        break;
                    }
                    addToInventory(ItemStack.of(id, cnt));
                    addChatMessage("Выдано: " + cnt + "x " + World.blockName(id), Color.GREEN);
                    break;
                }
                case "heal": player.hp = player.maxHp; addChatMessage("HP восстановлено", Color.GREEN); break;
                case "god": player.godMode = !player.godMode; addChatMessage("Бессмертие: " + (player.godMode ? "ВКЛ" : "ВЫКЛ"), Color.GREEN); break;
                case "fly": player.flyMode = !player.flyMode; addChatMessage("Полёт: " + (player.flyMode ? "ВКЛ" : "ВЫКЛ"), Color.GREEN); break;
                case "tp": {
                    if (parts.length < 3) { addChatMessage("/tp <x> <y>", Color.RED); break; }
                    player.x = Double.parseDouble(parts[1]) * TILE;
                    player.y = Double.parseDouble(parts[2]) * TILE;
                    player.vx = 0; player.vy = 0;
                    player.wasInAir = false; 
                    player.fallStartY = player.y;  
                    addChatMessage("Телепорт", Color.GREEN);
                    break;
                }
                case "time": {
                    if (parts.length < 2) { addChatMessage("/time day|night", Color.RED); break; }
                    if (parts[1].equals("day")) gameTime = 0;
                    else if (parts[1].equals("night")) gameTime = DAY_LENGTH / 2;
                    addChatMessage("Время установлено", Color.GREEN);
                    break;
                }
                case "seed": addChatMessage("Сид: " + world.seed, Color.CYAN); break;
                case "coords": addChatMessage("X=" + (int) (player.x / TILE) + " Y=" + (int) (player.y / TILE), Color.CYAN); break;
                case "spawn": {
                    if (parts.length < 2) { addChatMessage("/spawn zombie|slime|skeleton [N]", Color.RED); break; }
                    int type = parts[1].equals("zombie") ? 0 : parts[1].equals("slime") ? 1 : 2;
                    int cnt = parts.length >= 3 ? Integer.parseInt(parts[2]) : 1;
                    for (int i = 0; i < cnt; i++) monsters.add(new Monster(player.x + (Math.random() * 10 - 5) * TILE, player.y - 2 * TILE, type));
                    addChatMessage("Спавн: " + cnt, Color.GREEN);
                    break;
                }
                case "killall": monsters.clear(); addChatMessage("Все монстры удалены", Color.GREEN); break;
                case "clear": Arrays.fill(inventory, null); addChatMessage("Инвентарь очищен", Color.GREEN); break;
                case "save": saveCurrentWorld(); addChatMessage("Мир сохранён", Color.GREEN); break;
                case "xp": { int n = parts.length >= 2 ? Integer.parseInt(parts[1]) : 100; addXp(n); addChatMessage("+" + n + " опыта", Color.GREEN); break; }
                case "unlock": if (parts.length >= 2 && parts[1].equals("all")) { for (Achievement a : achievements) a.unlocked = true; addChatMessage("Все достижения открыты", Color.GREEN); } break;
                case "gamemode": {
                    if (parts.length < 2) { addChatMessage("/gamemode survival|creative", Color.RED); break; }
                    if (parts[1].equalsIgnoreCase("creative") || parts[1].equals("1")) {
                        mode = GameMode.CREATIVE;
                        addChatMessage("Режим: КРЕАТИВ", Color.GREEN);
                    } else {
                        mode = GameMode.SURVIVAL;
                        addChatMessage("Режим: ВЫЖИВАНИЕ", Color.GREEN);
                    }
                    break;
                }
                case "weather": {
                    // заглушка — у нас нет погоды, но команда есть
                    if (parts.length < 2) { addChatMessage("/weather clear|rain", Color.RED); break; }
                    addChatMessage("Погода: " + parts[1] + " (пока без визуала)", Color.CYAN);
                    break;
                }
                case "setspawn": {
                    spawnX = (int) (player.x / TILE);
                    spawnY = (int) (player.y / TILE);
                    addChatMessage("Точка спавна: " + spawnX + ", " + spawnY, Color.GREEN);
                    break;
                }
                case "spawnpoint": {
                    // телепорт на точку спавна
                    int sx = (spawnX >= 0) ? spawnX : world.getWidth() / 2;
                    int sy = (spawnY >= 0) ? spawnY : world.findSurface(sx);
                    player.x = sx * TILE; player.y = (sy - 3) * TILE;
                    player.vx = 0; player.vy = 0;
                    addChatMessage("Телепорт на спавн", Color.GREEN);
                    break;
                }
                case "speed": {
                    if (parts.length < 2) { addChatMessage("/speed <множитель>", Color.RED); break; }
                    try {
                        double mult = Double.parseDouble(parts[1]);
                        if (mult <= 0 || mult > 10) { addChatMessage("Множитель 0.1–10", Color.RED); break; }
                        player.speedMultiplier = mult;
                        addChatMessage("Скорость: x" + mult, Color.GREEN);
                    } catch (Exception ex) { addChatMessage("Число нужно", Color.RED); }
                    break;
                }
                case "jump": {
                    if (parts.length < 2) { addChatMessage("/jump <высота>", Color.RED); break; }
                    try {
                        player.jumpMultiplier = Math.max(0.5, Math.min(5.0, Double.parseDouble(parts[1])));
                        addChatMessage("Прыжок: x" + player.jumpMultiplier, Color.GREEN);
                    } catch (Exception ex) { addChatMessage("Число нужно", Color.RED); }
                    break;
                }
                case "healall": {
                    player.hp = player.maxHp;
                    player.hunger = player.maxHunger;
                    player.satiety = player.satietyMax;
                    player.hurtCooldown = 0;
                    addChatMessage("Полное восстановление", Color.GREEN);
                    break;
                }
                case "clearinv": {
                    Arrays.fill(inventory, null);
                    addChatMessage("Инвентарь очищен", Color.GREEN);
                    break;
                }
                case "giveall": {
                    // выдать по 1 предмету всех блоков
                    for (int id = 1; id <= 90; id++) {
                        try { addToInventory(ItemStack.of(id, 1)); } catch (Exception ignored) {}
                    }
                    addChatMessage("Выдано по 1 каждого предмета", Color.GREEN);
                    break;
                }
                case "data": {
                    if (parts.length < 3) { addChatMessage("/data get|merge entity|block <target> [path] [value]", Color.RED); break; }
                    String action = parts[1], target = parts[2];
                    if (target.equals("entity")) {
                        CompoundTag nbt = player.nbt;
                        if (action.equals("get")) {
                            if (parts.length >= 5) {
                                String path = parts[4];
                                Object v = nbt.get(path);
                                addChatMessage("data: " + path + " = " + (v == null ? "null" : v), Color.CYAN);
                            } else {
                                addChatMessage("NBT: " + nbt, Color.CYAN);
                            }
                        } else if (action.equals("merge") && parts.length >= 5) {
                            try {
                                CompoundTag merge = parseSnbt(String.join(" ", Arrays.copyOfRange(parts, 4, parts.length)));
                                for (String k : merge.keys()) nbt.put(k, merge.get(k));
                                addChatMessage("NBT слито", Color.GREEN);
                            } catch (Exception ex) { addChatMessage("Ошибка SNBT: " + ex.getMessage(), Color.RED); }
                        }
                    } else if (target.equals("block")) {
                        if (parts.length < 5) { addChatMessage("/data get block <x> <y> [path]", Color.RED); break; }
                        int bx = Integer.parseInt(parts[3]), by = Integer.parseInt(parts[4]);
                        addChatMessage("Block data: " + world.getBlock(bx, by), Color.CYAN);
                    }
                    break;
                }

                case "scoreboard": {
                    if (parts.length < 3) { addChatMessage("/scoreboard objectives|players ...", Color.RED); break; }
                    if (parts[1].equals("objectives")) {
                        if (parts[2].equals("add") && parts.length >= 4) { Scoreboard.addObjective(parts[3]); addChatMessage("Objective: " + parts[3], Color.GREEN); }
                        else if (parts[2].equals("list")) addChatMessage("Objectives: " + String.join(", ", Scoreboard.objectives()), Color.CYAN);
                        else if (parts[2].equals("remove") && parts.length >= 4) { Scoreboard.scores.remove(parts[3]); addChatMessage("Удалён: " + parts[3], Color.GREEN); }
                    } else if (parts[1].equals("players")) {
                        if (parts[2].equals("set") && parts.length >= 6) { Scoreboard.setScore(parts[3], parts[4], Integer.parseInt(parts[5])); addChatMessage("OK", Color.GREEN); }
                        else if (parts[2].equals("add") && parts.length >= 6) { Scoreboard.addScore(parts[3], parts[4], Integer.parseInt(parts[5])); addChatMessage("OK", Color.GREEN); }
                        else if (parts[2].equals("get") && parts.length >= 5) addChatMessage(parts[3] + " " + parts[4] + " = " + Scoreboard.getScore(parts[3], parts[4]), Color.CYAN);
                    }
                    break;
                }

                case "bossbar": {
                    if (parts.length < 3) { addChatMessage("/bossbar add|remove|set <id> [name|value] [val]", Color.RED); break; }
                    if (parts[1].equals("add")) { BossBar.create(parts[2]); addChatMessage("Bossbar: " + parts[2], Color.GREEN); }
                    else if (parts[1].equals("remove")) { BossBar.remove(parts[2]); addChatMessage("Удалён", Color.GREEN); }
                    else if (parts[1].equals("set") && parts.length >= 5) {
                        if (parts[3].equals("name")) { BossBar.setName(parts[2], String.join(" ", Arrays.copyOfRange(parts, 4, parts.length))); addChatMessage("OK", Color.GREEN); }
                        else if (parts[3].equals("value")) { BossBar.setValue(parts[2], Integer.parseInt(parts[4])); addChatMessage("OK", Color.GREEN); }
                    }
                    break;
                }

                case "summon": {
                    if (parts.length < 2) { addChatMessage("/summon <entity> [x] [y]", Color.RED); break; }
                    String e = parts[1];
                    double sx = parts.length >= 3 ? Double.parseDouble(parts[2]) * TILE : player.x;
                    double sy = parts.length >= 4 ? Double.parseDouble(parts[3]) * TILE : player.y - 2 * TILE;
                    switch (e) {
                        case "zombie": monsters.add(new Monster(sx, sy, 0)); break;
                        case "slime":  monsters.add(new Monster(sx, sy, 1)); break;
                        case "skeleton": monsters.add(new Monster(sx, sy, 2)); break;
                        case "slime_boss": spawnBoss(BOSS_SLIME); break;
                        case "eye": spawnBoss(BOSS_EYE); break;
                        case "skeleton_boss": spawnBoss(BOSS_SKELETON); break;
                        case "hell_boss": spawnBoss(BOSS_HELL); break;
                        case "cow":     peacefulMobs.add(new PeacefulMob(sx, sy, PeacefulMob.TYPE_COW)); break;
                        case "pig":     peacefulMobs.add(new PeacefulMob(sx, sy, PeacefulMob.TYPE_PIG)); break;
                        case "chicken": peacefulMobs.add(new PeacefulMob(sx, sy, PeacefulMob.TYPE_CHICKEN)); break;
                        default:
                            ModManager.MobDef md = ModManager.Mobs.get(e);
                            if (md != null) { Monster m = new Monster(sx, sy, 3); m.hp = md.hp; m.maxHp = md.hp; monsters.add(m); }
                            else { addChatMessage("Неизвестная сущность: " + e, Color.RED); return; }
                    }
                    addChatMessage("Призван: " + e, Color.GREEN);
                    break;
                }

                case "effect": {
                    if (parts.length < 2) { addChatMessage("/effect give|clear <target> [effect] [duration] [amp]", Color.RED); break; }
                    if (parts[1].equals("clear")) { player.clearEffects(); addChatMessage("Эффекты очищены", Color.GREEN); break; }
                    if (parts.length < 4) { addChatMessage("/effect give <target> <effect> [duration] [amp]", Color.RED); break; }
                    String id = parts[3];
                    int dur = parts.length >= 5 ? Integer.parseInt(parts[4]) : 200;
                    int amp = parts.length >= 6 ? Integer.parseInt(parts[5]) : 1;
                    player.addEffect(id, dur, amp);
                    addChatMessage("Эффект " + id + " " + (dur / 20) + "с, сила " + amp, Color.GREEN);
                    break;
                }

                case "func": {
                    if (parts.length < 2) { addChatMessage("/func <name>", Color.RED); break; }
                    FuncRegistry.run(parts[1], new GameContext(this));
                    break;
                }

                case "slotreplace": {
                    if (parts.length < 3) { addChatMessage("/slotreplace <slot> <item> [count]", Color.RED); break; }
                    int slot = Integer.parseInt(parts[1]);
                    if (slot < 0 || slot >= inventory.length) { addChatMessage("Слот вне диапазона", Color.RED); break; }
                    int cnt = parts.length >= 4 ? Integer.parseInt(parts[3]) : 1;
                    int id = parseBlockIdPublic(parts[2]);
                    ItemStack stack = null;
                    if (id >= 0) stack = ItemStack.of(id, cnt);
                    else {
                        ModManager.ItemDef md = ModManager.Items.get(parts[2]);
                        if (md != null) stack = ModManager.Items.create(parts[2], cnt);
                    }
                    if (stack == null) { addChatMessage("Неизвестный предмет", Color.RED); break; }
                    inventory[slot] = stack;
                    addChatMessage("Слот " + slot + " = " + cnt + "x " + parts[2], Color.GREEN);
                    break;
                }

                case "opengui": {
                    if (parts.length < 2) { addChatMessage("/opengui <inventory|creative|chest|furnace|villager|settings>", Color.RED); break; }
                    switch (parts[1]) {
                        case "inventory": inventoryOpen = true; break;
                        case "creative": mode = GameMode.CREATIVE; creativePaletteOpen = true; break;
                        case "chest": openContainer((int)(player.x/TILE), (int)(player.y/TILE), World.CHEST); break;
                        case "furnace": openContainer((int)(player.x/TILE), (int)(player.y/TILE), World.FURNACE); break;
                        case "villager": if (!villagers.isEmpty()) activeVillager = villagers.get(0); break;
                        case "settings": state = GameState.SETTINGS; break;
                        default: addChatMessage("Неизвестный GUI", Color.RED);
                    }
                    break;
                }
                case "bossreset": {
                    defeatedBosses.clear();
                    activeBoss = null;
                    addChatMessage("Все боссы снова доступны", Color.GREEN);
                    break;
                }
                case "nightvision": {
                    player.nightVisionTimer = 60 * 60 * 10;
                    addChatMessage("Ночное зрение 10 минут", Color.CYAN);
                    break;
                }
                case "godmode": {
                    player.godMode = !player.godMode;
                    addChatMessage("Бессмертие: " + (player.godMode ? "ВКЛ" : "ВЫКЛ"), Color.GREEN);
                    break;
                }
                case "where": {
                    addChatMessage("X=" + (int)(player.x / TILE) + " Y=" + (int)(player.y / TILE)
                            + " | Биом: " + biomeName(world.biomeAt((int)(player.x / TILE))), Color.CYAN);
                    break;
                }
                case "biome": {
                    if (parts.length < 2) { addChatMessage("/biome <forest|desert|snow|jungle|corruption|hell>", Color.RED); break; }
                    int b = parseBiome(parts[1]);
                    if (b < 0) { addChatMessage("Неизвестный биом", Color.RED); break; }
                    teleportToBiome(b);
                    break;
                }
                case "clean": {
                    // убрать все жидкости в радиусе 50 блоков
                    int px = (int)(player.x / TILE), py = (int)(player.y / TILE);
                    int removed = 0;
                    for (int x = px - 50; x <= px + 50; x++)
                        for (int y = py - 50; y <= py + 50; y++)
                            if (world.inBounds(x, y) && world.getLiquid(x, y) > 0) {
                                world.setLiquid(x, y, 0);
                                removed++;
                            }
                    addChatMessage("Удалено жидкости: " + removed, Color.GREEN);
                    break;
                }
                case "fill": {
                    // /fill <block> <radius>
                    if (parts.length < 2) { addChatMessage("/fill <block> [radius]", Color.RED); break; }
                    int id = parseBlockIdPublic(parts[1]);
                    if (id < 0) { addChatMessage("Неизвестный блок", Color.RED); break; }
                    int r = parts.length >= 3 ? Integer.parseInt(parts[2]) : 3;
                    r = Math.max(1, Math.min(20, r));
                    int px = (int)(player.x / TILE), py = (int)(player.y / TILE);
                    for (int x = px - r; x <= px + r; x++)
                        for (int y = py - r; y <= py + r; y++)
                            if (world.inBounds(x, y)) world.setBlock(x, y, id);
                    addChatMessage("Заполнено: " + id + " радиусом " + r, Color.GREEN);
                    break;
                }
                case "enchant": {
                    if (parts.length < 3) { addChatMessage("/enchant <id> <level>", Color.RED); break; }
                    String id = parts[1].toLowerCase();
                    int lvl = Integer.parseInt(parts[2]);
                    boolean found = false;
                    for (String e : Enchant.ALL) if (e.equals(id)) { found = true; break; }
                    if (!found) { addChatMessage("Неизвестное зачарование. Доступно: " + String.join(", ", Enchant.ALL), Color.RED); break; }
                    ItemStack held = inventory[selectedSlot];
                    if (held == null) { addChatMessage("В руке пусто", Color.RED); break; }
                    Enchant.setLevel(held, id, lvl);
                    addChatMessage("Зачарование " + Enchant.name(id) + " " + lvl + " наложено", Color.GREEN);
                    break;
                }
                case "dungeon": {
                    int bestX = -1, bestY = -1, bestDist = Integer.MAX_VALUE;
                    int pxT = (int) (player.x / TILE), pyT = (int) (player.y / TILE);
                    for (int x = 0; x < world.getWidth(); x++) {
                        for (int y = 0; y < world.getHeight(); y++) {
                            if (world.getBlock(x, y) == World.DUNGEON_BRICK) {
                                int d = Math.abs(x - pxT) + Math.abs(y - pyT);
                                if (d < bestDist) { bestDist = d; bestX = x; bestY = y; }
                            }
                        }
                    }
                    if (bestX == -1) {
                        addChatMessage("Данжей не найдено", Color.RED);
                        break;
                    }
                    player.x = bestX * TILE;
                    player.y = bestY * TILE;
                    player.vx = 0; player.vy = 0;
                    player.wasInAir = false;
                    player.fallStartY = player.y;
                    addChatMessage("Телепорт в данж (" + bestX + ", " + bestY + ")", new Color(180, 120, 255));
                    break;
                }
                default: {
                    ModManager.ModRegistry.CommandHandler h = ModManager.Commands.get(cmd);
                    if (h != null) {
                        try { h.execute(new GameContext(this), parts); }
                        catch (Exception ex) { addChatMessage("Ошибка: " + ex.getMessage(), Color.RED); }
                    } else if (!ModManager.dispatchCommand(parts)) {
                        addChatMessage("Неизвестная команда: /" + cmd, Color.RED);
                    }
                }
            }
        } catch (Exception ex) { addChatMessage("Ошибка: " + ex.getMessage(), Color.RED); }
    }

    public static int parseBlockIdPublic(String name) {
        switch (name.toLowerCase()) {
            case "water": return World.WATER;
            case "lava": return World.LAVA;
            case "bread": return World.BREAD;
            case "apple": return World.APPLE;
            case "meat_raw": return World.MEAT_RAW;
            case "meat_cooked": return World.MEAT_COOKED;
            case "mushroom": return World.MUSHROOM;
            case "mushroom_soup": return World.MUSHROOM_SOUP;
            case "golden_apple": return World.GOLDEN_APPLE;
            case "carrot": return World.CARROT;
            case "wheat": return World.WHEAT_ITEM;
            case "potion_heal": return World.POTION_HEAL;
            case "potion_strength": return World.POTION_STRENGTH;
            case "potion_speed": return World.POTION_SPEED;
            case "potion_night": return World.POTION_NIGHT;
            case "potion_regen": return World.POTION_REGEN;
            case "potion_fire": return World.POTION_FIRE;
            case "flask": return World.FLASK;
            case "brewing_stand": return World.BREWING_STAND;
            case "hellstone": return World.HELLSTONE;
            case "obsidian": return World.OBSIDIAN;
            case "demonite": return World.DEMONITE;
            case "wool": return World.WOOL_ITEM;
            case "dirt": return World.DIRT;
            case "stone": return World.STONE;
            case "grass": return World.GRASS;
            case "sand": return World.SAND;
            case "wood": return World.WOOD;
            case "coal": return World.COAL;
            case "iron": return World.IRON;
            case "gold": return World.GOLD;
            case "diamond": return World.DIAMOND;
            case "iron_ingot": return World.IRON_INGOT;
            case "gold_ingot": return World.GOLD_INGOT;
            case "diamond_gem": return World.DIAMOND_GEM;
            case "coin": return World.COIN_GOLD;
            case "plank": return World.PLANK;
            case "torch": return World.TORCH;
            case "glass": return World.GLASS;
            case "chest": return World.CHEST;
            case "furnace": return World.FURNACE;
            case "workbench": return World.WORKBENCH;
            case "door": return World.DOOR_CLOSED;
            case "ladder": return World.LADDER;
            case "bookshelf": return World.BOOKSHELF;
            case "bed": return World.BED;
            case "sign": return World.SIGN;
            case "bucket": return World.BUCKET_EMPTY;
            case "copper_ore": return World.COPPER_ORE;
            case "copper_ingot": return World.COPPER_INGOT;
            case "stick": return World.STICK;
            case "clock": return World.CLOCK;
            case "barrel": return World.BARREL;
            case "cauldron": return World.CAULDRON;
            case "emerald": return World.EMERALD;
            case "emerald_gem": return World.EMERALD_GEM;
            case "sandstone": return World.SANDSTONE;
            case "snow_plank": return World.SNOW_PLANK;
            case "pick_copper": return World.PICK_COPPER;
            case "axe_copper": return World.AXE_COPPER;
            case "sword_copper": return World.SWORD_COPPER;
            case "copper_helmet": return World.COPPER_HELMET;
            case "copper_chest": return World.COPPER_CHEST;
            case "copper_legs": return World.COPPER_LEGS;
            case "copper_boots": return World.COPPER_BOOTS;
            case "leather_helmet": return World.LEATHER_HELMET;
            case "leather_chest": return World.LEATHER_CHEST;
            case "leather_legs": return World.LEATHER_LEGS;
            case "leather_boots": return World.LEATHER_BOOTS;
            case "iron_helmet": return World.IRON_HELMET;
            case "iron_chest": return World.IRON_CHEST;
            case "iron_legs": return World.IRON_LEGS;
            case "iron_boots": return World.IRON_BOOTS;
            case "diamond_helmet": return World.DIAMOND_HELMET;
            case "diamond_chest": return World.DIAMOND_CHEST;
            case "diamond_legs": return World.DIAMOND_LEGS;
            case "diamond_boots": return World.DIAMOND_BOOTS;
            case "stone_furnace": return World.STONE_FURNACE;
            case "dungeon_brick": return World.DUNGEON_BRICK;
            case "dungeon_brick_ice": return World.DUNGEON_BRICK_ICE;
            case "dungeon_brick_hell": return World.DUNGEON_BRICK_HELL;
            case "dungeon_brick_jungle": return World.DUNGEON_BRICK_JUNGLE;
            case "dungeon_brick_desert": return World.DUNGEON_BRICK_DESERT;
            default: return -1;
        }
    }

    private void startMultiplayerHost() {
        try {
            isMultiplayer = true;
            if (world == null || world.getWidth() <= 10) {
                long seed = new Random().nextLong();
                currentWorldName = "mp_host_" + System.currentTimeMillis();
                world = new World(WORLD_W, WORLD_H, seed);
                world.name = currentWorldName;
                world.seed = seed;
            }
            int sx = world.getWidth() / 2;
            int sy = world.findSurface(sx);
            player = new Player(sx * TILE, (sy - 3) * TILE);
            player.wasInAir = false;
            player.fallStartY = player.y;
            monsters.clear(); villagers.clear(); floaters.clear(); chatLog.clear(); remotePlayers.clear(); peacefulMobs.clear();
            Arrays.fill(inventory, null); Arrays.fill(craftGrid, null);
            Random rnd = new Random();
            for (int i = 0; i < world.villageX.size(); i++) villagers.add(new Villager(world.villageX.get(i) * TILE, world.villageY.get(i) * TILE, rnd.nextInt(12)));
            mp = new MultiplayerManager(this);
            mp.startHost(25565);
            mpHost = true;
            selectedSlot = 0; inventoryOpen = false; activeContainer = null; containerSlots = null; draggedStack = null;
            gameTime = 0; state = GameState.PLAYING; xp = 0; xpLevel = 0; xpToNext = 20;
            addChatMessage("Сервер запущен на порту 25565", new Color(120, 255, 120));
            addChatMessage("Другие игроки могут подключиться к вашему IP", new Color(255, 220, 100));
            unlock("multiplayer");
            requestFocusInWindow();
        } catch (Exception ex) { addChatMessage("Ошибка запуска сервера: " + ex.getMessage(), Color.RED); state = GameState.MULTIPLAYER; }
    }

    private void startMultiplayerClient() {
        System.out.println("[CLIENT] Клик по кнопке Подключиться"); 
        System.out.println("[CLIENT] Адрес: " + mpAddress);  
        try {
            isMultiplayer = true;
            mp = new MultiplayerManager(this);
            mpHost = false;
            mp.startClient(mpAddress, 25565);
            addChatMessage("Подключение к " + mpAddress + "...", Color.YELLOW);
            addChatMessage("Ожидаем мир от хоста...", Color.CYAN);
            unlock("multiplayer");
            world = null;
            player = null;
            state = GameState.LOADING;
            requestFocusInWindow();
        } catch (Exception ex) { addChatMessage("Ошибка подключения: " + ex.getMessage(), Color.RED); state = GameState.MULTIPLAYER; }
    }

    private void updateMouseScaled(int rawX, int rawY) {
        int panelW = getWidth();
        int panelH = getHeight();
        if (panelW <= 0 || panelH <= 0) { mouseX = rawX; mouseY = rawY; return; }
        double scale = Math.min(panelW / (double) SCREEN_W, panelH / (double) SCREEN_H);
        if (scale <= 0) scale = 1.0;
        int drawW = Math.max(1, (int) (SCREEN_W * scale));
        int drawH = Math.max(1, (int) (SCREEN_H * scale));
        int drawX = (panelW - drawW) / 2;
        int drawY = (panelH - drawH) / 2;
        mouseX = (int) ((rawX - drawX) / scale);
        mouseY = (int) ((rawY - drawY) / scale);
    }

    private void toggleFullscreen() {
        SwingUtilities.invokeLater(() -> {
            try {
                GraphicsDevice device = GraphicsEnvironment
                        .getLocalGraphicsEnvironment()
                        .getDefaultScreenDevice();

                if (!fullscreen) {
                    // === ВХОД ===
                    windowedBounds = frame.getBounds();
                    frame.dispose();
                    frame.setUndecorated(true);
                    if (device.isFullScreenSupported()) {
                        device.setFullScreenWindow(frame);
                    } else {
                        frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
                        frame.setBounds(device.getDefaultConfiguration().getBounds());
                    }
                    frame.setVisible(true);
                    fullscreen = true;
                } else {
                    // === ВЫХОД ===
                    if (device.getFullScreenWindow() != null) {
                        device.setFullScreenWindow(null);
                    }
                    frame.dispose();
                    frame.setUndecorated(false);
                    frame.setExtendedState(JFrame.NORMAL);
                    if (windowedBounds != null) {
                        frame.setBounds(windowedBounds);
                    } else {
                        frame.setSize(SCREEN_W, SCREEN_H);
                        frame.setLocationRelativeTo(null);
                    }
                    frame.setVisible(true);
                    fullscreen = false;
                }

                // важно: пересчитать layout и отрисовать ПОСЛЕ того, как окно успокоится
                SwingUtilities.invokeLater(() -> {
                    revalidate();
                    invalidate();
                    repaint();
                    frame.toFront();
                    requestFocusInWindow();
                    // ещё раз — на случай, если размеры обновились асинхронно
                    SwingUtilities.invokeLater(this::repaint);
                });

            } catch (Exception ex) {
                ex.printStackTrace();
                try {
                    GraphicsDevice device = GraphicsEnvironment
                            .getLocalGraphicsEnvironment()
                            .getDefaultScreenDevice();
                    if (device.getFullScreenWindow() != null) device.setFullScreenWindow(null);
                    frame.dispose();
                    frame.setUndecorated(false);
                    if (windowedBounds != null) frame.setBounds(windowedBounds);
                    else { frame.setSize(SCREEN_W, SCREEN_H); frame.setLocationRelativeTo(null); }
                    frame.setVisible(true);
                    revalidate();
                    repaint();
                } catch (Exception ignored) {}
                fullscreen = false;
            }
        });
    }

    private void ensureSavesDir() { new File("saves").mkdirs(); }

    private void refreshWorldSaves() {
        worldSaves.clear();
        File saves = new File("saves");
        saves.mkdirs();
        for (File dir : WorldStorage.listWorlds(saves)) {
            WorldSave ws = new WorldSave();
            ws.folder = dir;
            ws.name = dir.getName();
            File region = new File(dir, WorldStorage.DATA_FILE);
            ws.size = region.length();
            ws.dateStr = new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm")
                    .format(new Date(region.lastModified()));
            try {
                World w = WorldStorage.loadWorldFolder(dir);
                if (w != null) { ws.sizeW = w.getWidth(); ws.sizeH = w.getHeight(); }
            } catch (Exception ignored) { ws.sizeW = ws.sizeH = 0; }
            worldSaves.add(ws);
        }
    }

    private void refreshDataPacks() {
        File dir = new File("datapacks");
        dir.mkdirs();
        File defaultPack = new File("datapacks/default.json");
        if (!defaultPack.exists()) DataPack.saveDefault(defaultPack);
    }

    private DataPack getDataPackForWorld(String worldName) {
        File dir = new File(currentWorldDir != null ? currentWorldDir : new File("saves", worldName), "datapacks");
        File[] zips = dir.listFiles((d, n) -> n.endsWith(".zip"));
        if (zips != null && zips.length > 0) {
            try { return DataPackZip.load(zips[0]); } catch (Exception ignored) {}
        }
        return DataPack.load(new File("datapacks/default.json"));
    }

    private void createWorldWithSeed() {
        long seed = inputSeed.isEmpty() ? new Random().nextLong() : inputSeed.hashCode();
        String name = inputSeed.isEmpty()
                ? "world_" + System.currentTimeMillis()
                : "world_" + inputSeed;
        try {
            currentWorldDir = WorldStorage.createWorldFolder(new File("saves"), name);
            currentWorldName = name;
            DataPack dp = getDataPackForWorld(name);
            world = new World(WORLD_W, WORLD_H, seed, dp);
            world.name = name;
            world.seed = seed;
            world.dataPackName = dp.name;
            isMultiplayer = false;
            startPlaying();
        } catch (Exception ex) { ex.printStackTrace(); }
    }

    private void deleteWorld() {
        if (worldSaves.isEmpty()) return;
        WorldStorage.deleteRecursive(worldSaves.get(selectedWorldIndex).folder);
        refreshWorldSaves();
        if (selectedWorldIndex >= worldSaves.size())
            selectedWorldIndex = Math.max(0, worldSaves.size() - 1);
    }

    private void loadSelectedWorld() {
        if (worldSaves.isEmpty()) return;
        WorldSave ws = worldSaves.get(selectedWorldIndex);
        currentWorldDir = ws.folder;
        currentWorldName = ws.name;
        try {
            this.world = WorldStorage.loadWorldFolder(ws.folder);
            if (this.world == null) return;
            isMultiplayer = false;
            startPlaying();
        } catch (Exception ex) { ex.printStackTrace(); }
    }

    private void startPlaying() {
        int sx = world.getWidth() / 2;
        int sy = world.findSurface(sx);
        player = new Player(sx * TILE, (sy - 3) * TILE);
        player.skinColor  = charSkinColor;
        player.shirtColor = charShirtColor;
        player.pantsColor = charPantsColor;
        player.hairColor  = charHairColor;
        player.hairStyle  = charHairStyle;
        player.wasInAir = false;
        player.fallStartY = player.y;
        monsters.clear(); villagers.clear(); floaters.clear(); chatLog.clear(); remotePlayers.clear(); peacefulMobs.clear();
        Arrays.fill(inventory, null); Arrays.fill(craftGrid, null);
        if (mode == GameMode.CREATIVE) {
            addToInventory(ItemStack.of(World.WORKBENCH, 1));
            addToInventory(ItemStack.of(World.FURNACE, 1));
            addToInventory(ItemStack.of(World.CHEST, 1));
            addToInventory(ItemStack.of(World.COIN_GOLD, 999));
            addToInventory(ItemStack.of(World.DIRT, 999));
            addToInventory(ItemStack.of(World.STONE, 999));
            addToInventory(ItemStack.of(World.BG_STONE, 999));
        }
        if (!isMultiplayer) loadPlayerProgress();
        Random rnd = new Random();
        for (int i = 0; i < world.villageX.size(); i++) {
            // Первый житель в деревне — всегда фермер (type 0)
            villagers.add(new Villager(world.villageX.get(i) * TILE, world.villageY.get(i) * TILE, 0));
            // Остальные — случайные
            for (int k = 0; k < 3; k++) {
                villagers.add(new Villager(world.villageX.get(i) * TILE, world.villageY.get(i) * TILE, rnd.nextInt(12)));
            }
        }
        if (!villagers.isEmpty()) unlock("village");
        for (int i = 0; i < 30; i++) {
            int mx = 50 + rnd.nextInt(world.getWidth() - 100);
            int my = world.findSurface(mx) - 2;
            if (world.getBlock(mx, my) == World.AIR && world.getBlock(mx, my - 1) == World.AIR) peacefulMobs.add(new PeacefulMob(mx * TILE, my * TILE, rnd.nextInt(4)));
        }
        if (world.dataPackName != null) {
            File dpFile = new File("datapacks/" + world.dataPackName + ".json");
            if (dpFile.exists()) world.dataPack = DataPack.load(dpFile);
        }
        selectedSlot = 0; inventoryOpen = false; activeContainer = null; containerSlots = null; draggedStack = null;
        gameTime = 0; state = GameState.PLAYING; xp = 0; xpLevel = 0; xpToNext = 20;
        addChatMessage("Добро пожаловать в TerrariaMini gamma 1.0!", Color.YELLOW);
        addChatMessage("T — чат, E — инвентарь+крафт, ПКМ по жителю — торговля, F11 — fullscreen", Color.CYAN);
        world.ensureRuntimeState();
        // спавн мобов в данжах
        for (int[] m : world.dungeonMobs) {
            monsters.add(new Monster(m[0], m[1], m[2]));
        }
        FuncRegistry.loadFromDatapack(new File("datapacks"));
        if (world.liquid == null) world.liquid = new byte[world.getWidth()][world.getHeight()];
        if (world.surfaceMap == null) {
            world.surfaceMap = new double[world.getWidth()];
            for (int x = 0; x < world.getWidth(); x++) world.surfaceMap[x] = world.findSurface(x);
        }
        requestFocusInWindow();
    }
    private void loadPlayerProgress() {
        if (currentWorldDir == null) return;
        File f = new File(playerDataFile(currentPlayerId()));
        if (!f.exists()) return;
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(f))) {
            PlayerSave ps = (PlayerSave) in.readObject();
            if (player != null) {
                player.x = ps.x; player.y = ps.y;
                player.hp = ps.hp; player.maxHp = ps.maxHp;
                player.hunger = ps.hunger; player.satiety = ps.satiety;
            }
            xp = ps.xp; xpLevel = ps.xpLevel; xpToNext = ps.xpToNext;
            selectedSlot = ps.selectedSlot;
            for (int i = 0; i < inventory.length && i < ps.inventory.length; i++)
                inventory[i] = ps.inventory[i];
            for (Achievement a : achievements) a.unlocked = ps.unlockedAchievements.contains(a.id);
            if (ps.name != null && !ps.name.isEmpty()) playerName = ps.name;
            if (ps.nbt != null) player.nbt = ps.nbt;
            addChatMessage("Прогресс загружен", new Color(120, 255, 120));
        } catch (Exception ex) { ex.printStackTrace(); }
        loadAchievements();
    }
    private void respawn() {
        int sx = world.getWidth() / 2;
        int sy = world.findSurface(sx);
        player.x = sx * TILE; player.y = (sy - 3) * TILE; player.vx = 0; player.vy = 0;
        player.hp = player.maxHp;
        player.wasInAir = false;
        player.fallStartY = player.y;  
        state = GameState.PLAYING;
    }

    private void backToMenu() {
        if (world != null && world.getWidth() > 10) saveCurrentWorld(); savePlayerProgress();
        if (mp != null) { mp.close(); mp = null; }
        state = GameState.MENU;
        refreshWorldSaves();
        savePlayerProgress();
    }

    private void saveCurrentWorld() {
        if (world == null || world.getWidth() <= 10 || currentWorldDir == null) return;
        try {
            WorldStorage.saveWorldFolder(currentWorldDir, world);
            savePlayerProgress();
        } catch (Exception ex) { ex.printStackTrace(); }
    }

    public World getWorld() { return world; }
    public Player getPlayer() { return player; }
    public List<RemotePlayer> getRemotePlayers() { return remotePlayers; }
    public void onRemoteChat(String text) {
        Object[] r = parseMcColor(text, new Color(100, 240, 255));
        addChatMessage((String) r[0], (Color) r[1]);
    }
    public void onRemoteBlockChange(int x, int y, int block) { if (world != null && world.getWidth() > 10) world.setBlock(x, y, block); }
    public void onRemoteBgChange(int x, int y, int block) { if (world != null && world.getWidth() > 10) world.setBackground(x, y, block); }
    public void onRemoteDamage(int dmg) { if (player != null && !player.godMode) { player.hp -= dmg; player.hurtCooldown = 30; Sound.play(Sound.HURT); } }

    public void onWorldReceived(World receivedWorld, double spawnX, double spawnY) {
        this.world = receivedWorld;
        this.world.ensureRuntimeState();
        int sx = (int) (spawnX / TILE) + 2;
        if (sx >= world.getWidth() - 2) sx = world.getWidth() / 2;
        int sy = world.findSurface(sx);
        player = new Player(sx * TILE, (sy - 3) * TILE);
        player.wasInAir = false;
        player.fallStartY = player.y;
        monsters.clear(); villagers.clear(); floaters.clear(); remotePlayers.clear(); peacefulMobs.clear();
        Arrays.fill(inventory, null); Arrays.fill(craftGrid, null);
        Random rnd = new Random();
        for (int i = 0; i < world.villageX.size(); i++) villagers.add(new Villager(world.villageX.get(i) * TILE, world.villageY.get(i) * TILE, rnd.nextInt(12)));
        for (int i = 0; i < 30; i++) {
            int mx = 50 + rnd.nextInt(world.getWidth() - 100);
            int my = world.findSurface(mx) - 2;
            if (world.getBlock(mx, my) == World.AIR) peacefulMobs.add(new PeacefulMob(mx * TILE, my * TILE, rnd.nextInt(4)));
        }
        selectedSlot = 0; inventoryOpen = false; activeContainer = null; containerSlots = null; draggedStack = null;
        gameTime = 0; state = GameState.PLAYING; xp = 0; xpLevel = 0; xpToNext = 20;
        addChatMessage("Мир получен от хоста!", new Color(120, 255, 120));
        addChatMessage("Ты играешь в общем мире с другими игроками.", new Color(255, 220, 100));
        requestFocusInWindow();
        List<ServerList.Entry> servers = ServerList.load();
        boolean exists = servers.stream().anyMatch(e -> e.address.equals(mpAddress));
        if (!exists) {
            servers.add(new ServerList.Entry("Сервер", mpAddress, 25565));
            ServerList.save(servers);
        }
    }
    public void saveOnExit() {
        if (state == GameState.PLAYING || state == GameState.PAUSED) {
            saveCurrentWorld();
            savePlayerProgress();
        }
    }

    public void onConnectionFailed(String reason) {
        addChatMessage("Не удалось подключиться: " + reason, new Color(255, 100, 100));
        if (mp != null) { mp.close(); mp = null; }
        world = null; player = null;
        state = GameState.MULTIPLAYER;
    }

    static class Modules {
        public static final boolean SHOW_BACKGROUND = false;
        public static final boolean AUTO_GEN_BG = false;
        public static final boolean EXTENDED_CRAFTING = true;
        public static final boolean HUNGER_SYSTEM = true;
        public static final boolean TEMPERATURE = true;
        public static final boolean WATER_PHYSICS = true;
        public static final boolean DAY_NIGHT_MOBS = true;
        public static final boolean FALL_DAMAGE = true;
        public static final boolean TOOLS_WEAR = true;
        public static final boolean DURABILITY_SHOWN = true;
    }

    private static BufferedImage loadIcon() {
        // 1) рядом с .class (папка terrariamini/)
        try {
            java.net.URL url = TerrariaMini.class.getResource("/terrariamini/icon.png");
            if (url != null) return javax.imageio.ImageIO.read(url);
        } catch (Exception ignored) {}
        // 2) в корне jar (если положить icon.png в корень при сборке)
        try {
            java.net.URL url = TerrariaMini.class.getResource("/icon.png");
            if (url != null) return javax.imageio.ImageIO.read(url);
        } catch (Exception ignored) {}
        // 3) в рабочей папке (рядом с jar)
        try {
            java.io.File f = new java.io.File("icon.png");
            if (f.exists()) return javax.imageio.ImageIO.read(f);
        } catch (Exception ignored) {}
        // 4) рядом с исходниками (src/terrariamini/icon.png)
        try {
            java.io.File f = new java.io.File("src/terrariamini/icon.png");
            if (f.exists()) return javax.imageio.ImageIO.read(f);
        } catch (Exception ignored) {}
        return null;
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("TerrariaMini gamma 1.0");

            // иконка окна (и в таскбаре)
            BufferedImage icon = loadIcon();
            if (icon != null) {
                java.util.List<BufferedImage> icons = new java.util.ArrayList<>();
                icons.add(icon);
                // при желании — несколько размеров, если icon.png большой
                if (icon.getWidth() >= 64) {
                    icons.add(scaleImage(icon, 64));
                    icons.add(scaleImage(icon, 32));
                    icons.add(scaleImage(icon, 16));
                }
                frame.setIconImages(icons);
            }

            TerrariaMini game = new TerrariaMini(frame);
            frame.add(game);
            frame.pack();
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setLocationRelativeTo(null);
            frame.setResizable(true);
            frame.setVisible(true);
            game.requestFocusInWindow();
        });
    }

    private static BufferedImage scaleImage(BufferedImage src, int size) {
        BufferedImage dst = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dst.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(src, 0, 0, size, size, null);
        g.dispose();
        return dst;
    }
    // ==================== PIXEL FONT ====================
    static class PixelFont {
        private static final Map<String, Font> cache = new HashMap<>();
        public static Font font(int size, int style) {
            String key = size + "_" + style;
            Font f = cache.get(key);
            if (f != null) return f;
            String[] preferred = {"Press Start 2P", "Pixel", "Minecraft", "Fixedsys", "Terminal", "Courier New", "Monospaced"};
            String[] avail = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
            Set<String> availSet = new HashSet<>(Arrays.asList(avail));
            String chosen = "Monospaced";
            for (String p : preferred) if (availSet.contains(p)) { chosen = p; break; }
            f = new Font(chosen, style, size);
            cache.put(key, f);
            return f;
        }
    }

    // ==================== TOOL UTIL ====================
    static class ToolUtil {
        static boolean isPickaxe(int id) { return id == World.PICK_WOOD || id == World.PICK_STONE || id == World.PICK_IRON || id == World.PICK_DIAMOND || id == World.PICK_COPPER; }
        static boolean isAxe(int id) { return id == World.AXE_WOOD || id == World.AXE_STONE || id == World.AXE_IRON || id == World.AXE_DIAMOND || id == World.AXE_COPPER; }
        static boolean isSword(int id) { return id == World.SWORD_WOOD || id == World.SWORD_STONE || id == World.SWORD_IRON || id == World.SWORD_DIAMOND || id == World.SWORD_COPPER; }
        static boolean isTool(int id) { return isPickaxe(id) || isAxe(id) || isSword(id); }

        static int getToolPower(ItemStack s) {
            if (s == null) return 1;
            switch (s.id) {
                case World.PICK_WOOD: return 2;
                case World.PICK_STONE: return 3;
                case World.PICK_IRON: return 5;
                case World.PICK_DIAMOND: return 8;
                case World.AXE_WOOD: return 2;
                case World.AXE_STONE: return 3;
                case World.AXE_IRON: return 5;
                case World.AXE_DIAMOND: return 8;
                default: return 1;
            }
        }

        static int getToolBonus(ItemStack s, int blockId) {
            if (s == null) return 0;
            if (isPickaxe(s.id)) if (blockId == World.STONE || blockId == World.COAL || blockId == World.IRON || blockId == World.GOLD || blockId == World.DIAMOND) return 4;
            if (isAxe(s.id)) if (blockId == World.WOOD || blockId == World.LEAVES || blockId == World.PLANK) return 4;
            return 0;
        }

        static boolean isWrongTool(ItemStack s, int blockId) {
            if (s == null) return false;
            if (isPickaxe(s.id)) return blockId == World.WOOD || blockId == World.LEAVES || blockId == World.PLANK;
            if (isAxe(s.id)) return blockId == World.STONE || blockId == World.COAL || blockId == World.IRON || blockId == World.GOLD || blockId == World.DIAMOND;
            return false;
        }

        static int getBlockHardness(int blockId) {
            switch (blockId) {
                case World.DIRT: case World.GRASS: case World.SAND: case World.SNOW: case World.LEAVES: return 1;
                case World.WOOD: case World.PLANK: case World.ICE: return 2;
                case World.STONE: case World.CHEST: return 3;
                case World.DUNGEON_BRICK: return 5;
                case World.DUNGEON_BRICK_ICE: case World.DUNGEON_BRICK_HELL:
                case World.DUNGEON_BRICK_JUNGLE: case World.DUNGEON_BRICK_DESERT: return 5;
                case World.COAL: case World.WORKBENCH: return 4;
                case World.IRON: case World.FURNACE: return 5;
                case World.GOLD: return 6;
                case World.DIAMOND: return 8;
                case World.HELLSTONE: return 6;
                case World.OBSIDIAN: return 10;
                case World.DEMONITE: return 9;
                case World.BG_STONE: case World.BG_DIRT: case World.BG_WOOD: case World.BG_PLANK: return 1;
                case World.DOOR_CLOSED: return 2;
                default: return 2;
            }
        }

        static int getSwordDamage(ItemStack s) {
            if (s == null) return 3;
            switch (s.id) {
                case World.SWORD_WOOD: return 5;
                case World.SWORD_STONE: return 8;
                case World.SWORD_IRON: return 12;
                case World.SWORD_DIAMOND: return 18;
                case World.PICK_WOOD: return 3;
                case World.PICK_STONE: return 4;
                case World.PICK_IRON: return 6;
                case World.PICK_DIAMOND: return 9;
                case World.AXE_WOOD: return 4;
                case World.AXE_STONE: return 6;
                case World.AXE_IRON: return 9;
                case World.AXE_DIAMOND: return 13;
                default: return 3;
            }
        }

        static String getTooltip(int id) {
            switch (id) {
                case World.PICK_WOOD: return "Сила копания: 2";
                case World.PICK_STONE: return "Сила копания: 3";
                case World.PICK_IRON: return "Сила копания: 5";
                case World.PICK_DIAMOND: return "Сила копания: 8";
                case World.SWORD_WOOD: return "Урон: 5";
                case World.SWORD_STONE: return "Урон: 8";
                case World.SWORD_IRON: return "Урон: 12";
                case World.SWORD_DIAMOND: return "Урон: 18";
                case World.AXE_WOOD: return "Рубит дерево · урон 4";
                case World.AXE_STONE: return "Рубит дерево · урон 6";
                case World.AXE_IRON: return "Рубит дерево · урон 9";
                case World.AXE_DIAMOND: return "Рубит дерево · урон 13";
                case World.IRON_INGOT: return "Переплавь железную руду";
                case World.GOLD_INGOT: return "Ценно!";
                case World.DIAMOND_GEM: return "Редкий материал";
                case World.COIN_GOLD: return "Валюта для торговли";
                case World.TORCH: return "Освещает пещеры";
                case World.WORKBENCH: return "ПКМ — крафт";
                case World.FURNACE: return "ПКМ — плавка руды";
                case World.CHEST: return "ПКМ — хранилище";
                case World.BREAD: return "ПКМ — съесть (+5 HP)";
                case World.APPLE: return "ПКМ — съесть (+3 HP)";
                case World.MEAT_COOKED: return "ПКМ — съесть (+10 HP)";
                case World.GOLDEN_APPLE: return "ПКМ — съесть (+50 HP)";
                case World.POTION_HEAL: return "ПКМ — +50 HP";
                case World.POTION_STRENGTH: return "ПКМ — сила на 10с";
                case World.POTION_SPEED: return "ПКМ — скорость на 10с";
                case World.POTION_NIGHT: return "ПКМ — ночное зрение";
                case World.POTION_FIRE: return "ПКМ — огнестойкость";
                case World.BUCKET_EMPTY: return "ПКМ по воде/лаве — набрать";
                case World.BUCKET_WATER: return "ПКМ — вылить воду";
                case World.BUCKET_LAVA: return "ПКМ — вылить лаву";
                default: return "";
            }
        }
    }

    static class DungeonRegistry {
        static class DungeonType {
            String id, name;
            int brickBlock;
            int[] mobTypes;         // индексы монстров (0=zombie, 1=slime, 2=skeleton, 100+ = боссы)
            int minRooms, maxRooms;
            int minDepth, maxDepth; // насколько глубоко от поверхности
            boolean canBeAboveGround; // может ли быть над землёй
            int spawnBossChance;    // 0..100 — шанс босса в конце
            DungeonType(String id) { this.id = id; this.name = id; }
        }

        static void loadFromJson(String json) {
            try {
                String id = extract(json, "id", "custom");
                DungeonType t = new DungeonType(id);
                t.name = extract(json, "name", id);
                t.brickBlock = TerrariaMini.parseBlockIdPublic(extract(json, "brick", "dungeon_brick"));
                t.minRooms = (int) num(json, "minRooms", 3);
                t.maxRooms = (int) num(json, "maxRooms", 8);
                t.minDepth = (int) num(json, "minDepth", 20);
                t.maxDepth = (int) num(json, "maxDepth", 50);
                t.canBeAboveGround = bool(json, "aboveGround", false);
                t.spawnBossChance = (int) num(json, "bossChance", 20);

                // мобы
                String mobsStr = extract(json, "mobs", "");
                if (!mobsStr.isEmpty()) {
                    java.util.List<Integer> list = new java.util.ArrayList<>();
                    for (String m : mobsStr.split(",")) {
                        String trimmed = m.trim();
                        if (trimmed.equals("zombie")) list.add(0);
                        else if (trimmed.equals("slime")) list.add(1);
                        else if (trimmed.equals("skeleton")) list.add(2);
                        else try { list.add(Integer.parseInt(trimmed)); } catch (Exception ignored) {}
                    }
                    t.mobTypes = list.stream().mapToInt(Integer::intValue).toArray();
                } else {
                    t.mobTypes = new int[]{0};
                }

                types.put(id, t);

                // лут
                int lootStart = json.indexOf("\"loot\"");
                if (lootStart < 0) return;
                int arrStart = json.indexOf('[', lootStart);
                int arrEnd = json.indexOf(']', arrStart);
                if (arrStart < 0 || arrEnd < 0) return;
                String arr = json.substring(arrStart + 1, arrEnd);

                LootTable lt = new LootTable();
                lt.id = id;
                for (String entry : arr.split("\\}\\s*,\\s*\\{")) {
                    entry = entry.replace("{", "").replace("}", "");
                    String itemName = extract(entry, "item", "");
                    int itemId = TerrariaMini.parseBlockIdPublic(itemName);
                    if (itemId < 0) continue;
                    int min = (int) num(entry, "min", 1);
                    int max = (int) num(entry, "max", min);
                    int chance = (int) num(entry, "chance", 100);
                    lt.items.add(new int[]{itemId, min, max, chance});
                }
                loots.put(id, lt);
            } catch (Exception ignored) {}
        }

        static String extract(String s, String key, String def) {
            int i = s.indexOf("\"" + key + "\"");
            if (i < 0) return def;
            int colon = s.indexOf(':', i);
            int start = s.indexOf('"', colon) + 1;
            int end = s.indexOf('"', start);
            if (start <= 0 || end < 0) return def;
            return s.substring(start, end);
        }

        static double num(String s, String key, double def) {
            try {
                int i = s.indexOf("\"" + key + "\"");
                if (i < 0) return def;
                int colon = s.indexOf(':', i);
                int end = s.indexOf(',', colon);
                if (end < 0) end = s.indexOf('}', colon);
                return Double.parseDouble(s.substring(colon + 1, end).trim());
            } catch (Exception e) { return def; }
        }

        static boolean bool(String s, String key, boolean def) {
            try {
                int i = s.indexOf("\"" + key + "\"");
                if (i < 0) return def;
                int colon = s.indexOf(':', i);
                int end = s.indexOf(',', colon);
                if (end < 0) end = s.indexOf('}', colon);
                return Boolean.parseBoolean(s.substring(colon + 1, end).trim());
            } catch (Exception e) { return def; }
        }

        static class LootTable {
            String id;
            java.util.List<int[]> items = new java.util.ArrayList<>(); // [itemId, min, max, chance*100]
        }

        static final java.util.Map<String, DungeonType> types = new java.util.LinkedHashMap<>();
        static final java.util.Map<String, LootTable> loots = new java.util.LinkedHashMap<>();

        static void registerDefault() {
            types.clear(); loots.clear();

            DungeonType classic = new DungeonType("classic");
            classic.name = "Классический данж";
            classic.brickBlock = World.DUNGEON_BRICK;
            classic.mobTypes = new int[]{0, 2};
            classic.minRooms = 4; classic.maxRooms = 8;
            classic.minDepth = 20; classic.maxDepth = 50;
            classic.canBeAboveGround = false;
            classic.spawnBossChance = 20;
            types.put(classic.id, classic);

            DungeonType ice = new DungeonType("ice");
            ice.name = "Ледяной данж";
            ice.brickBlock = World.DUNGEON_BRICK_ICE;
            ice.mobTypes = new int[]{2};
            ice.minRooms = 5; ice.maxRooms = 9;
            ice.minDepth = 15; ice.maxDepth = 40;
            ice.canBeAboveGround = true;
            ice.spawnBossChance = 15;
            types.put(ice.id, ice);

            DungeonType hell = new DungeonType("hell");
            hell.name = "Адский данж";
            hell.brickBlock = World.DUNGEON_BRICK_HELL;
            hell.mobTypes = new int[]{0, 1, 2};
            hell.minRooms = 6; hell.maxRooms = 10;
            hell.minDepth = 30; hell.maxDepth = 60;
            hell.canBeAboveGround = false;
            hell.spawnBossChance = 40;
            types.put(hell.id, hell);

            DungeonType jungle = new DungeonType("jungle");
            jungle.name = "Джунглевый данж";
            jungle.brickBlock = World.DUNGEON_BRICK_JUNGLE;
            jungle.mobTypes = new int[]{1};
            jungle.minRooms = 4; jungle.maxRooms = 7;
            jungle.minDepth = 15; jungle.maxDepth = 35;
            jungle.canBeAboveGround = true;
            jungle.spawnBossChance = 25;
            types.put(jungle.id, jungle);

            DungeonType desert = new DungeonType("desert");
            desert.name = "Пустынный данж";
            desert.brickBlock = World.DUNGEON_BRICK_DESERT;
            desert.mobTypes = new int[]{2};
            desert.minRooms = 3; desert.maxRooms = 6;
            desert.minDepth = 10; desert.maxDepth = 30;
            desert.canBeAboveGround = true;
            desert.spawnBossChance = 10;
            types.put(desert.id, desert);

            // лут-таблицы
            LootTable commonLoot = new LootTable();
            commonLoot.id = "common";
            commonLoot.items.add(new int[]{World.COIN_GOLD, 10, 30, 100});
            commonLoot.items.add(new int[]{World.IRON_INGOT, 1, 4, 80});
            commonLoot.items.add(new int[]{World.TORCH, 4, 8, 60});
            commonLoot.items.add(new int[]{World.POTION_HEAL, 1, 1, 30});
            commonLoot.items.add(new int[]{World.SWORD_IRON, 1, 1, 15});
            loots.put(commonLoot.id, commonLoot);

            LootTable iceLoot = new LootTable();
            iceLoot.id = "ice";
            iceLoot.items.add(new int[]{World.COIN_GOLD, 15, 40, 100});
            iceLoot.items.add(new int[]{World.SNOW_PLANK, 8, 16, 80});
            iceLoot.items.add(new int[]{World.ICE, 4, 8, 70});
            iceLoot.items.add(new int[]{World.DIAMOND_GEM, 1, 2, 40});
            iceLoot.items.add(new int[]{World.POTION_NIGHT, 1, 1, 20});
            loots.put(iceLoot.id, iceLoot);

            LootTable hellLoot = new LootTable();
            hellLoot.id = "hell";
            hellLoot.items.add(new int[]{World.COIN_GOLD, 50, 100, 100});
            hellLoot.items.add(new int[]{World.OBSIDIAN, 2, 4, 80});
            hellLoot.items.add(new int[]{World.DEMONITE, 1, 3, 50});
            hellLoot.items.add(new int[]{World.DIAMOND_GEM, 2, 3, 60});
            hellLoot.items.add(new int[]{World.POTION_FIRE, 1, 1, 40});
            hellLoot.items.add(new int[]{World.SWORD_DIAMOND, 1, 1, 20});
            loots.put(hellLoot.id, hellLoot);

            LootTable jungleLoot = new LootTable();
            jungleLoot.id = "jungle";
            jungleLoot.items.add(new int[]{World.COIN_GOLD, 20, 50, 100});
            jungleLoot.items.add(new int[]{World.LEAVES, 8, 16, 80});
            jungleLoot.items.add(new int[]{World.MUSHROOM, 3, 6, 60});
            jungleLoot.items.add(new int[]{World.POTION_REGEN, 1, 1, 30});
            loots.put(jungleLoot.id, jungleLoot);

            LootTable desertLoot = new LootTable();
            desertLoot.id = "desert";
            desertLoot.items.add(new int[]{World.COIN_GOLD, 15, 30, 100});
            desertLoot.items.add(new int[]{World.SAND, 8, 16, 70});
            desertLoot.items.add(new int[]{World.GOLD_INGOT, 1, 2, 40});
            loots.put(desertLoot.id, desertLoot);
        }
    }

    // ==================== CRAFTING ====================
    static class Crafting {
        static class Recipe {
            int resultId, resultCount;
            int[] ingredientIds, ingredientCounts;
            boolean needsTable;
            String category;
            Recipe(int rId, int rCount, int[] ids, int[] counts, boolean table, String cat) {
                resultId = rId; resultCount = rCount;
                ingredientIds = ids; ingredientCounts = counts;
                needsTable = table; category = cat;
            }
        }

        static final List<Recipe> recipes = new ArrayList<>();

        static {
            recipes.add(new Recipe(World.PLANK, 4, new int[]{World.WOOD}, new int[]{1}, false, "blocks"));
            recipes.add(new Recipe(World.BG_DIRT, 4, new int[]{World.DIRT}, new int[]{1}, false, "blocks"));
            recipes.add(new Recipe(World.BG_STONE, 4, new int[]{World.STONE}, new int[]{1}, false, "blocks"));
            recipes.add(new Recipe(World.BG_WOOD, 4, new int[]{World.WOOD}, new int[]{1}, false, "blocks"));
            recipes.add(new Recipe(World.BG_PLANK, 4, new int[]{World.PLANK}, new int[]{1}, false, "blocks"));
            recipes.add(new Recipe(World.WORKBENCH, 1, new int[]{World.PLANK}, new int[]{4}, false, "tools"));
            recipes.add(new Recipe(World.TORCH, 4, new int[]{World.COAL_ITEM, World.WOOD}, new int[]{1, 1}, false, "decor"));
            recipes.add(new Recipe(World.CHEST, 1, new int[]{World.PLANK}, new int[]{8}, true, "decor"));
            recipes.add(new Recipe(World.FURNACE, 1, new int[]{World.STONE}, new int[]{8}, true, "decor"));
            recipes.add(new Recipe(World.DOOR_CLOSED, 1, new int[]{World.PLANK, World.WOOD}, new int[]{6, 2}, true, "decor"));
            recipes.add(new Recipe(World.SWORD_WOOD, 1, new int[]{World.PLANK, World.WOOD}, new int[]{2, 1}, true, "tools"));
            recipes.add(new Recipe(World.PICK_WOOD, 1, new int[]{World.PLANK, World.WOOD}, new int[]{3, 2}, true, "tools"));
            recipes.add(new Recipe(World.AXE_WOOD, 1, new int[]{World.PLANK, World.WOOD}, new int[]{3, 2}, true, "tools"));
            recipes.add(new Recipe(World.SWORD_STONE, 1, new int[]{World.STONE, World.WOOD}, new int[]{2, 1}, true, "tools"));
            recipes.add(new Recipe(World.PICK_STONE, 1, new int[]{World.STONE, World.WOOD}, new int[]{3, 2}, true, "tools"));
            recipes.add(new Recipe(World.AXE_STONE, 1, new int[]{World.STONE, World.WOOD}, new int[]{3, 2}, true, "tools"));
            recipes.add(new Recipe(World.SWORD_IRON, 1, new int[]{World.IRON_INGOT, World.WOOD}, new int[]{2, 1}, true, "tools"));
            recipes.add(new Recipe(World.PICK_IRON, 1, new int[]{World.IRON_INGOT, World.WOOD}, new int[]{3, 2}, true, "tools"));
            recipes.add(new Recipe(World.AXE_IRON, 1, new int[]{World.IRON_INGOT, World.WOOD}, new int[]{3, 2}, true, "tools"));
            recipes.add(new Recipe(World.SWORD_DIAMOND, 1, new int[]{World.DIAMOND_GEM, World.WOOD}, new int[]{2, 1}, true, "tools"));
            recipes.add(new Recipe(World.PICK_DIAMOND, 1, new int[]{World.DIAMOND_GEM, World.WOOD}, new int[]{3, 2}, true, "tools"));
            recipes.add(new Recipe(World.AXE_DIAMOND, 1, new int[]{World.DIAMOND_GEM, World.WOOD}, new int[]{3, 2}, true, "tools"));
            recipes.add(new Recipe(World.STONE, 4, new int[]{World.DIRT}, new int[]{8}, true, "blocks"));
            recipes.add(new Recipe(World.DIRT, 4, new int[]{World.GRASS}, new int[]{4}, false, "blocks"));
            recipes.add(new Recipe(World.SNOW, 4, new int[]{World.ICE}, new int[]{2}, false, "blocks"));
            recipes.add(new Recipe(World.ICE, 1, new int[]{World.SNOW, World.STONE}, new int[]{4, 1}, true, "blocks"));
            recipes.add(new Recipe(World.GLASS, 1, new int[]{World.SAND}, new int[]{3}, true, "blocks"));
            recipes.add(new Recipe(World.BOOKSHELF, 1, new int[]{World.PLANK, World.WOOD}, new int[]{6, 3}, true, "decor"));
            recipes.add(new Recipe(World.LANTERN, 1, new int[]{World.TORCH, World.IRON_INGOT}, new int[]{4, 1}, true, "decor"));
            recipes.add(new Recipe(World.LADDER, 3, new int[]{World.PLANK, World.WOOD}, new int[]{3, 1}, true, "decor"));
            recipes.add(new Recipe(World.BED, 1, new int[]{World.PLANK, World.LEAVES}, new int[]{3, 3}, true, "decor"));
            recipes.add(new Recipe(World.SIGN, 1, new int[]{World.PLANK, World.WOOD}, new int[]{6, 2}, true, "decor"));
            recipes.add(new Recipe(World.BUCKET_EMPTY, 1, new int[]{World.IRON_INGOT}, new int[]{3}, true, "tools"));
            recipes.add(new Recipe(World.BREWING_STAND, 1, new int[]{World.WOOD, World.STONE}, new int[]{6, 4}, true, "decor"));
            recipes.add(new Recipe(World.FLASK, 4, new int[]{World.GLASS}, new int[]{1}, true, "tools"));
            recipes.add(new Recipe(World.POTION_HEAL, 1, new int[]{World.FLASK, World.MUSHROOM}, new int[]{1, 3}, true, "potion"));
            recipes.add(new Recipe(World.POTION_SPEED, 1, new int[]{World.FLASK, World.CARROT, World.GRASS}, new int[]{1, 2, 1}, true, "potion"));
            recipes.add(new Recipe(World.POTION_STRENGTH, 1, new int[]{World.FLASK, World.MEAT_RAW, World.COAL_ITEM}, new int[]{1, 2, 1}, true, "potion"));
            recipes.add(new Recipe(World.POTION_REGEN, 1, new int[]{World.FLASK, World.APPLE, World.MUSHROOM}, new int[]{1, 1, 2}, true, "potion"));
            recipes.add(new Recipe(World.POTION_NIGHT, 1, new int[]{World.FLASK, World.COAL_ITEM, World.TORCH}, new int[]{1, 1, 2}, true, "potion"));
            recipes.add(new Recipe(World.POTION_FIRE, 1, new int[]{World.FLASK, World.OBSIDIAN, World.LAVA}, new int[]{1, 1, 1}, true, "potion"));
            recipes.add(new Recipe(World.BREAD, 1, new int[]{World.WHEAT_ITEM}, new int[]{3}, false, "food"));
            recipes.add(new Recipe(World.MEAT_COOKED, 1, new int[]{World.MEAT_RAW, World.COAL_ITEM}, new int[]{1, 1}, true, "food"));
            recipes.add(new Recipe(World.MUSHROOM_SOUP, 1, new int[]{World.MUSHROOM, World.BREAD}, new int[]{3, 1}, true, "food"));
            recipes.add(new Recipe(World.GOLDEN_APPLE, 1, new int[]{World.APPLE, World.GOLD_INGOT}, new int[]{1, 3}, true, "food"));
            recipes.add(new Recipe(World.STICK, 4, new int[]{World.PLANK}, new int[]{2}, false, "misc"));
            recipes.add(new Recipe(World.PICK_COPPER,  1, new int[]{World.COPPER_INGOT, World.STICK}, new int[]{3, 2}, true, "tools"));
            recipes.add(new Recipe(World.AXE_COPPER,   1, new int[]{World.COPPER_INGOT, World.STICK}, new int[]{3, 2}, true, "tools"));
            recipes.add(new Recipe(World.SWORD_COPPER, 1, new int[]{World.COPPER_INGOT, World.STICK}, new int[]{2, 1}, true, "tools"));
            recipes.add(new Recipe(World.LEATHER_HELMET, 1, new int[]{World.MEAT_RAW}, new int[]{4}, true, "armor"));
            recipes.add(new Recipe(World.LEATHER_CHEST,  1, new int[]{World.MEAT_RAW}, new int[]{7}, true, "armor"));
            recipes.add(new Recipe(World.LEATHER_LEGS,   1, new int[]{World.MEAT_RAW}, new int[]{6}, true, "armor"));
            recipes.add(new Recipe(World.LEATHER_BOOTS,  1, new int[]{World.MEAT_RAW}, new int[]{3}, true, "armor"));
            for (int[] set : new int[][]{
                {World.COPPER_HELMET, World.COPPER_CHEST, World.COPPER_LEGS, World.COPPER_BOOTS, World.COPPER_INGOT},
                {World.IRON_HELMET, World.IRON_CHEST, World.IRON_LEGS, World.IRON_BOOTS, World.IRON_INGOT},
                {World.GOLD_HELMET, World.GOLD_CHEST, World.GOLD_LEGS, World.GOLD_BOOTS, World.GOLD_INGOT},
                {World.DIAMOND_HELMET, World.DIAMOND_CHEST, World.DIAMOND_LEGS, World.DIAMOND_BOOTS, World.DIAMOND_GEM},
            }) {
                recipes.add(new Recipe(set[0], 1, new int[]{set[4]}, new int[]{5}, true, "armor"));
                recipes.add(new Recipe(set[1], 1, new int[]{set[4]}, new int[]{8}, true, "armor"));
                recipes.add(new Recipe(set[2], 1, new int[]{set[4]}, new int[]{7}, true, "armor"));
                recipes.add(new Recipe(set[3], 1, new int[]{set[4]}, new int[]{4}, true, "armor"));
            }
            recipes.add(new Recipe(World.CLOCK,   1, new int[]{World.GOLD_INGOT, World.STICK}, new int[]{4, 1}, true, "misc"));
            recipes.add(new Recipe(World.BARREL,  1, new int[]{World.PLANK, World.STICK}, new int[]{6, 2}, true, "decor"));
            recipes.add(new Recipe(World.CAULDRON,1, new int[]{World.IRON_INGOT}, new int[]{7}, true, "decor"));
            recipes.add(new Recipe(World.STONE_FURNACE, 1, new int[]{World.STONE}, new int[]{8}, false, "decor"));
            recipes.add(new Recipe(World.SANDSTONE, 4, new int[]{World.SAND}, new int[]{4}, true, "blocks"));
            recipes.add(new Recipe(World.SNOW_PLANK, 4, new int[]{World.SNOW}, new int[]{4}, true, "blocks"));
            recipes.add(new Recipe(World.SWORD_WOOD, 1, new int[]{World.PLANK, World.STICK}, new int[]{2, 1}, true, "tools"));
            recipes.add(new Recipe(World.PICK_WOOD, 1, new int[]{World.PLANK, World.STICK}, new int[]{3, 2}, true, "tools"));
            recipes.add(new Recipe(World.AXE_WOOD, 1, new int[]{World.PLANK, World.STICK}, new int[]{3, 2}, true, "tools"));
            recipes.add(new Recipe(World.SWORD_STONE, 1, new int[]{World.STONE, World.STICK}, new int[]{2, 1}, true, "tools"));
            recipes.add(new Recipe(World.PICK_STONE, 1, new int[]{World.STONE, World.STICK}, new int[]{3, 2}, true, "tools"));
            recipes.add(new Recipe(World.AXE_STONE, 1, new int[]{World.STONE, World.STICK}, new int[]{3, 2}, true, "tools"));
            recipes.add(new Recipe(World.SWORD_IRON, 1, new int[]{World.IRON_INGOT, World.STICK}, new int[]{2, 1}, true, "tools"));
            recipes.add(new Recipe(World.PICK_IRON, 1, new int[]{World.IRON_INGOT, World.STICK}, new int[]{3, 2}, true, "tools"));
            recipes.add(new Recipe(World.AXE_IRON, 1, new int[]{World.IRON_INGOT, World.STICK}, new int[]{3, 2}, true, "tools"));
            recipes.add(new Recipe(World.SWORD_DIAMOND, 1, new int[]{World.DIAMOND_GEM, World.STICK}, new int[]{2, 1}, true, "tools"));
            recipes.add(new Recipe(World.PICK_DIAMOND, 1, new int[]{World.DIAMOND_GEM, World.STICK}, new int[]{3, 2}, true, "tools"));
            recipes.add(new Recipe(World.AXE_DIAMOND, 1, new int[]{World.DIAMOND_GEM, World.STICK}, new int[]{3, 2}, true, "tools"));
        }

        static Recipe findRecipe(ItemStack[] grid, boolean hasTable) {
            for (Recipe r : recipes) {
                if (r.needsTable && !hasTable) continue;
                if (matchesRecipe(r, grid)) return r;
            }
            return null;
        }

        private static boolean matchesModRecipe(ModLoader.ModRecipe r, ItemStack[] grid) {
            Map<Integer, Integer> avail = new HashMap<>();
            int total = 0;
            for (ItemStack s : grid) { if (s == null) continue; avail.merge(s.id, s.count, Integer::sum); total += s.count; }
            int need = 0;
            for (int i = 0; i < r.ingredientIds.length; i++) need += r.ingredientCounts[i];
            if (total != need) return false;
            for (int i = 0; i < r.ingredientIds.length; i++) {
                Integer cnt = avail.get(r.ingredientIds[i]);
                if (cnt == null || cnt != r.ingredientCounts[i]) return false;
            }
            return true;
        }

        static List<Recipe> byCategory(String cat) {
            List<Recipe> list = new ArrayList<>();
            for (Recipe r : recipes) if (r.category.equals(cat)) list.add(r);
            return list;
        }

        private static boolean matchesRecipe(Recipe r, ItemStack[] grid) {
            Map<Integer, Integer> avail = new HashMap<>();
            int totalItems = 0;
            for (ItemStack s : grid) { if (s == null) continue; avail.merge(s.id, s.count, Integer::sum); totalItems += s.count; }
            int needTotal = 0;
            for (int i = 0; i < r.ingredientIds.length; i++) needTotal += r.ingredientCounts[i];
            if (totalItems != needTotal) return false;
            for (int i = 0; i < r.ingredientIds.length; i++) {
                Integer cnt = avail.get(r.ingredientIds[i]);
                if (cnt == null || cnt != r.ingredientCounts[i]) return false;
            }
            return true;
        }

        static void consumeRecipe(Recipe r, ItemStack[] grid) {
            for (int i = 0; i < r.ingredientIds.length; i++) {
                int need = r.ingredientCounts[i];
                for (int j = 0; j < grid.length && need > 0; j++) {
                    if (grid[j] != null && grid[j].id == r.ingredientIds[i]) {
                        int take = Math.min(need, grid[j].count);
                        grid[j].count -= take;
                        need -= take;
                        if (grid[j].count <= 0) grid[j] = null;
                    }
                }
            }
        }
    }

    // ==================== WORLD ====================
    static class World implements Serializable {
        private static final long serialVersionUID = 9L;

        public static final int AIR = 0;
        public static final int DIRT = 1;
        public static final int STONE = 2;
        public static final int GRASS = 3;
        public static final int SAND = 4;
        public static final int WOOD = 5;
        public static final int LEAVES = 6;
        public static final int COAL = 7;
        public static final int IRON = 8;
        public static final int GOLD = 9;
        public static final int DIAMOND = 10;
        public static final int CHEST = 11;
        public static final int FURNACE = 12;
        public static final int WORKBENCH = 13;
        public static final int TORCH = 14;
        public static final int IRON_INGOT = 15;
        public static final int GOLD_INGOT = 16;
        public static final int DIAMOND_GEM = 17;
        public static final int COAL_ITEM = 18;
        public static final int PLANK = 19;
        public static final int DOOR = 20;
        public static final int COIN_GOLD = 21;
        public static final int SNOW = 22;
        public static final int ICE = 23;
        public static final int SWORD_WOOD = 24;
        public static final int SWORD_STONE = 25;
        public static final int SWORD_IRON = 26;
        public static final int SWORD_DIAMOND = 27;
        public static final int PICK_WOOD = 28;
        public static final int PICK_STONE = 29;
        public static final int PICK_IRON = 30;
        public static final int PICK_DIAMOND = 31;
        public static final int AXE_WOOD = 32;
        public static final int AXE_STONE = 33;
        public static final int AXE_IRON = 34;
        public static final int AXE_DIAMOND = 35;
        public static final int DOOR_CLOSED = 36;
        public static final int DOOR_OPEN = 37;
        public static final int BG_STONE = 38;
        public static final int BG_DIRT = 39;
        public static final int BG_WOOD = 40;
        public static final int BG_PLANK = 41;
        public static final int CRAFT_TABLE = 42;
        public static final int BOOKSHELF = 50;
        public static final int GLASS = 51;
        public static final int LANTERN = 52;
        public static final int LADDER = 53;
        public static final int BED = 54;
        public static final int SIGN = 55;
        public static final int WATER = 56;
        public static final int LAVA = 57;
        public static final int BUCKET_EMPTY = 58;
        public static final int BUCKET_WATER = 59;
        public static final int BUCKET_LAVA = 60;
        public static final int WHEAT = 61;
        public static final int WHEAT_ITEM = 62;
        public static final int BREAD = 63;
        public static final int APPLE = 64;
        public static final int MEAT_RAW = 65;
        public static final int MEAT_COOKED = 66;
        public static final int MUSHROOM = 67;
        public static final int MUSHROOM_SOUP = 68;
        public static final int GOLDEN_APPLE = 69;
        public static final int CARROT = 70;
        public static final int POTION_HEAL = 71;
        public static final int POTION_STRENGTH = 72;
        public static final int POTION_SPEED = 73;
        public static final int POTION_NIGHT = 74;
        public static final int POTION_REGEN = 75;
        public static final int POTION_FIRE = 76;
        public static final int BREWING_STAND = 77;
        public static final int ALEMBIC = 78;
        public static final int FLASK = 79;
        public static final int HELLSTONE = 80;
        public static final int ASH = 81;
        public static final int OBSIDIAN = 82;
        public static final int DEMON_ALTAR = 83;
        public static final int DEMONITE = 84;
        public static final int HELL_PORTAL = 85;
        public static final int BOSS_SUMMON_SLIME = 86;
        public static final int BOSS_SUMMON_EYE = 87;
        public static final int BOSS_SUMMON_SKELETON = 88;
        public static final int BOSS_SUMMON_HELL = 89;
        public static final int HELL_CROWN = 90;
        public static final int WOOL_ITEM = 91;
        public static final int COPPER_ORE = 92;
        public static final int COPPER_INGOT = 93;
        public static final int STICK = 94;
        public static final int CLOCK = 95;
        public static final int BARREL = 96;
        public static final int CAULDRON = 97;
        public static final int EMERALD = 98;
        public static final int EMERALD_GEM = 99;
        public static final int SANDSTONE = 100;
        public static final int SNOW_PLANK = 101;
        public static final int PICK_COPPER = 102;
        public static final int AXE_COPPER = 103;
        public static final int SWORD_COPPER = 104;
        public static final int LEATHER_HELMET = 110;
        public static final int LEATHER_CHEST = 111;
        public static final int LEATHER_LEGS = 112;
        public static final int LEATHER_BOOTS = 113;
        public static final int GOLD_HELMET = 114;
        public static final int GOLD_CHEST = 115;
        public static final int GOLD_LEGS = 116;
        public static final int GOLD_BOOTS = 117;
        public static final int COPPER_HELMET = 118;
        public static final int COPPER_CHEST = 119;
        public static final int COPPER_LEGS = 120;
        public static final int COPPER_BOOTS = 121;
        public static final int IRON_HELMET = 122;
        public static final int IRON_CHEST = 123;
        public static final int IRON_LEGS = 124;
        public static final int IRON_BOOTS = 125;
        public static final int DIAMOND_HELMET = 126;
        public static final int DIAMOND_CHEST = 127;
        public static final int DIAMOND_LEGS = 128;
        public static final int DIAMOND_BOOTS = 129;
        public static final int STONE_FURNACE = 130;  
        public static final int DUNGEON_BRICK = 131;
        public static final int DUNGEON_BRICK_ICE = 132;
        public static final int DUNGEON_BRICK_HELL = 133;
        public static final int DUNGEON_BRICK_JUNGLE = 134;
        public static final int DUNGEON_BRICK_DESERT = 135;

        public static final int BIOME_FOREST = 0;
        public static final int BIOME_DESERT = 1;
        public static final int BIOME_SNOW = 2;
        public static final int BIOME_MOUNTAIN = 3;
        public static final int BIOME_JUNGLE = 4;
        public static final int BIOME_CORRUPTION = 5;
        public static final int BIOME_HELL = 6;

        private final int width, height;
        private final int[][] tiles;
        private final int[][] background;
        public String name = "world";
        public long seed = 0;
        public String dataPackName = "default";
        public final List<WorkBlock> workBlocks = new ArrayList<>();
        public final List<Integer> villageX = new ArrayList<>();
        public final List<Integer> villageY = new ArrayList<>();
        public transient double[] surfaceMap;
        public DataPack dataPack;
        public transient byte[][] liquid;
        // ---- активные регионы для оптимизации tick ----
        private static final int REGION = 32;
        private transient Set<Long> activeRegions = new HashSet<>();
        private transient int activeRegionAge = 0;
        public int[] biomeMap;
        private static long regionKey(int rx, int ry) {
            return ((long) rx << 32) | (ry & 0xFFFFFFFFL);
        }
        private int regionOf(int tile) { return tile / REGION; }

        /** Помечает регион (и соседние) как активный — там будет тикать песок/жидкость. */
        public void markActive(int x, int y) {
            if (x < 0 || y < 0 || x >= width || y >= height) return;
            ensureActiveRegions();
            int rx = regionOf(x), ry = regionOf(y);
            for (int dx = -1; dx <= 1; dx++)
                for (int dy = -1; dy <= 1; dy++)
                    activeRegions.add(regionKey(rx + dx, ry + dy));
        }
        private void ensureActiveRegions() {
            if (activeRegions == null) activeRegions = new HashSet<>();
        }
        public transient byte[][] lightMap;
        public transient boolean needsLightUpdate = true;

        public World(int width, int height, long seed) { this(width, height, seed, null); }

        public World(int width, int height, long seed, DataPack dp) {
            this.width = width;
            this.height = height;
            this.tiles = new int[width][height];
            this.background = new int[width][height];
            this.liquid = new byte[width][height];
            this.lightMap = new byte[width][height];
            this.seed = seed;
            this.dataPack = dp;
            if (width > 10) generate(seed);
        }
        public int biomeAt(int x) {
            // у тебя биомы хранятся в generate() локально.
            // Проще: сохранять biome[] как transient-поле и заполнять в generate().
            if (biomeMap == null || x < 0 || x >= width) return BIOME_FOREST;
            return biomeMap[x];
        }

        private void generate(long seed) {
            Random rnd = new Random(seed);
            DataPack dp = this.dataPack != null ? this.dataPack : new DataPack();

            // ===== 1. БАЗОВЫЙ РЕЛЬЕФ =====
            double[] surface = new double[width];
            int base = height / 3;
            double basePhase = rnd.nextDouble() * Math.PI * 2;
            for (int x = 0; x < width; x++) {
                surface[x] = base;
                surface[x] += Math.sin(x * 0.02 + basePhase) * 2.0;
                surface[x] += Math.sin(x * 0.05) * 1.5;
                surface[x] += Math.sin(x * 0.11 + 1.3) * 0.6;
            }

            // ===== 2. ГОРЫ =====
            for (int m = 0; m < dp.mountainCount; m++) {
                int cx = 100 + rnd.nextInt(Math.max(1, width - 200));
                int peakHeight = 8 + rnd.nextInt(12);
                int radius = 40 + rnd.nextInt(60);
                for (int x = Math.max(0, cx - radius); x < Math.min(width, cx + radius); x++) {
                    double d = Math.abs(x - cx) / (double) radius;
                    surface[x] -= Math.cos(d * Math.PI / 2) * peakHeight;
                }
            }

            // ===== 3. РЕКИ =====
            List<int[]> riverCenters = new ArrayList<>();   // [xCenter, halfWidth, waterLevel]
            for (int r = 0; r < dp.riverCount; r++) {
                double baseX = 100 + rnd.nextInt(Math.max(1, width - 200));
                double halfWidth = 8 + rnd.nextInt(6);
                double amplitude = 20 + rnd.nextInt(40);
                double period = 200 + rnd.nextInt(200);
                double phase = rnd.nextDouble() * Math.PI * 2;

                // уровень воды = средний уровень поверхности в русле
                double waterLevel = 0;
                int samples = 0;
                for (int x = (int) (baseX - halfWidth * 3); x <= baseX + halfWidth * 3; x++) {
                    if (x < 0 || x >= width) continue;
                    waterLevel += surface[x];
                    samples++;
                }
                if (samples > 0) waterLevel /= samples;
                waterLevel += 1;

                for (int x = 0; x < width; x++) {
                    double cx = baseX + Math.sin(x / period * Math.PI * 2 + phase) * amplitude;
                    double dist = Math.abs(x - cx);
                    if (dist > halfWidth) continue;
                    double t = dist / halfWidth;
                    double depth = Math.cos(t * Math.PI / 2) * 4.0;
                    surface[x] += depth;
                }
                riverCenters.add(new int[]{(int) baseX, (int) halfWidth, (int) Math.round(waterLevel)});
            }

            // ===== 4. СГЛАЖИВАНИЕ =====
            for (int pass = 0; pass < 5; pass++) {
                double[] s2 = surface.clone();
                for (int x = 1; x < width - 1; x++) s2[x] = (surface[x - 1] + surface[x] * 2 + surface[x + 1]) / 4.0;
                surface = s2;
            }

            // ===== 5. БИОМЫ =====
            List<Integer> available = new ArrayList<>();
            available.add(BIOME_FOREST);
            if (dp.allowDesert) available.add(BIOME_DESERT);
            if (dp.allowSnow) available.add(BIOME_SNOW);
            if (dp.allowMountains) available.add(BIOME_MOUNTAIN);
            available.add(BIOME_JUNGLE);
            available.add(BIOME_CORRUPTION);

            int[] biome = new int[width];
            int biomeLen = 0;
            int currentBiome = available.get(rnd.nextInt(available.size()));
            int prevBiome = currentBiome;
            int transitionLeft = 0;
            for (int x = 0; x < width; x++) {
                if (biomeLen <= 0) {
                    prevBiome = currentBiome;
                    currentBiome = available.get(rnd.nextInt(available.size()));
                    biomeLen = 80 + rnd.nextInt(120);
                    transitionLeft = 16;
                }
                if (transitionLeft > 0) { biome[x] = (x % 2 == 0) ? prevBiome : currentBiome; transitionLeft--; }
                else biome[x] = currentBiome;
                biomeLen--;
            }

            // ===== 6. ЗАПОЛНЕНИЕ ТАЙЛОВ =====
            double dirtPhase = rnd.nextDouble() * Math.PI * 2;
            for (int x = 0; x < width; x++) {
                int top = (int) Math.round(surface[x]);
                top = Math.max(10, Math.min(height - 30, top));
                surface[x] = top;
                int surfaceBlock, soilBlock;
                switch (biome[x]) {
                    case BIOME_DESERT: surfaceBlock = SAND; soilBlock = SAND; break;
                    case BIOME_SNOW: surfaceBlock = SNOW; soilBlock = ICE; break;
                    case BIOME_MOUNTAIN: surfaceBlock = STONE; soilBlock = STONE; break;
                    case BIOME_JUNGLE: surfaceBlock = GRASS; soilBlock = DIRT; break;
                    case BIOME_CORRUPTION: surfaceBlock = DIRT; soilBlock = STONE; break;
                    default: surfaceBlock = GRASS; soilBlock = DIRT;
                }
                double dirtNoise = 5 + Math.sin(x * 0.05 + dirtPhase) * 1.5 + Math.sin(x * 0.13) * 0.8;
                int dirtDepth = (int) Math.max(3, Math.min(8, dirtNoise));

                for (int y = 0; y < height; y++) {
                    if (y < top) tiles[x][y] = AIR;
                    else if (y == top) tiles[x][y] = surfaceBlock;
                    else if (y < top + dirtDepth) tiles[x][y] = soilBlock;
                    else if (biome[x] == BIOME_SNOW && y < top + 3) tiles[x][y] = ICE;
                    else tiles[x][y] = STONE;
                }
            }

            // ===== 6.1. АД ВНИЗУ =====
            int hellStart = (int) (height * 0.85);
            for (int x = 0; x < width; x++) for (int y = hellStart; y < height; y++) {
                if (tiles[x][y] == STONE || tiles[x][y] == DIRT || tiles[x][y] == ICE)
                    tiles[x][y] = rnd.nextDouble() < 0.6 ? HELLSTONE : ASH;
            }
            for (int i = 0; i < 40; i++) {
                int cx = 10 + rnd.nextInt(Math.max(1, width - 20));
                int cy = hellStart + 5 + rnd.nextInt(Math.max(1, height - hellStart - 10));
                int size = 3 + rnd.nextInt(5);
                for (int k = 0; k < size; k++) {
                    int x = cx + rnd.nextInt(3) - 1;
                    int y = cy + rnd.nextInt(3) - 1;
                    if (inBounds(x, y) && tiles[x][y] == HELLSTONE) tiles[x][y] = DEMONITE;
                }
            }
            for (int i = 0; i < 6; i++) {
                int cx = 50 + rnd.nextInt(Math.max(1, width - 100));
                int cy = hellStart + 10 + rnd.nextInt(Math.max(1, height - hellStart - 20));
                if (inBounds(cx, cy)) tiles[cx][cy] = DEMON_ALTAR;
            }
            for (int i = 0; i < 15; i++) {
                int cx = 20 + rnd.nextInt(Math.max(1, width - 40));
                int cy = hellStart + 5 + rnd.nextInt(Math.max(1, height - hellStart - 10));
                int rx = 4 + rnd.nextInt(8), ry = 2 + rnd.nextInt(3);
                for (int dx = -rx; dx <= rx; dx++) for (int dy = -ry; dy <= ry; dy++) {
                    if ((dx * dx) / (double) (rx * rx) + (dy * dy) / (double) (ry * ry) > 1.0) continue;
                    int x = cx + dx, y = cy + dy;
                    if (inBounds(x, y) && tiles[x][y] == HELLSTONE) tiles[x][y] = LAVA;
                }
            }

            // ===== 7. ПЕЩЕРЫ =====
            for (int i = 0; i < dp.caveCount + rnd.nextInt(10); i++) {
                carveWorm(rnd.nextInt(width), (int) (height * (0.35 + rnd.nextDouble() * 0.55)), 60 + rnd.nextInt(200), 3 + rnd.nextInt(5), rnd);
            }
            for (int i = 0; i < 8 + rnd.nextInt(10); i++) {
                carveEllipse(20 + rnd.nextInt(Math.max(1, width - 40)), (int) (height * (0.4 + rnd.nextDouble() * 0.5)), 8 + rnd.nextInt(15), 6 + rnd.nextInt(10));
            }
            for (int i = 0; i < 4 + rnd.nextInt(6); i++) {
                int cx = 50 + rnd.nextInt(Math.max(1, width - 100));
                int topY = findSurface(cx) + 3;
                int depth = 40 + rnd.nextInt(60);
                int r = 2 + rnd.nextInt(2);
                for (int y = topY; y < topY + depth; y++) for (int dx = -r; dx <= r; dx++)
                    if (inBounds(cx + dx, y)) tiles[cx + dx][y] = AIR;
            }

            // ===== 7.1. ВОДА В ПЕЩЕРАХ =====
            if (liquid == null) liquid = new byte[width][height];
            for (int i = 0; i < 60; i++) {
                int cx = 20 + rnd.nextInt(Math.max(1, width - 40));
                int cy = (int) (height * 0.5 + rnd.nextDouble() * height * 0.3);
                for (int dx = -5; dx <= 5; dx++) for (int dy = -3; dy <= 3; dy++) {
                    int x = cx + dx, y = cy + dy;
                    if (inBounds(x, y) && tiles[x][y] == AIR && getLiquid(x, y) == 0) setLiquid(x, y, 7);
                }
            }

            // ===== 7.2. ЗАЛИВКА РЕК =====
            for (int[] rc : riverCenters) {
                int centerX = rc[0];
                int halfW = rc[1];
                int waterLevel = rc[2];
                for (int x = Math.max(0, centerX - halfW * 4); x < Math.min(width, centerX + halfW * 4); x++) {
                    int top = findSurface(x);
                    if (top <= waterLevel) continue;
                    if (top - waterLevel > 6) continue;
                    for (int y = waterLevel; y < top; y++) {
                        if (inBounds(x, y) && tiles[x][y] == AIR) {
                            setLiquid(x, y, 7);
                        }
                    }
                }
            }

            // ===== 7.3. ОЗЁРА =====
            for (int l = 0; l < 3 + rnd.nextInt(4); l++) {
                int lx = 100 + rnd.nextInt(Math.max(1, width - 200));
                int ly = (int) surface[lx] + 2;
                int radius = 6 + rnd.nextInt(10);
                for (int dx = -radius; dx <= radius; dx++) {
                    int depth = (int) (radius * Math.sqrt(Math.max(0, 1 - (dx*dx)/(double)(radius*radius))));
                    for (int dy = 0; dy < depth; dy++) {
                        int x = lx + dx, y = ly + dy;
                        if (inBounds(x, y) && tiles[x][y] != STONE) {
                            tiles[x][y] = AIR;
                            background[x][y] = BG_DIRT;
                            if (dy < depth - 1) setLiquid(x, y, 7);
                        }
                    }
                }
            }

            // ===== 8. РУДЫ =====
            this.surfaceMap = surface;
            generateOreVeins(COAL, 12, rnd);
            generateOreVeins(IRON, 8, rnd);
            generateOreVeins(GOLD, 5, rnd);
            generateOreVeins(DIAMOND, 3, rnd);
            generateOreVeins(COPPER_ORE, 10, rnd);
            generateOreVeins(EMERALD, 2, rnd);

            // ===== 9. РАСТИТЕЛЬНОСТЬ =====
            for (int x = 4; x < width - 4; x++) {
                int top = (int) surface[x];
                if (!inBounds(x, top)) continue;
                int ground = tiles[x][top];
                if (biome[x] == BIOME_FOREST && ground == GRASS && rnd.nextDouble() < dp.treeDensity) {
                    boolean nearTree = false;
                    for (int dx = -2; dx <= 2 && !nearTree; dx++) {
                        if (x + dx < 0 || x + dx >= width) continue;
                        for (int dy = 1; dy <= 8; dy++) {
                            if (inBounds(x + dx, top - dy) && tiles[x + dx][top - dy] == WOOD) { nearTree = true; break; }
                        }
                    }
                    if (!nearTree) buildTree(x, top, rnd.nextInt(2), rnd);
                } else if (biome[x] == BIOME_JUNGLE && ground == GRASS && rnd.nextDouble() < 0.15) {
                    buildTree(x, top, 3, rnd);
                    for (int i = 1; i < 3 + rnd.nextInt(4); i++) if (inBounds(x, top + i) && tiles[x][top + i] == AIR) tiles[x][top + i] = LEAVES;
                } else if (biome[x] == BIOME_SNOW && ground == SNOW && rnd.nextDouble() < 0.07) {
                    buildTree(x, top, 1, rnd);
                } else if (biome[x] == BIOME_CORRUPTION && ground == DIRT && rnd.nextDouble() < 0.05) {
                    int h = 4 + rnd.nextInt(3);
                    for (int i = 1; i <= h; i++) if (inBounds(x, top - i)) tiles[x][top - i] = WOOD;
                }
                if (ground == GRASS && rnd.nextDouble() < 0.02) {
                    if (inBounds(x, top - 1) && tiles[x][top - 1] == AIR) tiles[x][top - 1] = WHEAT;
                }
            }

            // ===== 10. КАКТУСЫ В ПУСТЫНЕ =====
            for (int x = 4; x < width - 4; x++) {
                int top = (int) surface[x];
                if (!inBounds(x, top)) continue;
                if (tiles[x][top] != SAND) continue;
                if (rnd.nextDouble() < 0.04) {
                    int h = 1 + rnd.nextInt(2);
                    for (int i = 1; i <= h; i++) {
                        if (inBounds(x, top - i) && tiles[x][top - i] == AIR) tiles[x][top - i] = WOOD;
                    }
                }
            }

            // ===== 11. ФОН ПЕЩЕР =====
            for (int x = 0; x < width; x++) {
                int top = (int) surface[x];
                for (int y = top; y < height; y++) {
                    if (tiles[x][y] == AIR) background[x][y] = (y < top + 6) ? BG_DIRT : BG_STONE;
                }
            }

            // ===== 12. СТРУКТУРЫ =====
            for (int v = 0; v < dp.villageCount; v++) {
                int vx = 80 + rnd.nextInt(Math.max(1, width - 160));
                int vy = (int) surface[vx];
                if (vy < 20 || vy > height - 30) continue;
                buildVillage(vx, vy, rnd, rnd.nextInt(3));
            }
            for (int m = 0; m < dp.mineCount; m++) {
                buildMine(60 + rnd.nextInt(Math.max(1, width - 120)), (int) (height * 0.55 + rnd.nextDouble() * 0.3), rnd);
            }
            for (int t = 0; t < dp.templeCount; t++) {
                buildTemple(100 + rnd.nextInt(Math.max(1, width - 200)), (int) (height * 0.65 + rnd.nextDouble() * 0.25), rnd);
            }
            for (int r = 0; r < dp.ruinCount; r++) {
                int rx = 60 + rnd.nextInt(Math.max(1, width - 120));
                int ry = (int) surface[rx];
                if (ry < 20 || ry > height - 30) continue;
                buildRuins(rx, ry, rnd);
            }

            // ===== 12.1. ДАНЖИ =====
            int dungeonCount = 3 + rnd.nextInt(4);
            java.util.List<DungeonRegistry.DungeonType> allTypes = new java.util.ArrayList<>(DungeonRegistry.types.values());
            for (int d = 0; d < dungeonCount; d++) {
                DungeonRegistry.DungeonType type = allTypes.get(rnd.nextInt(allTypes.size()));
                int dx = 150 + rnd.nextInt(Math.max(1, width - 300));
                boolean aboveGround = type.canBeAboveGround && rnd.nextBoolean();
                int dy;
                if (aboveGround) {
                    dy = findSurface(dx) - 8 - rnd.nextInt(6);  // над землёй
                } else {
                    dy = findSurface(dx) + type.minDepth + rnd.nextInt(type.maxDepth - type.minDepth + 1);
                }
                if (dy < 10 || dy > height - 30) continue;
                buildDungeon(dx, dy, rnd, type);
            }

            // ===== 13. ФИНАЛЬНАЯ КАРТА =====
            this.surfaceMap = surface;
            this.biomeMap = biome;
            this.needsLightUpdate = true;
        }
        public void ensureRuntimeState() {
            if (liquid == null || liquid.length != width || liquid[0].length != height)
                liquid = new byte[width][height];
            if (lightMap == null || lightMap.length != width || lightMap[0].length != height)
                lightMap = new byte[width][height];
            if (surfaceMap == null || surfaceMap.length != width) {
                surfaceMap = new double[width];
                for (int x = 0; x < width; x++) surfaceMap[x] = findSurface(x);
            }
            if (biomeMap == null || biomeMap.length != width) {
                biomeMap = new int[width];
            }
            needsLightUpdate = true;
            ensureActiveRegions();
        }

        private void generateOreVeins(int oreBlock, int numVeins, Random rnd) {
            for (int i = 0; i < numVeins * 10; i++) {
                int cx = 5 + rnd.nextInt(Math.max(1, width - 10));
                int cy = 20 + rnd.nextInt(Math.max(1, height - 30));
                if (oreBlock == DIAMOND && cy < height * 0.75) continue;
                if (oreBlock == GOLD && cy < height * 0.6) continue;
                if (oreBlock == IRON && cy < height * 0.4) continue;
                if (oreBlock == COPPER_ORE && cy < height * 0.25) continue;   // медь ближе к поверхности
                if (oreBlock == EMERALD && cy < height * 0.7) continue;        // изумруды глубоко
                int veinSize = 4 + rnd.nextInt(8);
                for (int k = 0; k < veinSize; k++) {
                    int x = cx + rnd.nextInt(5) - 2;
                    int y = cy + rnd.nextInt(5) - 2;
                    if (inBounds(x, y) && tiles[x][y] == STONE) tiles[x][y] = oreBlock;
                }
            }
        }

        private void carveEllipse(int cx, int cy, int rx, int ry) {
            for (int dx = -rx; dx <= rx; dx++) for (int dy = -ry; dy <= ry; dy++) {
                if ((dx * dx) / (double) (rx * rx) + (dy * dy) / (double) (ry * ry) > 1.0) continue;
                int x = cx + dx, y = cy + dy;
                if (!inBounds(x, y)) continue;
                int b = tiles[x][y];
                if (b == STONE || b == DIRT || b == GRASS || b == SAND || b == SNOW || b == ICE || b == COAL || b == IRON || b == GOLD || b == DIAMOND) tiles[x][y] = AIR;
            }
        }

        private void carveWorm(int cx, int cy, int length, int radius, Random rnd) {
            double angle = rnd.nextDouble() * Math.PI * 2;
            for (int step = 0; step < length; step++) {
                angle += (rnd.nextDouble() - 0.5) * 0.5;
                cx += (int) (Math.cos(angle) * 1.5);
                cy += (int) (Math.sin(angle) * 1.5);
                int r = radius - step * radius / (length + 1) / 4;
                if (r < 1) r = 1;
                for (int dx = -r; dx <= r; dx++) for (int dy = -r; dy <= r; dy++) {
                    if (dx * dx + dy * dy > r * r) continue;
                    int tx = cx + dx, ty = cy + dy;
                    if (!inBounds(tx, ty)) continue;
                    int b = tiles[tx][ty];
                    if (b == STONE || b == DIRT || b == GRASS || b == SAND || b == SNOW || b == ICE || b == COAL || b == IRON || b == GOLD || b == DIAMOND) tiles[tx][ty] = AIR;
                }
            }
        }

        private void buildTree(int x, int groundY, int type, Random rnd) {
            if (!inBounds(x, groundY)) return;
            int groundBlock = tiles[x][groundY];
            if (groundBlock != GRASS && groundBlock != DIRT) return;
            if (!inBounds(x, groundY - 1)) return;
            if (tiles[x][groundY - 1] != AIR) return;

            int h, crownRadius;
            switch (type) {
                case 0: h = 5 + rnd.nextInt(3); crownRadius = 3; break;
                case 1: h = 8 + rnd.nextInt(4); crownRadius = 2; break;
                case 2: h = 4 + rnd.nextInt(3); crownRadius = 2; break;
                case 3: h = 7 + rnd.nextInt(4); crownRadius = 4; break;
                default: h = 5; crownRadius = 3;
            }

            for (int i = 1; i <= h; i++) {
                if (!inBounds(x, groundY - i)) return;
                int b = tiles[x][groundY - i];
                if (b != AIR && b != LEAVES && b != WHEAT) return;
            }

            for (int i = 1; i <= h; i++) tiles[x][groundY - i] = WOOD;

            int crownY = groundY - h;
            switch (type) {
                case 1: {
                    for (int layer = 0; layer < 4; layer++) {
                        int r = 3 - layer;
                        for (int dx = -r; dx <= r; dx++) for (int dy = 0; dy < 2; dy++) {
                            int tx = x + dx, ty = crownY + layer * 2 + dy;
                            if (inBounds(tx, ty) && tiles[tx][ty] == AIR) tiles[tx][ty] = LEAVES;
                        }
                    }
                    break;
                }
                case 2: {
                    for (int dx = -3; dx <= 3; dx++) for (int dy = -1; dy <= 1; dy++) {
                        if (Math.abs(dx) + Math.abs(dy) > 3) continue;
                        int tx = x + dx, ty = crownY + dy;
                        if (inBounds(tx, ty) && tiles[tx][ty] == AIR) tiles[tx][ty] = LEAVES;
                    }
                    break;
                }
                default: {
                    for (int dx = -crownRadius; dx <= crownRadius; dx++)
                        for (int dy = -crownRadius; dy <= crownRadius; dy++) {
                            if (dx * dx + dy * dy > crownRadius * crownRadius) continue;
                            int tx = x + dx, ty = crownY + dy;
                            if (inBounds(tx, ty) && tiles[tx][ty] == AIR) tiles[tx][ty] = LEAVES;
                        }
                }
            }
        }

        private void buildVillage(int cx, int cy, Random rnd, int villageType) {
            int numHouses = 5 + rnd.nextInt(4);
            List<int[]> housePositions = new ArrayList<>();
            int plank, roof;
            switch (villageType) {
                case 1: plank = SANDSTONE; roof = SAND; break;
                case 2: plank = SNOW_PLANK; roof = ICE; break;
                default: plank = PLANK; roof = WOOD; break;
            }
            for (int i = 0; i < numHouses; i++) {
                int hx = cx + (i - numHouses / 2) * 14 + rnd.nextInt(6) - 3;
                if (hx < 10 || hx > width - 10) continue;
                int hy = findSurface(hx);
                if (Math.abs(hy - cy) > 6) hy = cy;
                housePositions.add(new int[]{hx, hy});
            }
            for (int i = 0; i < housePositions.size() - 1; i++) {
                int[] a = housePositions.get(i), b = housePositions.get(i + 1);
                int y = Math.min(a[1], b[1]);
                for (int x = Math.min(a[0], b[0]); x <= Math.max(a[0], b[0]); x++)
                    if (inBounds(x, y)) tiles[x][y] = plank;
            }
            for (int[] pos : housePositions) {
                buildHouse(pos[0], pos[1], rnd, plank, roof);
                villageX.add(pos[0]);
                villageY.add(pos[1] - 1);
            }
        }

        private void buildHouse(int cx, int cy, Random rnd, int plank, int roof) {
            int w = 7 + rnd.nextInt(3), h = 5 + rnd.nextInt(2);
            for (int x = -w / 2 - 1; x <= w / 2 + 1; x++)
                for (int y = 0; y < h + 3; y++) {
                    int tx = cx + x, ty = cy - y;
                    if (inBounds(tx, ty) && y > 0) tiles[tx][ty] = AIR;
                }
            for (int x = -w / 2; x <= w / 2; x++)
                for (int y = 0; y < h; y++) {
                    int tx = cx + x, ty = cy - y;
                    if (!inBounds(tx, ty)) continue;
                    if (y == 0 || y == h - 1 || x == -w / 2 || x == w / 2) tiles[tx][ty] = plank;
                    else if (y == h - 2 && (x == -w / 2 + 1 || x == w / 2 - 1)) tiles[tx][ty] = BG_PLANK;
                    else if (y == 1 && (x == -2 || x == 2)) tiles[tx][ty] = TORCH;
                    else tiles[tx][ty] = AIR;
                }
            // крыша
            for (int x = -w / 2 - 1; x <= w / 2 + 1; x++)
                if (inBounds(cx + x, cy - h)) tiles[cx + x][cy - h] = roof;
            int doorX = cx + (rnd.nextBoolean() ? -w / 2 : w / 2);
            int doorY = cy - 1;
            if (inBounds(doorX, doorY)) {
                tiles[doorX][doorY] = DOOR_CLOSED;
                if (inBounds(doorX, doorY - 1)) tiles[doorX][doorY - 1] = DOOR_CLOSED;
            }
            int chestX = cx + rnd.nextInt(Math.max(1, w - 2)) - (w - 2) / 2;
            if (inBounds(chestX, cy - 1) && tiles[chestX][cy - 1] == AIR) tiles[chestX][cy - 1] = CHEST;
            int tableX = cx + rnd.nextInt(Math.max(1, w - 2)) - (w - 2) / 2;
            if (inBounds(tableX, cy - 1) && tiles[tableX][cy - 1] == AIR) tiles[tableX][cy - 1] = WORKBENCH;
        }       

        private void buildDungeon(int cx, int cy, Random rnd, DungeonRegistry.DungeonType type) {
            int w = 12 + rnd.nextInt(8), h = 8 + rnd.nextInt(4);
            int brick = type.brickBlock;
            int rooms = type.minRooms + rnd.nextInt(type.maxRooms - type.minRooms + 1);

            // ==== ВХОД ====
            int surfaceY = findSurface(cx);
            for (int y = surfaceY; y <= cy - h; y++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int tx = cx + dx;
                    if (inBounds(tx, y) && tiles[tx][y] != AIR) {
                        tiles[tx][y] = AIR;
                        background[tx][y] = BG_STONE;
                    }
                }
            }
            for (int y = surfaceY; y <= cy - h; y += 6) {
                if (inBounds(cx - 2, y)) tiles[cx - 2][y] = TORCH;
                if (inBounds(cx + 2, y)) tiles[cx + 2][y] = TORCH;
            }
            if (inBounds(cx - 3, surfaceY - 1)) tiles[cx - 3][surfaceY - 1] = TORCH;
            if (inBounds(cx + 3, surfaceY - 1)) tiles[cx + 3][surfaceY - 1] = TORCH;

            // ==== ГЛАВНЫЙ ЗАЛ ====
            for (int x = -w/2; x <= w/2; x++)
                for (int y = -h; y <= 0; y++) {
                    int tx = cx + x, ty = cy + y;
                    if (!inBounds(tx, ty)) continue;
                    tiles[tx][ty] = AIR;
                    background[tx][ty] = BG_STONE;
                }
            for (int x = -w/2; x <= w/2; x++)
                for (int y = -h; y <= 0; y++) {
                    int tx = cx + x, ty = cy + y;
                    if (!inBounds(tx, ty)) continue;
                    if (x == -w/2 || x == w/2 || y == -h || y == 0) tiles[tx][ty] = brick;
                }

            // ==== КОМНАТЫ ====
            int placedChests = 0;
            for (int r = 0; r < rooms; r++) {
                int rx = cx + rnd.nextInt(w*2) - w;
                int ry = cy + rnd.nextInt(h*2) - h;
                int rw = 3 + rnd.nextInt(4), rh = 3 + rnd.nextInt(3);
                for (int x = -rw; x <= rw; x++)
                    for (int y = -rh; y <= rh; y++) {
                        int tx = rx + x, ty = ry + y;
                        if (inBounds(tx, ty) && tiles[tx][ty] != brick) {
                            tiles[tx][ty] = AIR;
                            background[tx][ty] = BG_STONE;
                        }
                    }
                // коридор к центру
                for (int x = Math.min(rx, cx); x <= Math.max(rx, cx); x++)
                    if (inBounds(x, cy)) { tiles[x][cy] = AIR; background[x][cy] = BG_STONE; }
                for (int y = Math.min(ry, cy); y <= Math.max(ry, cy); y++)
                    if (inBounds(rx, y)) { tiles[rx][y] = AIR; background[rx][y] = BG_STONE; }

                // сундук в комнате (50%)
                if (rnd.nextDouble() < 0.5 && placedChests < rooms / 2) {
                    int chx = rx + rnd.nextInt(3) - 1;
                    int chy = ry + 1;
                    if (inBounds(chx, chy) && tiles[chx][chy] == AIR) {
                        tiles[chx][chy] = CHEST;
                        WorkBlock wb = new WorkBlock(chx, chy, CHEST, 27);
                        fillLootFromTable(wb, type.id, rnd);
                        workBlocks.add(wb);
                        placedChests++;
                    }
                }
            }

            // ==== ГЛАВНЫЙ СУНДУК ====
            if (inBounds(cx, cy - 1)) {
                tiles[cx][cy - 1] = CHEST;
                WorkBlock wb = new WorkBlock(cx, cy - 1, CHEST, 27);
                fillLootFromTable(wb, type.id, rnd);
                fillLootFromTable(wb, type.id, rnd);
                workBlocks.add(wb);
            }

            // ==== ФАКЕЛЫ ====
            for (int fx = -w/2 + 2; fx <= w/2 - 2; fx += 4)
                if (inBounds(cx + fx, cy - h + 1)) tiles[cx + fx][cy - h + 1] = TORCH;

            // ==== МОБЫ В ДАНЖЕ ====
            for (int m = 0; m < 3 + rnd.nextInt(5); m++) {
                int mx = cx + rnd.nextInt(w) - w / 2;
                int my = cy - rnd.nextInt(h);
                if (inBounds(mx, my) && tiles[mx][my] == AIR) {
                    int mobType = type.mobTypes[rnd.nextInt(type.mobTypes.length)];
                    dungeonMobs.add(new int[]{mx * TILE, my * TILE, mobType});
                }
            }

            // ==== БОСС В КОНЦЕ ====
            if (rnd.nextInt(100) < type.spawnBossChance) {
                int bossType = (type.id.equals("hell")) ? BOSS_HELL
                             : (type.id.equals("jungle")) ? BOSS_SKELETON
                             : BOSS_SLIME;
                dungeonMobs.add(new int[]{cx * TILE, (cy - h / 2) * TILE, bossType});
            }
        }

        public final java.util.List<int[]> dungeonMobs = new java.util.ArrayList<>();

        private void fillLootFromTable(WorkBlock wb, String dungeonType, Random rnd) {
            // сначала общие предметы
            DungeonRegistry.LootTable common = DungeonRegistry.loots.get("common");
            if (common != null) fillFromLootTable(wb, common, rnd);

            // потом специфичные для типа
            DungeonRegistry.LootTable specific = DungeonRegistry.loots.get(dungeonType);
            if (specific != null) fillFromLootTable(wb, specific, rnd);
        }

        private void fillFromLootTable(WorkBlock wb, DungeonRegistry.LootTable table, Random rnd) {
            for (int[] item : table.items) {
                int itemId = item[0], min = item[1], max = item[2], chance = item[3];
                if (rnd.nextInt(100) >= chance) continue;
                int count = min + rnd.nextInt(max - min + 1);
                for (int s = 0; s < wb.slots.length; s++) {
                    if (wb.slots[s] == null) {
                        wb.slots[s] = ItemStack.of(itemId, count);
                        break;
                    }
                }
            }
        }

        private void fillLoot(WorkBlock wb, int type, Random rnd) {
            int slot = 0;
            switch (type) {
                case 0:   // обычный
                    wb.slots[slot++] = ItemStack.of(COIN_GOLD, 10 + rnd.nextInt(30));
                    wb.slots[slot++] = ItemStack.of(IRON_INGOT, 2 + rnd.nextInt(4));
                    wb.slots[slot++] = ItemStack.of(TORCH, 4 + rnd.nextInt(8));
                    if (rnd.nextDouble() < 0.3) wb.slots[slot++] = ItemStack.of(SWORD_IRON, 1);
                    if (rnd.nextDouble() < 0.2) wb.slots[slot++] = ItemStack.of(POTION_HEAL, 1);
                    break;
                case 1:   // снежный
                    wb.slots[slot++] = ItemStack.of(COIN_GOLD, 15 + rnd.nextInt(40));
                    wb.slots[slot++] = ItemStack.of(SNOW_PLANK, 8 + rnd.nextInt(16));
                    wb.slots[slot++] = ItemStack.of(ICE, 4 + rnd.nextInt(8));
                    if (rnd.nextDouble() < 0.4) wb.slots[slot++] = ItemStack.of(DIAMOND_GEM, 1 + rnd.nextInt(2));
                    if (rnd.nextDouble() < 0.3) wb.slots[slot++] = ItemStack.of(POTION_NIGHT, 1);
                    break;
                case 2:   // огненный
                    wb.slots[slot++] = ItemStack.of(COIN_GOLD, 50 + rnd.nextInt(100));
                    wb.slots[slot++] = ItemStack.of(OBSIDIAN, 2 + rnd.nextInt(4));
                    wb.slots[slot++] = ItemStack.of(DEMONITE, 1 + rnd.nextInt(3));
                    if (rnd.nextDouble() < 0.5) wb.slots[slot++] = ItemStack.of(DIAMOND_GEM, 2 + rnd.nextInt(3));
                    if (rnd.nextDouble() < 0.4) wb.slots[slot++] = ItemStack.of(POTION_FIRE, 1);
                    if (rnd.nextDouble() < 0.2) wb.slots[slot++] = ItemStack.of(SWORD_DIAMOND, 1);
                    break;
            }
        }

        private void buildMine(int cx, int cy, Random rnd) {
            int numTunnels = 3 + rnd.nextInt(3);
            int dir = rnd.nextBoolean() ? 1 : -1;
            for (int t = 0; t < numTunnels; t++) {
                int startX = cx + rnd.nextInt(40) - 20;
                int startY = cy + rnd.nextInt(30) - 15;
                int length = 30 + rnd.nextInt(50);
                for (int i = 0; i < length; i++) {
                    int x = startX + i * dir;
                    if (!inBounds(x, startY)) break;
                    for (int dy = 0; dy < 3; dy++) if (inBounds(x, startY - dy)) tiles[x][startY - dy] = AIR;
                    if (i % 8 == 0 && inBounds(x, startY - 2)) {
                        tiles[x][startY - 2] = WOOD; tiles[x][startY - 1] = WOOD; tiles[x][startY] = WOOD; tiles[x][startY + 1] = PLANK;
                    }
                }
                int chestX = startX + (length / 2) * dir;
                if (inBounds(chestX, startY)) {
                    tiles[chestX][startY] = CHEST;
                    WorkBlock wb = new WorkBlock(chestX, startY, CHEST, 27);
                    wb.slots[0] = ItemStack.of(COIN_GOLD, 2 + rnd.nextInt(8));
                    wb.slots[1] = ItemStack.of(IRON_INGOT, 1 + rnd.nextInt(4));
                    if (rnd.nextDouble() < 0.4) wb.slots[2] = ItemStack.of(GOLD_INGOT, 1 + rnd.nextInt(2));
                    if (rnd.nextDouble() < 0.15) wb.slots[3] = ItemStack.of(DIAMOND_GEM, 1);
                    workBlocks.add(wb);
                }
            }
        }

        private void buildTemple(int cx, int cy, Random rnd) {
            int w = 20 + rnd.nextInt(10), h = 12 + rnd.nextInt(6);
            for (int x = -w / 2; x <= w / 2; x++) for (int y = -h; y <= 0; y++) {
                int tx = cx + x, ty = cy + y;
                if (inBounds(tx, ty)) tiles[tx][ty] = AIR;
            }
            for (int x = -w / 2; x <= w / 2; x++) for (int y = -h; y <= 0; y++) {
                int tx = cx + x, ty = cy + y;
                if (!inBounds(tx, ty)) continue;
                boolean edge = (x == -w / 2 || x == w / 2 || y == -h || y == 0);
                if (edge) tiles[tx][ty] = PLANK;
                else background[tx][ty] = BG_PLANK;
            }
            for (int col = -w / 4; col <= w / 4; col += w / 4) {
                if (col == 0) continue;
                for (int y = -h + 1; y < 0; y++) if (inBounds(cx + col, cy + y)) tiles[cx + col][cy + y] = STONE;
            }
            if (inBounds(cx, cy - 1)) tiles[cx][cy - 1] = GOLD_INGOT;
            int chestX = cx + w / 2 - 3, chestY = cy - 1;
            if (inBounds(chestX, chestY)) {
                tiles[chestX][chestY] = CHEST;
                WorkBlock wb = new WorkBlock(chestX, chestY, CHEST, 27);
                wb.slots[0] = ItemStack.of(DIAMOND_GEM, 1 + rnd.nextInt(2));
                wb.slots[1] = ItemStack.of(GOLD_INGOT, 3 + rnd.nextInt(5));
                wb.slots[2] = ItemStack.of(COIN_GOLD, 10 + rnd.nextInt(20));
                workBlocks.add(wb);
            }
            for (int fx = -w / 2 + 2; fx <= w / 2 - 2; fx += 6) if (inBounds(cx + fx, cy - h + 1)) tiles[cx + fx][cy - h + 1] = TORCH;
        }

        private void buildRuins(int cx, int cy, Random rnd) {
            int w = 6 + rnd.nextInt(6), h = 3 + rnd.nextInt(3);
            for (int x = -w / 2; x <= w / 2; x++) for (int y = 0; y < h; y++) {
                int tx = cx + x, ty = cy - y;
                if (!inBounds(tx, ty)) continue;
                boolean isWall = (x == -w / 2 || x == w / 2 || y == h - 1);
                if (isWall && rnd.nextDouble() < 0.7) tiles[tx][ty] = PLANK;
                else if (isWall) tiles[tx][ty] = AIR;
            }
            if (inBounds(cx, cy - 1) && tiles[cx][cy - 1] == AIR) {
                tiles[cx][cy - 1] = CHEST;
                WorkBlock wb = new WorkBlock(cx, cy - 1, CHEST, 27);
                wb.slots[0] = ItemStack.of(COIN_GOLD, 1 + rnd.nextInt(5));
                wb.slots[1] = ItemStack.of(TORCH, 4 + rnd.nextInt(8));
                workBlocks.add(wb);
            }
        }

        public int getLiquid(int x, int y) {
            if (!inBounds(x, y)) return 0;
            if (liquid == null) liquid = new byte[width][height];
            return liquid[x][y] & 0xFF;
        }

        public void setLiquid(int x, int y, int level) {
            if (liquid == null) liquid = new byte[width][height];
            if (inBounds(x, y)) {
                liquid[x][y] = (byte) level;
                markActive(x, y);
            }
        }

        public void tickLiquids() {
            if (liquid == null) liquid = new byte[width][height];
            for (int y = height - 2; y >= 0; y--) for (int x = 0; x < width; x++) {
                int lvl = getLiquid(x, y);
                if (lvl == 0) continue;
                boolean isLava = lvl >= 8;
                int maxLevel = isLava ? 8 : 7;
                int currentLevel = lvl;
                if (y + 1 < height && !isSolid(x, y + 1) && getLiquid(x, y + 1) < maxLevel) {
                    int space = maxLevel - getLiquid(x, y + 1);
                    int move = Math.min(currentLevel, space);
                    setLiquid(x, y + 1, getLiquid(x, y + 1) + move);
                    currentLevel -= move;
                    setLiquid(x, y, currentLevel <= 0 ? 0 : currentLevel);
                    if (currentLevel <= 0) continue;
                }
                if (currentLevel > 0) {
                    for (int dir = -1; dir <= 1; dir += 2) {
                        int nx = x + dir;
                        if (nx < 0 || nx >= width) continue;
                        if (isSolid(nx, y)) continue;
                        int nLvl = getLiquid(nx, y);
                        if (nLvl < maxLevel && currentLevel > 0) { int move = Math.min(1, currentLevel); setLiquid(nx, y, nLvl + move); currentLevel -= move; }
                    }
                    setLiquid(x, y, currentLevel <= 0 ? 0 : currentLevel);
                }
                if (isLava) {
                    for (int dir = -1; dir <= 1; dir += 2) {
                        int nx = x + dir;
                        if (inBounds(nx, y) && getLiquid(nx, y) > 0 && getLiquid(nx, y) < 8) { setBlock(x, y, OBSIDIAN); setLiquid(x, y, 0); setLiquid(nx, y, 0); }
                    }
                    if (inBounds(x, y - 1) && getLiquid(x, y - 1) > 0 && getLiquid(x, y - 1) < 8) { setBlock(x, y, OBSIDIAN); setLiquid(x, y, 0); setLiquid(x, y - 1, 0); }
                }
            }
        }

        public void tick() {
            ensureActiveRegions();
            // песок — только в активных регионах
            for (long rk : new ArrayList<>(activeRegions)) {
                int rx = (int) (rk >> 32);
                int ry = (int) rk;
                int x0 = Math.max(0, rx * REGION);
                int y0 = Math.max(0, ry * REGION);
                int x1 = Math.min(width,  (rx * REGION) + REGION);
                int y1 = Math.min(height, (ry * REGION) + REGION);
                if (x0 >= x1 || y0 >= y1) continue;
                for (int x = x0; x < x1; x++)
                    for (int y = y1 - 2; y >= y0; y--)
                        if (tiles[x][y] == SAND && y + 1 < height && tiles[x][y + 1] == AIR) {
                            tiles[x][y + 1] = SAND; tiles[x][y] = AIR;
                            markActive(x, y); markActive(x, y + 1);
                        }
            }
            // жидкости — только в активных регионах
            tickLiquidsActive();
            if (needsLightUpdate || lightMap == null) {
                recalculateLight();
                needsLightUpdate = false;
            }
            ensureActiveRegions();
            activeRegionAge++;
            if (activeRegionAge > 40) { activeRegions.clear(); activeRegionAge = 0; }
        }

        private void tickLiquidsActive() {
            ensureRuntimeState();
            if (liquid == null) liquid = new byte[width][height];
            for (long rk : new ArrayList<>(activeRegions)) {
                int rx = (int) (rk >> 32);
                int ry = (int) rk;
                int x0 = Math.max(0, rx * REGION);
                int y0 = Math.max(0, ry * REGION);
                int x1 = Math.min(width,  (rx * REGION) + REGION);
                int y1 = Math.min(height, (ry * REGION) + REGION);
                if (x0 >= x1 || y0 >= y1) continue;
                for (int y = y1 - 1; y >= y0; y--)
                    for (int x = x0; x < x1; x++)
                        tickLiquidCell(x, y);
            }
        }
        private void tickLiquidCell(int x, int y) {
            int lvl = getLiquid(x, y);
            if (lvl == 0) return;
            boolean isLava = lvl >= 8;
            int maxLevel = isLava ? 8 : 7;
            int currentLevel = lvl;

            // 1) вниз
            if (y + 1 < height && !isSolid(x, y + 1)) {
                int below = getLiquid(x, y + 1);
                if (below < maxLevel) {
                    int move = Math.min(currentLevel, maxLevel - below);
                    setLiquid(x, y + 1, below + move);
                    currentLevel -= move;
                    setLiquid(x, y, currentLevel);
                    markActive(x, y + 1);
                    if (currentLevel == 0) return;
                }
            }

            // 2) в стороны (поровну, чтобы не «горбиком»)
            if (currentLevel > 0) {
                int[] dirs = {-1, 1};
                // сколько может уйти в каждую сторону
                int totalSpace = 0;
                int[] spaces = new int[2];
                for (int i = 0; i < 2; i++) {
                    int nx = x + dirs[i];
                    if (nx < 0 || nx >= width) continue;
                    if (isSolid(nx, y)) continue;
                    int nLvl = getLiquid(nx, y);
                    int space = maxLevel - nLvl;
                    if (space > 0) { spaces[i] = space; totalSpace += space; }
                }
                if (totalSpace > 0) {
                    // пытаемся выровнять уровни
                    int target = currentLevel;
                    for (int i = 0; i < 2; i++) {
                        int nx = x + dirs[i];
                        if (nx < 0 || nx >= width) continue;
                        if (isSolid(nx, y)) continue;
                        int nLvl = getLiquid(nx, y);
                        if (nLvl < target) {
                            int need = Math.min(target - nLvl, currentLevel);
                            if (need > 0) {
                                setLiquid(nx, y, nLvl + need);
                                currentLevel -= need;
                                markActive(nx, y);
                            }
                        }
                    }
                    setLiquid(x, y, currentLevel);
                }
            }

            // 3) лава + вода = обсидиан
            if (isLava) {
                for (int dir = -1; dir <= 1; dir += 2) {
                    int nx = x + dir;
                    if (inBounds(nx, y) && getLiquid(nx, y) > 0 && getLiquid(nx, y) < 8) {
                        setBlock(x, y, OBSIDIAN);
                        setLiquid(x, y, 0);
                        setLiquid(nx, y, 0);
                    }
                }
                if (inBounds(x, y - 1) && getLiquid(x, y - 1) > 0 && getLiquid(x, y - 1) < 8) {
                    setBlock(x, y, OBSIDIAN);
                    setLiquid(x, y, 0);
                    setLiquid(x, y - 1, 0);
                }
            }
        }

        public void recalculateLight() {
            if (lightMap == null || lightMap.length != width) lightMap = new byte[width][height];
            for (int x = 0; x < width; x++) {
                if (lightMap[x] == null || lightMap[x].length != height) lightMap[x] = new byte[height];
                Arrays.fill(lightMap[x], (byte) 0);
            }

            // Небесный свет
            for (int x = 0; x < width; x++) {
                int top = findSurface(x);
                for (int y = 0; y < top; y++) lightMap[x][y] = 15;  // небо
            }

            // Источники света
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    int b = tiles[x][y];
                    int light = 0;
                    if (b == TORCH) light = 14;
                    else if (b == LANTERN) light = 13;
                    else if (b == LAVA) light = 12;
                    else if (b == FURNACE) light = 8;
                    else if (b == HELLSTONE) light = 6;
                    if (light > 0) lightMap[x][y] = (byte) light;
                }
            }

            // Распространение BFS
            for (int pass = 0; pass < 3; pass++) {
                for (int x = 0; x < width; x++) {
                    for (int y = 0; y < height; y++) {
                        int cur = lightMap[x][y] & 0xFF;
                        if (cur <= 1) continue;
                        int newLight = cur - 1;
                        if (x > 0 && (lightMap[x - 1][y] & 0xFF) < newLight) lightMap[x - 1][y] = (byte) newLight;
                        if (x < width - 1 && (lightMap[x + 1][y] & 0xFF) < newLight) lightMap[x + 1][y] = (byte) newLight;
                        if (y > 0 && (lightMap[x][y - 1] & 0xFF) < newLight) lightMap[x][y - 1] = (byte) newLight;
                        if (y < height - 1 && (lightMap[x][y + 1] & 0xFF) < newLight) lightMap[x][y + 1] = (byte) newLight;
                    }
                }
            }
        }

        public int getLight(int x, int y) {
            if (!inBounds(x, y)) return 0;
            if (lightMap == null) return 15;
            return lightMap[x][y] & 0xFF;
        }

        public int findSurface(int x) {
            if (x < 0 || x >= width) return height / 3;
            for (int y = 0; y < height; y++) if (tiles[x][y] != AIR) return y;
            return height / 3;
        }

        public boolean inBounds(int x, int y) { return x >= 0 && y >= 0 && x < width && y < height; }
        public int getBlock(int x, int y) { if (!inBounds(x, y)) return STONE; return tiles[x][y]; }
        public void setBlock(int x, int y, int b) {
            if (inBounds(x, y)) {
                tiles[x][y] = b;
                needsLightUpdate = true;
                markActive(x, y);
            }
        }
        public int getBackground(int x, int y) { if (!inBounds(x, y)) return AIR; return background[x][y]; }
        public void setBackground(int x, int y, int b) {
            if (inBounds(x, y)) {
                background[x][y] = b;
                markActive(x, y);
            }
        }

        public boolean isSolid(int x, int y) {
            int b = getBlock(x, y);
            if (b == AIR || b == TORCH || b == DOOR_OPEN) return false;
            if (b == WATER || b == LAVA) return false;
            if (b == WHEAT) return false;
            if (b >= BG_STONE && b <= BG_PLANK) return false;
            return true;
        }

        public int getWidth() { return width; }
        public int getHeight() { return height; }

        public static String blockName(int b) {
            String key = "ui.item." + switch (b) {
                case DIRT -> "dirt"; case STONE -> "stone"; case GRASS -> "grass";
                case SAND -> "sand"; case WOOD -> "wood"; case LEAVES -> "leaves";
                case COAL -> "coal"; case IRON -> "iron"; case GOLD -> "gold";
                case DIAMOND -> "diamond"; case IRON_INGOT -> "iron_ingot";
                case GOLD_INGOT -> "gold_ingot"; case DIAMOND_GEM -> "diamond_gem";
                case SWORD_WOOD -> "sword_wood"; case SWORD_STONE -> "sword_stone";
                case SWORD_IRON -> "sword_iron"; case SWORD_DIAMOND -> "sword_diamond";
                default -> null;
            };
            if (key != null) {
                String localized = Lang.t(key);
                if (!localized.equals(key)) return localized;
            }
            switch (b) {
                case DIRT: return "Грязь";
                case STONE: return "Камень";
                case GRASS: return "Трава";
                case SAND: return "Песок";
                case WOOD: return "Дерево";
                case LEAVES: return "Листва";
                case COAL: return "Угольная руда";
                case IRON: return "Железная руда";
                case GOLD: return "Золотая руда";
                case DIAMOND: return "Алмазная руда";
                case CHEST: return "Сундук";
                case FURNACE: return "Печь";
                case WORKBENCH: return "Верстак";
                case TORCH: return "Факел";
                case IRON_INGOT: return "Железный слиток";
                case GOLD_INGOT: return "Золотой слиток";
                case DIAMOND_GEM: return "Алмаз";
                case COAL_ITEM: return "Уголь";
                case PLANK: return "Доски";
                case DOOR: return "Дверь";
                case COIN_GOLD: return "Золотая монета";
                case SNOW: return "Снег";
                case ICE: return "Лёд";
                case SWORD_WOOD: return "Деревянный меч";
                case SWORD_STONE: return "Каменный меч";
                case SWORD_IRON: return "Железный меч";
                case SWORD_DIAMOND: return "Алмазный меч";
                case PICK_WOOD: return "Деревянная кирка";
                case PICK_STONE: return "Каменная кирка";
                case PICK_IRON: return "Железная кирка";
                case PICK_DIAMOND: return "Алмазная кирка";
                case AXE_WOOD: return "Деревянный топор";
                case AXE_STONE: return "Каменный топор";
                case AXE_IRON: return "Железный топор";
                case AXE_DIAMOND: return "Алмазный топор";
                case DOOR_CLOSED: return "Дверь (закрыта)";
                case DOOR_OPEN: return "Дверь (открыта)";
                case BG_STONE: return "Каменная стена";
                case BG_DIRT: return "Земляная стена";
                case BG_WOOD: return "Деревянная стена";
                case BG_PLANK: return "Дощатая стена";
                case CRAFT_TABLE: return "Верстак";
                case BOOKSHELF: return "Книжная полка";
                case GLASS: return "Стекло";
                case LANTERN: return "Фонарь";
                case LADDER: return "Лестница";
                case BED: return "Кровать";
                case SIGN: return "Табличка";
                case WATER: return "Вода";
                case LAVA: return "Лава";
                case BUCKET_EMPTY: return "Ведро";
                case BUCKET_WATER: return "Ведро с водой";
                case BUCKET_LAVA: return "Ведро с лавой";
                case WHEAT: return "Пшеница (росток)";
                case WHEAT_ITEM: return "Пшеница";
                case BREAD: return "Хлеб";
                case APPLE: return "Яблоко";
                case MEAT_RAW: return "Сырое мясо";
                case MEAT_COOKED: return "Жареное мясо";
                case MUSHROOM: return "Гриб";
                case MUSHROOM_SOUP: return "Грибной суп";
                case GOLDEN_APPLE: return "Золотое яблоко";
                case CARROT: return "Морковь";
                case POTION_HEAL: return "Зелье лечения";
                case POTION_STRENGTH: return "Зелье силы";
                case POTION_SPEED: return "Зелье скорости";
                case POTION_NIGHT: return "Зелье ночного зрения";
                case POTION_REGEN: return "Зелье регенерации";
                case POTION_FIRE: return "Зелье огнестойкости";
                case BREWING_STAND: return "Зельеварка";
                case ALEMBIC: return "Аламбик";
                case FLASK: return "Колба";
                case HELLSTONE: return "Адский камень";
                case ASH: return "Пепел";
                case OBSIDIAN: return "Обсидиан";
                case DEMON_ALTAR: return "Демонический алтарь";
                case DEMONITE: return "Демонит";
                case HELL_PORTAL: return "Адский портал";
                case BOSS_SUMMON_SLIME: return "Призыв: Король Слизней";
                case BOSS_SUMMON_EYE: return "Призыв: Глаз Ктулху";
                case BOSS_SUMMON_SKELETON: return "Призыв: Скелетрон";
                case BOSS_SUMMON_HELL: return "Призыв: Король Ада";
                case HELL_CROWN: return "Адская корона";
                case WOOL_ITEM: return "Шерсть";
                case COPPER_ORE: return "Медная руда";
                case COPPER_INGOT: return "Медный слиток";
                case STICK: return "Палка";
                case CLOCK: return "Часы";
                case BARREL: return "Бочка";
                case CAULDRON: return "Котёл";
                case EMERALD: return "Изумрудная руда";
                case EMERALD_GEM: return "Изумруд";
                case SANDSTONE: return "Песчаник";
                case SNOW_PLANK: return "Снежные доски";
                case PICK_COPPER: return "Медная кирка";
                case AXE_COPPER: return "Медный топор";
                case SWORD_COPPER: return "Медный меч";
                case LEATHER_HELMET: return "Кожаный шлем";
                case LEATHER_CHEST: return "Кожаная куртка";
                case LEATHER_LEGS: return "Кожаные штаны";
                case LEATHER_BOOTS: return "Кожаные ботинки";
                case GOLD_HELMET: return "Золотой шлем";
                case GOLD_CHEST: return "Золотая кираса";
                case GOLD_LEGS: return "Золотые поножи";
                case GOLD_BOOTS: return "Золотые ботинки";
                case COPPER_HELMET: return "Медный шлем";
                case COPPER_CHEST: return "Медная кираса";
                case COPPER_LEGS: return "Медные поножи";
                case COPPER_BOOTS: return "Медные ботинки";
                case IRON_HELMET: return "Железный шлем";
                case IRON_CHEST: return "Железная кираса";
                case IRON_LEGS: return "Железные поножи";
                case IRON_BOOTS: return "Железные ботинки";
                case DIAMOND_HELMET: return "Алмазный шлем";
                case DIAMOND_CHEST: return "Алмазная кираса";
                case DIAMOND_LEGS: return "Алмазные поножи";
                case DIAMOND_BOOTS: return "Алмазные ботинки";
                case STONE_FURNACE: return "Печка";
                case DUNGEON_BRICK: return "Кирпич данжа";
                case DUNGEON_BRICK_ICE: return "Ледяной кирпич данжа";
                case DUNGEON_BRICK_HELL: return "Адский кирпич данжа";
                case DUNGEON_BRICK_JUNGLE: return "Джунглевый кирпич данжа";
                case DUNGEON_BRICK_DESERT: return "Пустынный кирпич данжа";
                default: return "Воздух";
            }
        }
    }

    // ==================== WORKBLOCK ====================
    static class WorkBlock implements Serializable {
        private static final long serialVersionUID = 8L;
        public static final int COOK_TIME = 180;
        int x, y, type;
        ItemStack[] slots;
        int cookTime = 0;
        int currentRecipe = -1;
        WorkBlock(int x, int y, int type, int size) { this.x = x; this.y = y; this.type = type; this.slots = new ItemStack[size]; }
        int getResultCount() { return slots.length > 8 && slots[8] != null ? slots[8].count : 0; }
        void tickFurnace() {
            if (type != World.FURNACE || slots.length < 9) return;
            ItemStack ore = slots[0];
            ItemStack fuel = slots[1] != null ? slots[1] : slots[2];
            ItemStack result = slots[8];
            int recipe = (ore != null) ? getRecipe(ore.id) : -1;
            if (cookTime > 0 && (recipe == -1 || recipe != currentRecipe)) { cookTime = 0; currentRecipe = -1; }
            if (cookTime > 0) {
                cookTime--;
                if (cookTime <= 0) {
                    if (ore != null && recipe != -1) {
                        if (result == null) slots[8] = ItemStack.of(recipe, 1);
                        else if (result.id == recipe && result.count < 999) result.count++;
                        ore.count--;
                        if (ore.count <= 0) slots[0] = null;
                    }
                    cookTime = 0; currentRecipe = -1;
                }
                return;
            }
            if (ore == null || recipe == -1) return;
            if (result != null && (result.id != recipe || result.count >= 999)) return;
            if (fuel == null || !isFuel(fuel.id)) return;
            fuel.count--;
            if (fuel.count <= 0) { if (slots[1] == fuel) slots[1] = null; else slots[2] = null; }
            cookTime = COOK_TIME;
            currentRecipe = recipe;
        }
        private void writeObject(ObjectOutputStream out) throws IOException {
            out.defaultWriteObject();
        }
        private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
            in.defaultReadObject();
            if (slots == null) slots = new ItemStack[type == World.CHEST ? 27 : 9];
        }
        static int getRecipe(int oreId) {
            switch (oreId) {
                case World.IRON: return World.IRON_INGOT;
                case World.GOLD: return World.GOLD_INGOT;
                case World.DIAMOND: return World.DIAMOND_GEM;
                case World.COAL: return World.COAL_ITEM;
                case World.SAND: return World.STONE;
                case World.COPPER_ORE: return World.COPPER_INGOT;
                case World.EMERALD:    return World.EMERALD_GEM;
                default: return -1;
            }
        }
        static boolean isFuel(int id) { return id == World.COAL || id == World.COAL_ITEM || id == World.WOOD || id == World.LEAVES || id == World.PLANK; }
    }

    // ==================== PLAYER ====================
    static class Player {
        public static final int W = 24;
        public static final int H = 34;
        public double x, y, vx, vy;
        public double cameraX, cameraY;
        public double hp = 100, maxHp = 100;
        public double hunger = 100, maxHunger = 100;
        public int hungerTimer = 0;
        public int hurtCooldown = 0;
        public int animTick = 0;
        public int facing = 1;
        public boolean onGround = false;
        public boolean wasInAir = false;
        public double fallStartY = 0;
        public boolean godMode = false;
        public boolean flyMode = false;
        public int satiety = 100, satietyMax = 100;
        public int regenTimer = 0;
        public int strengthTimer = 0;
        private final java.util.Map<String, int[]> effects = new java.util.HashMap<>();
        public void addEffect(String id, int duration, int amplifier) { effects.put(id, new int[]{duration, amplifier}); }
        public void clearEffects() { effects.clear(); }
        public boolean hasEffect(String id) { return effects.containsKey(id); }
        public int getAmplifier(String id) { int[] e = effects.get(id); return e == null ? 0 : e[1]; }
        public int speedTimer = 0;
        public int nightVisionTimer = 0;
        public int fireResistTimer = 0;
        private static final double GRAVITY = 0.7;
        private static final double MOVE_SPEED = 4.5;
        private static final double JUMP_POWER = -12.0;
        private static final double MAX_FALL = 18.0;
        private static final double FRICTION = 0.78;
        public boolean flyUp = false;
        public boolean flyDown = false;
        public double speedMultiplier = 1.0;
        public double jumpMultiplier = 1.0;
        public CompoundTag nbt = new CompoundTag();
        public Color skinColor = new Color(240, 200, 160);
        public Color shirtColor = new Color(80, 110, 200);
        public Color pantsColor = new Color(50, 30, 20);
        public Color hairColor = new Color(80, 50, 30);
        public int hairStyle = 0; // 0=короткие, 1=длинные, 2=лысый

        public Player(double x, double y) { this.x = x; this.y = y; }
        public int armorHelmet = 0, armorChest = 0, armorLegs = 0, armorBoots = 0;
        public double getArmorReduction() {
            int total = 0;
            for (int id : new int[]{armorHelmet, armorChest, armorLegs, armorBoots}) {
                if (id == World.LEATHER_HELMET || id == World.LEATHER_CHEST || id == World.LEATHER_LEGS || id == World.LEATHER_BOOTS) total += 2;
                else if (id == World.GOLD_HELMET || id == World.GOLD_CHEST || id == World.GOLD_LEGS || id == World.GOLD_BOOTS) total += 4;
                else if (id == World.COPPER_HELMET || id == World.COPPER_CHEST || id == World.COPPER_LEGS || id == World.COPPER_BOOTS) total += 3;
                else if (id == World.IRON_HELMET || id == World.IRON_CHEST || id == World.IRON_LEGS || id == World.IRON_BOOTS) total += 6;
                else if (id == World.DIAMOND_HELMET || id == World.DIAMOND_CHEST || id == World.DIAMOND_LEGS || id == World.DIAMOND_BOOTS) total += 9;
            }
            return Math.min(0.8, total / 100.0);
        }

        public void update(double inputX, boolean jump, World world) {
            if (inputX > 0) facing = 1; else if (inputX < 0) facing = -1;
            if (inputX != 0) vx += inputX * 1.3 * speedMultiplier;
            if (speedTimer > 0 && inputX != 0) vx += inputX * 0.5;
            vx *= FRICTION;
            if (Math.abs(vx) > MOVE_SPEED) vx = Math.signum(vx) * MOVE_SPEED;
            if (flyMode) { vy = 0; if (jump) vy = -6; if (flyDown) vy = 6; }
            else { if (jump && onGround) { vy = JUMP_POWER; onGround = false; } vy += GRAVITY; if (vy > MAX_FALL) vy = MAX_FALL; }
            moveX(vx, world);
            moveY(vy, world);
            double targetCamX = x + W / 2.0 - SCREEN_W / 2.0;
            double targetCamY = y + H / 2.0 - SCREEN_H / 2.0;
            cameraX += (targetCamX - cameraX) * 0.15;
            cameraY += (targetCamY - cameraY) * 0.15;
            cameraX = clamp(cameraX, 0, world.getWidth() * TILE - SCREEN_W);
            cameraY = clamp(cameraY, 0, world.getHeight() * TILE - SCREEN_H);
            if (hurtCooldown > 0) hurtCooldown--;
            if (onGround && Math.abs(vx) > 0.5) animTick++;
            if (Modules.HUNGER_SYSTEM) {
                hungerTimer++;
                if (hungerTimer >= 60 * 20) {
                    hungerTimer = 0;
                    hunger -= 1;
                    if (hunger < 0) hunger = 0;
                    if (hunger <= 0 && hurtCooldown == 0) { hp -= 1; hurtCooldown = 60; }
                }
            }
            regenTimer++;
            if (regenTimer >= 200) {  // регенерация раз в ~3 сек
                regenTimer = 0;
                if (satiety > 30 && hp < maxHp) {
                    hp = Math.min(maxHp, hp + 2);
                    satiety = Math.max(0, satiety - 2);
                }
                // Голод от времени
                satiety = Math.max(0, satiety - 1);
            }
            if (strengthTimer > 0) strengthTimer--;
            if (speedTimer > 0) speedTimer--;
            if (nightVisionTimer > 0) nightVisionTimer--;
            if (fireResistTimer > 0) fireResistTimer--;
            if (Math.abs(vx) > MOVE_SPEED * speedMultiplier) vx = Math.signum(vx) * MOVE_SPEED * speedMultiplier;
            // прыжок:
            if (jump && onGround) { vy = JUMP_POWER * jumpMultiplier; onGround = false; }
        }

        private void moveX(double dx, World world) {
            x += dx;
            int top = (int) (y / TILE);
            int bottom = (int) ((y + H - 1) / TILE);
            if (dx > 0) {
                int right = (int) ((x + W - 1) / TILE);
                for (int ty = top; ty <= bottom; ty++) if (world.isSolid(right, ty)) { x = right * TILE - W; vx = 0; break; }
            } else if (dx < 0) {
                int left = (int) (x / TILE);
                for (int ty = top; ty <= bottom; ty++) if (world.isSolid(left, ty)) { x = (left + 1) * TILE; vx = 0; break; }
            }
        }

        private void moveY(double dy, World world) {
            y += dy;
            int left = (int) (x / TILE);
            int right = (int) ((x + W - 1) / TILE);
            if (dy > 0) {
                int bottom = (int) ((y + H - 1) / TILE);
                for (int tx = left; tx <= right; tx++) if (world.isSolid(tx, bottom)) { y = bottom * TILE - H; vy = 0; onGround = true; break; }
            } else if (dy < 0) {
                int top = (int) (y / TILE);
                for (int tx = left; tx <= right; tx++) if (world.isSolid(tx, top)) { y = (top + 1) * TILE; vy = 0; break; }
            }
            if (dy >= 0) {
                int bottom = (int) ((y + H) / TILE);
                boolean grounded = false;
                for (int tx = left; tx <= right; tx++) if (world.isSolid(tx, bottom)) { grounded = true; break; }
                onGround = grounded;
            }
        }

        public void hurt(double dmg) {
            if (godMode || hurtCooldown > 0) return;
            double protection = 0;
            for (int id : new int[]{armorHelmet, armorChest, armorLegs, armorBoots}) {
                protection += Enchant.getLevel(ItemStack.of(id, 1), Enchant.PROTECTION) * 0.04;
            }
            double total = 1 - getArmorReduction() - protection;
            if (total < 0.1) total = 0.1;
            hp -= dmg * total;
            hurtCooldown = 30;
            Sound.play(Sound.HURT);
        }

        public void draw(Graphics2D g, int camX, int camY) {
            int px = (int) (x - camX);
            int py = (int) (y - camY);
            if (hurtCooldown > 0 && (hurtCooldown / 4) % 2 == 0) return;

            BufferedImage modSkin = ModManager.getModPlayerTexture();
            if (modSkin != null) {
                g.drawImage(modSkin, px - 4, py - 4, W + 8, H + 8, null);
                return;
            }

            g.setColor(new Color(0, 0, 0, 80));
            g.fillRect(px + 2, py + H - 3, W - 4, 3);

            int phase = (animTick / 5) % 4;
            int legOff = phase == 0 ? 0 : phase == 1 ? 3 : phase == 2 ? 0 : -3;
            int armOff = phase == 0 ? 0 : phase == 1 ? 1 : phase == 2 ? 0 : -1;
            int bob = (onGround && Math.abs(vx) > 0.5) ? (phase == 1 || phase == 3 ? 1 : 0) : 0;

            Color pants = armorLegs != 0 ? armorColor(armorLegs) : pantsColor;
            Color shirt = armorChest != 0 ? armorColor(armorChest) : shirtColor;

            // PNG-скин: рисуем целиком и выходим
            if (skinImage != null) {
                g.drawImage(skinImage, px - 4, py - 4 + bob, W + 8, H + 8, null);
                if (armorHelmet != 0) {
                    g.setColor(armorColor(armorHelmet));
                    g.fillRect(px + 2, py - 2 + bob, W - 4, 8);
                }
                if (armorBoots != 0) {
                    g.setColor(armorColor(armorBoots));
                    g.fillRect(px + 4, py + H - 4, 6, 4);
                    g.fillRect(px + W - 10, py + H - 4, 6, 4);
                }
                return;
            }

            // Ноги
            g.setColor(pants);
            g.fillRect(px + 5, py + H - 10 + Math.abs(legOff) / 2 + bob, 5, 10 - Math.abs(legOff));
            g.fillRect(px + W - 10, py + H - 10 + Math.abs(-legOff) / 2 + bob, 5, 10 - Math.abs(-legOff));

            // Руки
            g.setColor(skinColor);
            int armY = py + 16 + (armOff > 0 ? 1 : 0);
            g.fillRect(px - 1, armY, 4, 12);
            g.fillRect(px + W - 3, armY, 4, 12);

            // Торс
            g.setColor(shirt);
            g.fillRect(px + 3, py + 14 + bob, W - 6, H - 22);

            // Голова
            g.setColor(skinColor);
            g.fillRect(px + 3, py + bob, W - 6, 14);

            // Волосы
            g.setColor(hairColor);
            if (hairStyle == 0) {
                g.fillRect(px + 3, py + bob, W - 6, 4);
                g.fillRect(px + 3, py + bob, 3, 8);
                g.fillRect(px + W - 6, py + bob, 3, 8);
            } else if (hairStyle == 1) {
                g.fillRect(px + 3, py + bob, W - 6, 4);
                g.fillRect(px + 3, py + bob, 3, 14);
                g.fillRect(px + W - 6, py + bob, 3, 14);
            }

            // Шлем
            if (armorHelmet != 0) {
                g.setColor(armorColor(armorHelmet));
                g.fillRect(px + 2, py - 2 + bob, W - 4, 8);
            }

            // Ботинки
            if (armorBoots != 0) {
                g.setColor(armorColor(armorBoots));
                g.fillRect(px + 4, py + H - 4, 6, 4);
                g.fillRect(px + W - 10, py + H - 4, 6, 4);
            }

            // Глаза
            boolean blink = (System.currentTimeMillis() / 100) % 30 == 0;
            int eyeY = py + 6 + bob;
            if (!blink) {
                g.setColor(Color.WHITE);
                if (facing == 1) {
                    g.fillRect(px + 9, eyeY, 4, 4);
                    g.fillRect(px + 15, eyeY, 4, 4);
                    g.setColor(new Color(30, 60, 130));
                    g.fillRect(px + 11, eyeY + 1, 2, 3);
                    g.fillRect(px + 17, eyeY + 1, 2, 3);
                } else {
                    g.fillRect(px + 5, eyeY, 4, 4);
                    g.fillRect(px + 11, eyeY, 4, 4);
                    g.setColor(new Color(30, 60, 130));
                    g.fillRect(px + 5, eyeY + 1, 2, 3);
                    g.fillRect(px + 11, eyeY + 1, 2, 3);
                }
            } else {
                g.setColor(new Color(30, 60, 130));
                g.fillRect(px + 9, eyeY + 2, 4, 1);
                g.fillRect(px + 15, eyeY + 2, 4, 1);
            }

            // Огонь на игроке
            if (fireResistTimer > 0 && (System.currentTimeMillis() / 100) % 4 == 0) {
                g.setColor(new Color(255, 120, 0, 120));
                for (int i = 0; i < 3; i++) {
                    int fx = px + new Random().nextInt(W);
                    int fy = py + new Random().nextInt(H);
                    g.fillRect(fx, fy, 2, 2);
                }
            }
        }
        private static double clamp(double v, double min, double max) { return Math.max(min, Math.min(max, v)); }
    }

    // ==================== MONSTER ====================
    static class Monster {
        public boolean isBoss = false;
        public int bossType = 0;
        public static final int W = 24;
        public static final int H = 30;
        double x, y, vx, vy;
        int type;
        double hp, maxHp;
        boolean dead = false;
        boolean onGround = false;
        int direction = 1;
        int jumpCooldown = 0;
        int attackCooldown = 0;
        int animTick = 0;
        int fireTicks = 0;
        int mpId = -1;
        private static final double GRAVITY = 0.6;

        Monster(double x, double y, int type) {
            this.x = x; this.y = y; this.type = type;
            if (type == 100) { hp = maxHp = 300; isBoss = true; bossType = 100; }
            else if (type == 101) { hp = maxHp = 500; isBoss = true; bossType = 101; }
            else if (type == 102) { hp = maxHp = 800; isBoss = true; bossType = 102; }
            else if (type == 103) { hp = maxHp = 2000; isBoss = true; bossType = 103; }
            else if (type == 0) hp = maxHp = 30;
            else if (type == 1) hp = maxHp = 20;
            else hp = maxHp = 40;
        }

        void update(Player player, World world, List<Monster> others) {
            if (dead) return;
            animTick++;
            if (fireTicks > 0) {
                fireTicks--;
                if (animTick % 20 == 0) hp -= 2;
                if (hp <= 0) { dead = true; return; }
            }
            if (isBoss) {
                if (bossType == 100) {
                    double dx = player.x - x;
                    if (onGround && Math.abs(dx) > 5 && animTick % 40 == 0) { vy = -15; vx = Math.signum(dx) * 3; }
                } else if (bossType == 101) {
                    double dx = player.x - x, dy = player.y - y;
                    double dist = Math.sqrt(dx * dx + dy * dy);
                    if (dist > 1) { vx += dx / dist * 0.4; vy += dy / dist * 0.4; }
                    vx *= 0.92; vy *= 0.92;
                    if (Math.abs(vx) > 4) vx = Math.signum(vx) * 4;
                    if (Math.abs(vy) > 4) vy = Math.signum(vy) * 4;
                } else if (bossType == 102) {
                    double dx = player.x - x;
                    direction = dx > 0 ? 1 : -1;
                    vx += direction * 0.15;
                } else if (bossType == 103) {
                    double dx = player.x - x, dy = player.y - y;
                    double dist = Math.sqrt(dx * dx + dy * dy);
                    if (dist < 200 && animTick % 150 == 0) { x = player.x + (new Random().nextInt(300) - 150); y = player.y - 100; }
                    vx += dx / Math.max(1, dist) * 0.3; vy += dy / Math.max(1, dist) * 0.3;
                    vx *= 0.9; vy *= 0.9;
                }
                if (bossType == 100 || bossType == 102) { vy += 0.6; if (vy > 15) vy = 15; }
                moveX(vx, world); moveY(vy, world);
                if (attackCooldown > 0) attackCooldown--;
                if (attackCooldown == 0) {
                    Rectangle mr = new Rectangle((int) x - W / 2, (int) y - H / 2, W * 3, H * 3);  // босс больше
                    Rectangle pr = new Rectangle((int) player.x, (int) player.y, Player.W, Player.H);
                    if (mr.intersects(pr)) {
                        int dmg = bossType == 103 ? 20 : bossType == 102 ? 12 : bossType == 101 ? 10 : 8;
                        player.hurt(dmg);
                        attackCooldown = bossType == 103 ? 50 : 60;  // раз в 0.8–1 сек
                    }
                }
                return;
            }
            // Горим на солнце
            if (!isBoss && isDaytime() && world.findSurface((int) (x / TILE)) > (int) (y / TILE)) {
                if (animTick % 30 == 0) { hp -= 3; if (hp <= 0) { dead = true; return; } }
            }
            double dx = player.x - x;
            direction = dx > 0 ? 1 : -1;
            vx += direction * 0.3;
            vx *= 0.85;
            if (Math.abs(vx) > 2.2) vx = Math.signum(vx) * 2.2;
            if (onGround && jumpCooldown <= 0) {
                int aheadX = (int) ((x + (direction > 0 ? W + 2 : -2)) / TILE);
                int belowY = (int) ((y + H + 2) / TILE);
                int aheadY = (int) ((y + H - 4) / TILE);
                if (world.isSolid(aheadX, aheadY) || !world.isSolid(aheadX, belowY)) { vy = -8; onGround = false; }
                jumpCooldown = 30;
            }
            if (jumpCooldown > 0) jumpCooldown--;
            vy += GRAVITY;
            if (vy > 15) vy = 15;
            moveX(vx, world);
            moveY(vy, world);
            if (attackCooldown > 0) attackCooldown--;
            if (attackCooldown == 0) {
                Rectangle mr = new Rectangle((int) x, (int) y, W, H);
                Rectangle pr = new Rectangle((int) player.x, (int) player.y, Player.W, Player.H);
                if (mr.intersects(pr)) { player.hurt(type == 2 ? 12 : 8); attackCooldown = 40; }
            }
        }

        private boolean isDaytime() {
            return TerrariaMini.currentGameTime % (60 * 60 * 3) < (60 * 60 * 3) / 2;
        }

        void moveX(double dx, World world) {
            x += dx;
            int top = (int) (y / TILE);
            int bottom = (int) ((y + H - 1) / TILE);
            if (dx > 0) {
                int right = (int) ((x + W - 1) / TILE);
                for (int ty = top; ty <= bottom; ty++) if (world.isSolid(right, ty)) { x = right * TILE - W; vx = 0; break; }
            } else if (dx < 0) {
                int left = (int) (x / TILE);
                for (int ty = top; ty <= bottom; ty++) if (world.isSolid(left, ty)) { x = (left + 1) * TILE; vx = 0; break; }
            }
        }

        void moveY(double dy, World world) {
            y += dy;
            int left = (int) (x / TILE);
            int right = (int) ((x + W - 1) / TILE);
            if (dy > 0) {
                int bottom = (int) ((y + H - 1) / TILE);
                for (int tx = left; tx <= right; tx++) if (world.isSolid(tx, bottom)) { y = bottom * TILE - H; vy = 0; onGround = true; break; }
            } else if (dy < 0) {
                int top = (int) (y / TILE);
                for (int tx = left; tx <= right; tx++) if (world.isSolid(tx, top)) { y = (top + 1) * TILE; vy = 0; break; }
            }
            if (dy >= 0) {
                int bottom = (int) ((y + H) / TILE);
                boolean grounded = false;
                for (int tx = left; tx <= right; tx++) if (world.isSolid(tx, bottom)) { grounded = true; break; }
                onGround = grounded;
            }
        }

        void draw(Graphics2D g, int camX, int camY) {
            int px = (int) (x - camX), py = (int) (y - camY);
            if (isBoss) { px = (int) (x - camX) - W / 2; py = (int) (y - camY) - H / 2; }
            int s = 2; // пиксель
            int[][] pattern;
            Color bodyColor, eyeColor = Color.BLACK;
            BufferedImage modTex = ModManager.getModMonsterTexture(type);
            if (modTex != null) {
                g.drawImage(modTex, px - W / 2, py - H / 2, W * 2, H * 2, null);
                if (hp < maxHp) {
                    int bw = W;
                    g.setColor(Color.BLACK); g.fillRect(px, py - 8, bw, 4);
                    g.setColor(Color.RED); g.fillRect(px, py - 8, (int) (bw * (hp / maxHp)), 4);
                }
                return;
            }
            switch (type) {
                case 0: bodyColor = new Color(80, 140, 80); pattern = new int[][]{
                    {0,1,1,1,1,1,1,0},
                    {1,1,1,1,1,1,1,1},
                    {1,1,0,1,1,0,1,1},
                    {1,1,1,1,1,1,1,1},
                    {1,1,1,1,1,1,1,1},
                    {0,1,1,1,1,1,1,0},
                    {0,1,0,0,0,0,1,0},
                    {0,1,0,0,0,0,1,0},
                }; break;
                case 1: bodyColor = new Color(120, 200, 200); pattern = new int[][]{
                    {0,0,1,1,1,1,0,0},
                    {0,1,1,1,1,1,1,0},
                    {1,1,0,1,1,0,1,1},
                    {1,1,1,1,1,1,1,1},
                    {1,1,1,1,1,1,1,1},
                    {0,1,1,1,1,1,1,0},
                    {0,0,1,1,1,1,0,0},
                    {0,0,0,0,0,0,0,0},
                }; break;
                case 2: bodyColor = new Color(230, 230, 220); pattern = new int[][]{
                    {0,1,1,1,1,1,1,0},
                    {1,1,0,1,1,0,1,1},
                    {1,1,1,1,1,1,1,1},
                    {1,0,1,1,1,1,0,1},
                    {1,1,0,1,1,0,1,1},
                    {1,1,1,0,0,1,1,1},
                    {0,1,1,1,1,1,1,0},
                    {0,0,1,0,0,1,0,0},
                }; break;
                default: bodyColor = Color.GRAY; pattern = new int[][]{
                    {1,1,1,1,1,1,1,1},{1,1,1,1,1,1,1,1},{1,1,1,1,1,1,1,1},{1,1,1,1,1,1,1,1},
                    {1,1,1,1,1,1,1,1},{1,1,1,1,1,1,1,1},{1,1,1,1,1,1,1,1},{1,1,1,1,1,1,1,1},
                };
            }
            // тень
            g.setColor(new Color(0, 0, 0, 60));
            g.fillRect(px + 2, py + (isBoss ? H * 2 : H) - 2, W * (isBoss ? 2 : 1) - 4, 3);
            // пиксели
            for (int row = 0; row < 8; row++) for (int col = 0; col < 8; col++) {
                if (pattern[row][col] == 1) {
                    g.setColor(bodyColor);
                    g.fillRect(px + col * s, py + row * s, s, s);
                    if (row == 0 || col == 0) { g.setColor(bodyColor.brighter()); g.fillRect(px + col * s, py + row * s, s, s); }
                }
            }
            // глаза для зомби/слизня
            if (type == 0 || type == 1) {
                g.setColor(eyeColor);
                g.fillRect(px + 2 * s, py + 2 * s, s, s);
                g.fillRect(px + 5 * s, py + 2 * s, s, s);
            }
            // hp bar
            if (hp < maxHp) {
                int bw = W * (isBoss ? 2 : 1);
                g.setColor(Color.BLACK); g.fillRect(px, py - 8, bw, 4);
                g.setColor(Color.RED); g.fillRect(px, py - 8, (int) (bw * (hp / maxHp)), 4);
            }
            if (fireTicks > 0) {
                g.setColor(new Color(255, 120, 0, 180));
                for (int i = 0; i < 4; i++) {
                    int fx = px + new Random().nextInt(W * (isBoss ? 2 : 1));
                    int fy = py + new Random().nextInt(H * (isBoss ? 2 : 1));
                    g.fillRect(fx, fy, 3, 3);
                }
            }
        }
    }

    // ==================== PEACEFUL MOB ====================
    static class PeacefulMob {
        double x, y, vx, vy;
        int type;
        boolean onGround = false;
        int animTick = 0;
        int direction = 1;
        double homeX;
        int fleeTimer = 0;
        private static final double GRAVITY = 0.6;
        public static final int W = 28, H = 24;
        public static final int TYPE_COW = 4, TYPE_PIG = 5, TYPE_CHICKEN = 6;

        PeacefulMob(double x, double y, int type) { this.x = x; this.y = y; this.type = type; this.homeX = x; }

        void update(Player player, World world) {
            animTick++;
            double dx = player.x - x;
            double dist2 = dx * dx + (player.y - y) * (player.y - y);
            if (dist2 < (5 * TILE) * (5 * TILE)) { direction = dx > 0 ? -1 : 1; vx += direction * 0.4; fleeTimer = 60; }
            else if (fleeTimer > 0) fleeTimer--;
            else {
                if (animTick % 120 == 0) vx = (new Random().nextBoolean() ? 1 : -1) * 0.6;
                if (Math.abs(x - homeX) > TILE * 6) vx = Math.signum(homeX - x) * 0.6;
            }
            vx *= 0.9;
            if (Math.abs(vx) > 2.5) vx = Math.signum(vx) * 2.5;
            vy += GRAVITY;
            if (vy > 15) vy = 15;
            moveX(vx, world);
            moveY(vy, world);
        }

        private void moveX(double dx, World world) {
            x += dx;
            int top = (int) (y / TILE), bottom = (int) ((y + H - 1) / TILE);
            if (dx > 0) { int right = (int) ((x + W - 1) / TILE); for (int ty = top; ty <= bottom; ty++) if (world.isSolid(right, ty)) { x = right * TILE - W; vx = 0; break; } }
            else if (dx < 0) { int left = (int) (x / TILE); for (int ty = top; ty <= bottom; ty++) if (world.isSolid(left, ty)) { x = (left + 1) * TILE; vx = 0; break; } }
        }

        private void moveY(double dy, World world) {
            y += dy;
            int left = (int) (x / TILE), right = (int) ((x + W - 1) / TILE);
            if (dy > 0) { int bottom = (int) ((y + H - 1) / TILE); for (int tx = left; tx <= right; tx++) if (world.isSolid(tx, bottom)) { y = bottom * TILE - H; vy = 0; onGround = true; break; } }
            else if (dy < 0) { int top = (int) (y / TILE); for (int tx = left; tx <= right; tx++) if (world.isSolid(tx, top)) { y = (top + 1) * TILE; vy = 0; break; } }
        }

        void draw(Graphics2D g, int camX, int camY) {
            int px = (int) (x - camX), py = (int) (y - camY);
            g.setColor(new Color(0, 0, 0, 60));
            g.fillOval(px + 2, py + H - 3, W - 4, 5);
            switch (type) {
                case 0:
                    g.setColor(new Color(240, 240, 240)); g.fillRect(px + 2, py + 6, W - 4, H - 10);
                    g.setColor(new Color(30, 30, 30));
                    g.fillRect(px + 5, py + 10, 4, 4); g.fillRect(px + W - 10, py + 14, 3, 3);
                    g.fillRect(px, py + 4, 6, 8);
                    g.setColor(new Color(200, 100, 100)); g.fillRect(px + 6, py + H - 5, 4, 4);
                    break;
                case 1:
                    g.setColor(Color.WHITE); g.fillOval(px + 4, py + 4, W - 8, H - 6);
                    g.setColor(new Color(255, 200, 60));
                    g.fillRect(px + W - 8, py + 6, 4, 4);
                    g.setColor(new Color(220, 30, 30)); g.fillRect(px + W - 6, py + 4, 3, 3);
                    g.setColor(new Color(255, 200, 60));
                    g.fillRect(px + 6, py + H - 4, 2, 4); g.fillRect(px + W - 10, py + H - 4, 2, 4);
                    break;
                case 2:
                    g.setColor(new Color(200, 180, 160)); g.fillOval(px + 4, py + 6, W - 8, H - 8);
                    g.fillRect(px + 6, py, 3, 8); g.fillRect(px + 12, py, 3, 8);
                    g.setColor(Color.WHITE); g.fillRect(px + 8, py + 12, 2, 2); g.fillRect(px + 14, py + 12, 2, 2);
                    break;
                case 3:
                    g.setColor(new Color(240, 240, 230)); g.fillOval(px, py + 4, W, H - 6);
                    g.setColor(new Color(200, 180, 160)); g.fillRect(px + W - 8, py + 8, 6, 6);
                    g.setColor(Color.BLACK); g.fillRect(px + W - 4, py + 10, 2, 2);
                    break;
                case TYPE_COW: {
                    g.setColor(new Color(240, 240, 240)); g.fillRect(px + 4, py + 4, W - 8, H - 8);
                    g.setColor(new Color(30, 30, 30)); g.fillRect(px + 8, py + 8, 4, 4); g.fillRect(px + W - 12, py + 12, 4, 4);
                    g.setColor(new Color(230, 200, 180)); g.fillRect(px + W/2 - 3, py + H - 6, 6, 4);
                    g.setColor(new Color(255, 200, 200)); g.fillRect(px + 2, py + H - 2, 4, 4);
                    break;
                }
                case TYPE_PIG: {
                    g.setColor(new Color(240, 180, 180)); g.fillOval(px + 2, py + 6, W - 4, H - 10);
                    g.setColor(new Color(200, 140, 140)); g.fillRect(px + W - 6, py + 8, 4, 4);
                    g.setColor(Color.BLACK); g.fillRect(px + 6, py + 10, 2, 2); g.fillRect(px + W - 12, py + 10, 2, 2);
                    break;
                }
                case TYPE_CHICKEN: {
                    g.setColor(Color.WHITE); g.fillOval(px + 4, py + 6, W - 8, H - 10);
                    g.setColor(new Color(255, 200, 60)); g.fillRect(px + W/2 - 2, py + 4, 4, 3);
                    g.setColor(new Color(220, 40, 40)); g.fillRect(px + W/2 - 2, py + 2, 4, 2);
                    g.setColor(new Color(255, 200, 60)); g.fillRect(px + 6, py + H - 4, 2, 4); g.fillRect(px + W - 8, py + H - 4, 2, 4);
                    break;
                }
            }
        }
    }

    // ==================== VILLAGER ====================
    static class Villager {
        double x, y, vx, vy;
        int type;
        int direction = 1;
        int animTick = 0;
        boolean onGround = false;
        double homeX;
        private static final double GRAVITY = 0.6;
        int[][] trades;
        int tradeRefreshTimer = 0;
        String profession;

        Villager(double x, double y, int type) { this.x = x; this.y = y; this.type = type; this.homeX = x; initTrades(); }

        private void initTrades() {
            switch (type) {
                case 0: profession = "Фермер";
                    trades = new int[][]{
                        {World.COIN_GOLD, 1, World.BREAD, 2}, {World.COIN_GOLD, 1, World.APPLE, 3},
                        {World.COIN_GOLD, 2, World.MEAT_COOKED, 2}, {World.COIN_GOLD, 2, World.CARROT, 4},
                        {World.COIN_GOLD, 3, World.MUSHROOM_SOUP, 1}, {World.COIN_GOLD, 10, World.GOLDEN_APPLE, 1},
                        {World.WHEAT_ITEM, 3, World.COIN_GOLD, 1}, {World.MEAT_RAW, 2, World.COIN_GOLD, 1},
                    }; break;
                case 1: profession = "Кузнец";
                    trades = new int[][]{
                        {World.COIN_GOLD, 5, World.IRON_INGOT, 1}, {World.COIN_GOLD, 12, World.GOLD_INGOT, 1},
                        {World.IRON_INGOT, 3, World.PICK_IRON, 1}, {World.IRON_INGOT, 3, World.SWORD_IRON, 1},
                        {World.IRON_INGOT, 3, World.AXE_IRON, 1}, {World.GOLD_INGOT, 2, World.COIN_GOLD, 15},
                        {World.COIN_GOLD, 8, World.FURNACE, 1},
                    }; break;
                case 2: profession = "Антиквар";
                    trades = new int[][]{
                        {World.COIN_GOLD, 25, World.DIAMOND_GEM, 1}, {World.COIN_GOLD, 10, World.LANTERN, 2},
                        {World.COIN_GOLD, 8, World.TORCH, 16}, {World.COIN_GOLD, 15, World.CHEST, 1},
                        {World.DIAMOND_GEM, 1, World.COIN_GOLD, 30}, {World.GOLD_INGOT, 2, World.COIN_GOLD, 15},
                    }; break;
                case 3: profession = "Оружейник";
                    trades = new int[][]{
                        {World.COIN_GOLD, 20, World.SWORD_DIAMOND, 1}, {World.COIN_GOLD, 6, World.SWORD_STONE, 1},
                        {World.GOLD_INGOT, 3, World.SWORD_IRON, 1}, {World.COIN_GOLD, 30, World.BED, 1},
                    }; break;
                case 4: profession = "Алхимик";
                    trades = new int[][]{
                        {World.COIN_GOLD, 5, World.POTION_HEAL, 1}, {World.COIN_GOLD, 8, World.POTION_SPEED, 1},
                        {World.COIN_GOLD, 10, World.POTION_STRENGTH, 1}, {World.COIN_GOLD, 12, World.POTION_REGEN, 1},
                        {World.COIN_GOLD, 15, World.POTION_FIRE, 1}, {World.COIN_GOLD, 3, World.FLASK, 4},
                        {World.MUSHROOM, 5, World.COIN_GOLD, 2}, {World.COIN_GOLD, 20, World.BREWING_STAND, 1},
                    }; break;
                case 5: profession = "Плотник";
                    trades = new int[][]{
                        {World.COIN_GOLD, 1, World.PLANK, 8}, {World.COIN_GOLD, 2, World.WOOD, 16},
                        {World.PLANK, 8, World.COIN_GOLD, 1}, {World.COIN_GOLD, 4, World.WORKBENCH, 1},
                        {World.COIN_GOLD, 3, World.LADDER, 8}, {World.COIN_GOLD, 6, World.BOOKSHELF, 1},
                    }; break;
                case 6: profession = "Шахтёр";
                    trades = new int[][]{
                        {World.COIN_GOLD, 3, World.COAL, 8}, {World.COIN_GOLD, 8, World.IRON, 4},
                        {World.COIN_GOLD, 20, World.GOLD, 4}, {World.COIN_GOLD, 50, World.DIAMOND, 4},
                        {World.COIN_GOLD, 4, World.PICK_STONE, 1}, {World.COIN_GOLD, 10, World.PICK_IRON, 1},
                    }; break;
                case 7: profession = "Рыбак";
                    trades = new int[][]{
                        {World.COIN_GOLD, 2, World.SAND, 16}, {World.COIN_GOLD, 1, World.DIRT, 10},
                        {World.COIN_GOLD, 6, World.ICE, 4}, {World.SAND, 16, World.COIN_GOLD, 1},
                    }; break;
                case 8: profession = "Строитель";
                    trades = new int[][]{
                        {World.COIN_GOLD, 1, World.BG_DIRT, 16}, {World.COIN_GOLD, 1, World.BG_STONE, 16},
                        {World.COIN_GOLD, 2, World.BG_WOOD, 16}, {World.COIN_GOLD, 3, World.BG_PLANK, 16},
                        {World.COIN_GOLD, 2, World.PLANK, 16}, {World.COIN_GOLD, 4, World.DOOR_CLOSED, 1},
                    }; break;
                case 9: profession = "Ювелир";
                    trades = new int[][]{
                        {World.COIN_GOLD, 30, World.DIAMOND_GEM, 1}, {World.COIN_GOLD, 12, World.GOLD_INGOT, 1},
                        {World.DIAMOND_GEM, 1, World.COIN_GOLD, 40}, {World.GOLD_INGOT, 1, World.COIN_GOLD, 18},
                    }; break;
                case 10: profession = "Стражник";
                    trades = new int[][]{
                        {World.COIN_GOLD, 15, World.SWORD_IRON, 1}, {World.COIN_GOLD, 40, World.SWORD_DIAMOND, 1},
                        {World.COIN_GOLD, 10, World.PICK_IRON, 1}, {World.COIN_GOLD, 5, World.IRON_INGOT, 1},
                    }; break;
                case 11: profession = "Повар";
                    trades = new int[][]{
                        {World.COIN_GOLD, 1, World.GRASS, 8}, {World.COIN_GOLD, 2, World.LEAVES, 16},
                        {World.COIN_GOLD, 3, World.COIN_GOLD, 1}, {World.COAL_ITEM, 4, World.COIN_GOLD, 2},
                    }; break;
                case 12: profession = "Пастух";
                    trades = new int[][]{
                        {World.COIN_GOLD, 2, World.WOOL_ITEM, 4},
                        {World.COIN_GOLD, 3, World.LEATHER_HELMET, 1},
                        {World.WOOL_ITEM, 4, World.COIN_GOLD, 1},
                    }; break;
                case 13: profession = "Пекарь";
                    trades = new int[][]{
                        {World.COIN_GOLD, 1, World.BREAD, 4},
                        {World.COIN_GOLD, 2, World.MUSHROOM_SOUP, 1},
                        {World.WHEAT_ITEM, 3, World.COIN_GOLD, 1},
                    }; break;
                case 14: profession = "Картограф";
                    trades = new int[][]{
                        {World.COIN_GOLD, 10, World.SIGN, 4},
                        {World.COIN_GOLD, 15, World.CLOCK, 1},
                    }; break;
                case 15: profession = "Мясник";
                    trades = new int[][]{
                        {World.COIN_GOLD, 1, World.MEAT_RAW, 4},
                        {World.COIN_GOLD, 2, World.MEAT_COOKED, 3},
                    }; break;
                case 16: profession = "Кожевник";
                    trades = new int[][]{
                        {World.COIN_GOLD, 5, World.LEATHER_HELMET, 1},
                        {World.COIN_GOLD, 8, World.LEATHER_CHEST, 1},
                        {World.COIN_GOLD, 7, World.LEATHER_LEGS, 1},
                        {World.COIN_GOLD, 4, World.LEATHER_BOOTS, 1},
                    }; break;
                case 17: profession = "Травник";
                    trades = new int[][]{
                        {World.COIN_GOLD, 2, World.MUSHROOM, 6},
                        {World.COIN_GOLD, 4, World.POTION_REGEN, 1},
                    }; break;
                case 18: profession = "Оружейник-медник";
                    trades = new int[][]{
                        {World.COPPER_INGOT, 3, World.SWORD_COPPER, 1},
                        {World.COPPER_INGOT, 3, World.PICK_COPPER, 1},
                        {World.COPPER_INGOT, 3, World.AXE_COPPER, 1},
                        {World.COIN_GOLD, 4, World.COPPER_INGOT, 2},
                    }; break;
                default: profession = "Житель";
                    trades = new int[][]{{World.COIN_GOLD, 1, World.DIRT, 5}}; break;
            }
        }

        void update(World world) {
            animTick++;
            vx *= 0.9;
            if (Math.abs(vx) < 0.3 && animTick % 60 == 0) vx = (new Random().nextBoolean() ? 1 : -1) * 0.8;
            if (Math.abs(x - homeX) > TILE * 5) vx = Math.signum(homeX - x) * 0.8;
            if (vx > 0.1) direction = 1;
            else if (vx < -0.1) direction = -1;
            vy += GRAVITY;
            if (vy > 15) vy = 15;
            moveX(vx, world);
            moveY(vy, world);
            if (tradeRefreshTimer > 0) tradeRefreshTimer--;
        }

        private void moveX(double dx, World world) {
            x += dx;
            int top = (int) (y / TILE), bottom = (int) ((y + Player.H - 1) / TILE);
            if (dx > 0) { int right = (int) ((x + Player.W - 1) / TILE); for (int ty = top; ty <= bottom; ty++) if (world.isSolid(right, ty)) { x = right * TILE - Player.W; vx = 0; break; } }
            else if (dx < 0) { int left = (int) (x / TILE); for (int ty = top; ty <= bottom; ty++) if (world.isSolid(left, ty)) { x = (left + 1) * TILE; vx = 0; break; } }
        }

        private void moveY(double dy, World world) {
            y += dy;
            int left = (int) (x / TILE), right = (int) ((x + Player.W - 1) / TILE);
            if (dy > 0) { int bottom = (int) ((y + Player.H - 1) / TILE); for (int tx = left; tx <= right; tx++) if (world.isSolid(tx, bottom)) { y = bottom * TILE - Player.H; vy = 0; onGround = true; break; } }
            else if (dy < 0) { int top = (int) (y / TILE); for (int tx = left; tx <= right; tx++) if (world.isSolid(tx, top)) { y = (top + 1) * TILE; vy = 0; break; } }
            if (dy >= 0) {
                int bottom = (int) ((y + Player.H) / TILE);
                boolean grounded = false;
                for (int tx = left; tx <= right; tx++) if (world.isSolid(tx, bottom)) { grounded = true; break; }
                onGround = grounded;
            }
        }

        void draw(Graphics2D g, int camX, int camY) {
            int px = (int) (x - camX), py = (int) (y - camY);
            g.setColor(new Color(0, 0, 0, 70));
            g.fillOval(px + 2, py + Player.H - 3, Player.W - 4, 6);
            Color[] colors = {
                new Color(200, 140, 80), new Color(110, 150, 200), new Color(170, 110, 180),
                new Color(180, 80, 80), new Color(80, 180, 120), new Color(160, 120, 80),
                new Color(90, 90, 100), new Color(100, 160, 200), new Color(200, 180, 100),
                new Color(255, 215, 0), new Color(140, 40, 40), new Color(220, 200, 160)
            };
            Color body = type >= 0 && type < colors.length ? colors[type] : new Color(170, 110, 180);
            int legPhase = (animTick / 6) % 4;
            int legOff = legPhase == 0 ? 0 : (legPhase == 1 ? 2 : (legPhase == 2 ? 0 : -2));
            g.setColor(new Color(70, 45, 30));
            g.fillRect(px + 5, py + Player.H - 10 + Math.abs(legOff), 5, 10 - Math.abs(legOff));
            g.fillRect(px + Player.W - 10, py + Player.H - 10 + Math.abs(-legOff), 5, 10 - Math.abs(-legOff));
            g.setColor(body); g.fillRect(px + 3, py + 14, Player.W - 6, Player.H - 24);
            g.setColor(new Color(60, 40, 25)); g.fillRect(px + 3, py + Player.H - 16, Player.W - 6, 3);
            g.setColor(new Color(240, 200, 160));
            g.fillRect(px - 1, py + 17, 4, 11); g.fillRect(px + Player.W - 3, py + 17, 4, 11);
            g.setColor(new Color(245, 205, 165)); g.fillRect(px + 3, py, Player.W - 6, 14);
            if (type == 0 || type == 11) { g.setColor(new Color(230, 200, 90)); g.fillRect(px + 1, py - 2, Player.W - 2, 4); g.fillRect(px + 6, py - 6, Player.W - 12, 5); }
            else if (type == 1 || type == 3 || type == 10) { g.setColor(new Color(50, 35, 25)); g.fillRect(px + 3, py, Player.W - 6, 4); g.fillRect(px + 3, py, 3, 7); g.fillRect(px + Player.W - 6, py, 3, 7); }
            else if (type == 2 || type == 9) { g.setColor(new Color(200, 200, 210)); g.fillRect(px + 3, py, Player.W - 6, 4); g.fillRect(px + 3, py, 3, 8); g.fillRect(px + Player.W - 6, py, 3, 8); }
            else if (type == 5 || type == 8) { g.setColor(new Color(180, 140, 80)); g.fillRect(px + 2, py - 1, Player.W - 4, 5); }
            else if (type == 6) { g.setColor(new Color(255, 200, 60)); g.fillRect(px + 4, py - 3, Player.W - 8, 3); }
            else { g.setColor(new Color(80, 50, 30)); g.fillRect(px + 3, py, Player.W - 6, 4); }
            g.setColor(Color.WHITE);
            int eyeY = py + 6;
            if (direction == 1) {
                g.fillRect(px + 9, eyeY, 4, 4); g.fillRect(px + 15, eyeY, 4, 4);
                g.setColor(new Color(30, 40, 80)); g.fillRect(px + 11, eyeY + 1, 2, 3); g.fillRect(px + 17, eyeY + 1, 2, 3);
            } else {
                g.fillRect(px + 5, eyeY, 4, 4); g.fillRect(px + 11, eyeY, 4, 4);
                g.setColor(new Color(30, 40, 80)); g.fillRect(px + 5, eyeY + 1, 2, 3); g.fillRect(px + 11, eyeY + 1, 2, 3);
            }
            int bob = (int) (Math.sin(animTick * 0.08) * 2);
            g.setColor(new Color(255, 220, 80));
            g.fillOval(px + Player.W / 2 - 5, py - 14 + bob, 10, 10);
            g.setColor(new Color(190, 150, 20));
            g.drawOval(px + Player.W / 2 - 5, py - 14 + bob, 10, 10);
            g.setColor(new Color(255, 250, 180));
            g.fillRect(px + Player.W / 2 - 2, py - 11 + bob, 3, 3);
            g.setFont(PixelFont.font(10, Font.BOLD));
            FontMetrics fm = g.getFontMetrics();
            int tw = fm.stringWidth(profession);
            g.setColor(new Color(0, 0, 0, 150));
            g.fillRect(px + Player.W / 2 - tw / 2 - 4, py - 26 + bob, tw + 8, 12);
            g.setColor(new Color(255, 230, 140));
            g.drawString(profession, px + Player.W / 2 - tw / 2, py - 17 + bob);
        }

        boolean canTrade(int tradeIndex, ItemStack[] inventory) {
            if (tradeIndex < 0 || tradeIndex >= trades.length) return false;
            int[] t = trades[tradeIndex];
            return countItems(inventory, t[0]) >= t[1];
        }

        private static int countItems(ItemStack[] inventory, int id) {
            int n = 0;
            for (ItemStack s : inventory) if (s != null && s.id == id) n += s.count;
            return n;
        }

        static boolean removeItems(ItemStack[] inventory, int id, int count) {
            int need = count;
            for (int i = 0; i < inventory.length && need > 0; i++) {
                if (inventory[i] != null && inventory[i].id == id) {
                    int take = Math.min(need, inventory[i].count);
                    inventory[i].count -= take;
                    need -= take;
                    if (inventory[i].count <= 0) inventory[i] = null;
                }
            }
            return need == 0;
        }
    }

    // ==================== REMOTE PLAYER ====================
    static class RemotePlayer {
        int id;
        double x, y;
        int facing = 1;
        String name;
        long lastUpdate = System.currentTimeMillis();
        double targetX, targetY;
        RemotePlayer(int id, double x, double y) {
            this.id = id; this.x = x; this.y = y;
            this.targetX = x; this.targetY = y;
            this.name = "Игрок #" + id;
        }
        void updatePosition(double nx, double ny, int facing) { this.targetX = nx; this.targetY = ny; this.facing = facing; this.lastUpdate = System.currentTimeMillis(); }
        void tick() { x += (targetX - x) * 0.25; y += (targetY - y) * 0.25; }
        void draw(Graphics2D g, int camX, int camY) {
            int px = (int) (x - camX), py = (int) (y - camY);
            g.setColor(new Color(0, 0, 0, 80)); g.fillRect(px + 2, py + Player.H - 3, Player.W - 4, 3);
            g.setColor(new Color(180, 80, 200)); g.fillRect(px + 3, py + 14, Player.W - 6, Player.H - 22);
            g.setColor(new Color(50, 30, 20)); g.fillRect(px + 3, py + Player.H - 14, Player.W - 6, 3);
            g.setColor(new Color(240, 200, 150)); g.fillRect(px - 1, py + 16, 4, 12); g.fillRect(px + Player.W - 3, py + 16, 4, 12);
            g.setColor(new Color(250, 210, 160)); g.fillRect(px + 3, py, Player.W - 6, 14);
            g.setColor(new Color(180, 80, 30)); g.fillRect(px + 3, py, Player.W - 6, 4);
            g.setColor(Color.WHITE);
            int eyeY = py + 6;
            if (facing == 1) { g.fillRect(px + 9, eyeY, 4, 4); g.fillRect(px + 15, eyeY, 4, 4); }
            else { g.fillRect(px + 5, eyeY, 4, 4); g.fillRect(px + 11, eyeY, 4, 4); }
            g.setFont(PixelFont.font(11, Font.BOLD));
            g.setColor(new Color(0, 0, 0, 180));
            FontMetrics fm = g.getFontMetrics();
            int tw = fm.stringWidth(name);
            g.fillRect(px + Player.W / 2 - tw / 2 - 3, py - 18, tw + 6, 14);
            g.setColor(new Color(255, 200, 255));
            g.drawString(name, px + Player.W / 2 - tw / 2, py - 8);
        }
    }

    // ==================== MULTIPLAYER MANAGER ====================
    static class MultiplayerManager {
        private final TerrariaMini game;
        private ServerSocket serverSocket;
        private Socket socket;
        private ObjectOutputStream out;
        private ObjectInputStream in;
        private volatile boolean host = false;
        private volatile boolean running = false;
        private final Map<Integer, Socket> clients = new ConcurrentHashMap<>();
        private final Map<Integer, ObjectOutputStream> clientOuts = new ConcurrentHashMap<>();
        private final Map<Integer, ObjectInputStream> clientIns = new ConcurrentHashMap<>();
        private int nextClientId = 1;
        private Thread acceptThread, clientThread;

        MultiplayerManager(TerrariaMini game) { this.game = game; }
        boolean isHost() { return host; }

        // ============ HOST ============
        void startHost(int port) throws IOException {
            host = true; running = true;
            serverSocket = new ServerSocket(port);
            serverSocket.setReuseAddress(true);
            acceptThread = new Thread(() -> {
                while (running) {
                    try {
                        Socket s = serverSocket.accept();
                        s.setTcpNoDelay(true);
                        int id = nextClientId++;
                        clients.put(id, s);
                        ObjectOutputStream oos = new ObjectOutputStream(s.getOutputStream());
                        oos.flush();
                        clientOuts.put(id, oos);
                        new Thread(() -> handleClient(id, s), "MP-Client-" + id).start();
                    } catch (Exception e) { if (running) e.printStackTrace(); }
                }
            }, "MP-Accept");
            acceptThread.start();
        }

        private void handleClient(int id, Socket s) {
            try {
                ObjectInputStream ois = new ObjectInputStream(s.getInputStream());
                clientIns.put(id, ois);
                ObjectOutputStream oos = clientOuts.get(id);

                // 1) выдаём ID клиенту
                AssignIdPacket aid = new AssignIdPacket();
                aid.playerId = id;
                synchronized (oos) { oos.writeObject(aid); oos.flush(); oos.reset(); }

                // 2) отправляем мир
                WorldSyncPacket wsp = new WorldSyncPacket();
                wsp.world = game.getWorld();
                wsp.spawnX = game.getPlayer().x;
                wsp.spawnY = game.getPlayer().y;
                synchronized (oos) { oos.writeObject(wsp); oos.flush(); oos.reset(); }

                // 3) добавляем клиента в список
                PlayerJoinPacket join = new PlayerJoinPacket();
                join.playerId = id;
                join.name = "Игрок #" + id;
                broadcastToAll(join, id);

                // 4) клиенту — список всех уже подключённых
                for (Integer other : clients.keySet()) {
                    if (other == id) continue;
                    PlayerJoinPacket p = new PlayerJoinPacket();
                    p.playerId = other;
                    p.name = "Игрок #" + other;
                    synchronized (oos) { oos.writeObject(p); oos.flush(); oos.reset(); }
                }

                SwingUtilities.invokeLater(() -> game.onRemoteChat("[MP] Игрок #" + id + " подключился"));

                // 5) читаем пакеты от клиента
                while (running && !s.isClosed()) {
                    Object obj = ois.readObject();
                    processFromClient(obj, id);
                }
            } catch (Exception e) {
                clients.remove(id); clientOuts.remove(id); clientIns.remove(id);
                PlayerLeavePacket leave = new PlayerLeavePacket();
                leave.playerId = id;
                broadcastToAll(leave, id);
                SwingUtilities.invokeLater(() -> game.onRemoteChat("[MP] Игрок #" + id + " отключился"));
            }
        }

        private void processFromClient(Object obj, int fromId) {
            if (obj instanceof MonsterDamagePacket d) {
                broadcastToAll(d, fromId);
                SwingUtilities.invokeLater(() -> {
                    for (Monster m : game.apiMonsters()) {
                        if (m.mpId == d.id) {
                            m.hp -= d.dmg;
                            if (m.hp <= 0) m.dead = true;
                            break;
                        }
                    }
                });
                return;
            }
            if (obj instanceof PlayerUpdatePacket p) {
                p.playerId = fromId; // всегда подменяем, чтобы клиент не мог притвориться
                broadcastToAll(p, -1); // всем, включая хоста (для отрисовки)
                SwingUtilities.invokeLater(() -> applyRemotePlayer(p));
            } else if (obj instanceof ChatPacket c) {
                broadcastToAll(c, fromId);
                SwingUtilities.invokeLater(() -> game.onRemoteChat(c.text));
            } else if (obj instanceof BlockChangePacket b) {
                broadcastToAll(b, fromId);
                SwingUtilities.invokeLater(() -> game.onRemoteBlockChange(b.x, b.y, b.block));
            } else if (obj instanceof BgChangePacket b) {
                broadcastToAll(b, fromId);
                SwingUtilities.invokeLater(() -> game.onRemoteBgChange(b.x, b.y, b.block));
            } else if (obj instanceof DamagePacket d) {
                broadcastToAll(d, fromId);
            }
        }

        // ============ CLIENT ============
        void startClient(String address, int port) {
            host = false; running = true;
            clientThread = new Thread(() -> {
                try {
                    socket = new Socket();
                    socket.connect(new InetSocketAddress(address, port), 5000);
                    socket.setTcpNoDelay(true);
                    out = new ObjectOutputStream(socket.getOutputStream());
                    out.flush();
                    in = new ObjectInputStream(socket.getInputStream());
                    clientLoop();
                } catch (Exception e) {
                    final String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                    SwingUtilities.invokeLater(() -> game.onConnectionFailed(msg));
                    close();
                }
            }, "MP-Connect");
            clientThread.start();
        }

        private void clientLoop() {
            try {
                while (running && socket != null && !socket.isClosed()) {
                    Object obj = in.readObject();
                    processFromServer(obj);
                }
            } catch (Exception e) {
                if (running) SwingUtilities.invokeLater(() -> game.onRemoteChat("[MP] Соединение потеряно"));
            }
        }

        private void processFromServer(Object obj) {
            if (obj instanceof MonsterSpawnPacket m) {
                SwingUtilities.invokeLater(() -> {
                    Monster monster = new Monster(m.x, m.y, m.type);
                    monster.mpId = m.id;
                    monster.hp = m.hp;
                    monster.maxHp = m.maxHp;
                    monster.isBoss = m.isBoss;
                    monster.bossType = m.bossType;
                    game.apiMonsters().add(monster);
                });
                return;
            }
            if (obj instanceof MonsterSyncPacket m) {
                SwingUtilities.invokeLater(() -> {
                    Monster found = null;
                    for (Monster monster : game.apiMonsters()) {
                        if (monster.mpId == m.id) { found = monster; break; }
                    }
                    if (found == null && !m.dead) {
                        Monster monster = new Monster(m.x, m.y, m.type);
                        monster.mpId = m.id;
                        monster.isBoss = m.isBoss;
                        monster.bossType = m.bossType;
                        game.apiMonsters().add(monster);
                        found = monster;
                    }
                    if (found != null) {
                        found.x = m.x; found.y = m.y;
                        found.hp = m.hp; found.maxHp = m.maxHp;
                        found.dead = m.dead;
                    }
                });
                return;
            }
            if (obj instanceof TimeSyncPacket t) {
                SwingUtilities.invokeLater(() -> game.apiSetGameTime(t.gameTime));
                return;
            }
            if (obj instanceof MonsterDamagePacket d) {
                SwingUtilities.invokeLater(() -> {
                    for (Monster m : game.apiMonsters()) {
                        if (m.mpId == d.id) {
                            m.hp -= d.dmg;
                            if (m.hp <= 0) m.dead = true;
                            break;
                        }
                    }
                });
                return;
            }
            if (obj instanceof AssignIdPacket a) {
                game.myPlayerId = a.playerId;
                SwingUtilities.invokeLater(() -> game.onRemoteChat("[MP] Твой ID: " + a.playerId));
            } else if (obj instanceof WorldSyncPacket wsp) {
                SwingUtilities.invokeLater(() -> game.onWorldReceived(wsp.world, wsp.spawnX, wsp.spawnY));
            } else if (obj instanceof PlayerUpdatePacket p) {
                if (p.playerId == game.myPlayerId) return; // себя не рисуем
                SwingUtilities.invokeLater(() -> applyRemotePlayer(p));
            } else if (obj instanceof ChatPacket c) {
                SwingUtilities.invokeLater(() -> game.onRemoteChat(c.text));
            } else if (obj instanceof BlockChangePacket b) {
                SwingUtilities.invokeLater(() -> game.onRemoteBlockChange(b.x, b.y, b.block));
            } else if (obj instanceof BgChangePacket b) {
                SwingUtilities.invokeLater(() -> game.onRemoteBgChange(b.x, b.y, b.block));
            } else if (obj instanceof DamagePacket d) {
                if (d.targetId == game.myPlayerId) {
                    SwingUtilities.invokeLater(() -> game.onRemoteDamage(d.dmg));
                }
            } else if (obj instanceof PlayerJoinPacket j) {
                SwingUtilities.invokeLater(() -> {
                    if (j.playerId == game.myPlayerId) return;
                    boolean exists = false;
                    for (RemotePlayer r : game.getRemotePlayers()) if (r.id == j.playerId) { exists = true; break; }
                    if (!exists) {
                        RemotePlayer rp = new RemotePlayer(j.playerId, game.getPlayer().x, game.getPlayer().y);
                        rp.name = j.name;
                        game.getRemotePlayers().add(rp);
                    }
                });
            } else if (obj instanceof PlayerLeavePacket l) {
                SwingUtilities.invokeLater(() -> game.getRemotePlayers().removeIf(r -> r.id == l.playerId));
            }
        }

        private void applyRemotePlayer(PlayerUpdatePacket p) {
            if (p.playerId == game.myPlayerId) return;
            RemotePlayer rp = null;
            for (RemotePlayer r : game.getRemotePlayers()) if (r.id == p.playerId) { rp = r; break; }
            if (rp == null) { rp = new RemotePlayer(p.playerId, p.x, p.y); game.getRemotePlayers().add(rp); }
            rp.updatePosition(p.x, p.y, p.facing);
        }

        // ============ TICK ============
        private int tickCounter = 0;
        void tick(Player player) {
            if (!running || player == null) return;
            if (++tickCounter % 3 != 0) return;

            PlayerUpdatePacket p = new PlayerUpdatePacket();
            p.playerId = host ? 0 : game.myPlayerId;
            p.x = player.x; p.y = player.y; p.facing = player.facing;
            send(p);

            if (host && tickCounter % 30 == 0) {
                TimeSyncPacket tp = new TimeSyncPacket();
                tp.gameTime = game.apiGameTime();
                send(tp);
            }

            if (host && tickCounter % 6 == 0) {
                for (Monster m : game.apiMonsters()) {
                    MonsterSyncPacket mp = new MonsterSyncPacket();
                    mp.id = m.mpId;
                    mp.type = m.type;
                    mp.x = m.x; mp.y = m.y;
                    mp.hp = m.hp; mp.maxHp = m.maxHp;
                    mp.dead = m.dead;
                    mp.isBoss = m.isBoss;
                    mp.bossType = m.bossType;
                    send(mp);
                }
            }
        }
        void updateRemotePlayers(List<RemotePlayer> rps) { for (RemotePlayer rp : rps) rp.tick(); }
        void sendChat(String text) { ChatPacket c = new ChatPacket(); c.text = text; send(c); }
        void sendBlockChange(int x, int y, int block) { BlockChangePacket b = new BlockChangePacket(); b.x = x; b.y = y; b.block = block; send(b); }
        void sendBgChange(int x, int y, int block) { BgChangePacket b = new BgChangePacket(); b.x = x; b.y = y; b.block = block; send(b); }
        void sendDamage(int targetId, int dmg) { DamagePacket d = new DamagePacket(); d.targetId = targetId; d.dmg = dmg; send(d); }

        private void send(Object packet) {
            if (!running) return;
            try {
                if (host) {
                    broadcastToAll(packet, -1);
                } else if (out != null) {
                    synchronized (out) { out.writeObject(packet); out.flush(); out.reset(); }
                }
            } catch (Exception e) {}
        }

        private void broadcastToAll(Object packet, int exceptId) {
            for (var e : clientOuts.entrySet()) {
                if (e.getKey() == exceptId) continue;
                try {
                    ObjectOutputStream oos = e.getValue();
                    synchronized (oos) { oos.writeObject(packet); oos.flush(); oos.reset(); }
                } catch (Exception ignored) {}
            }
        }

        void close() {
            running = false;
            try { if (serverSocket != null) serverSocket.close(); } catch (Exception ignored) {}
            try { if (socket != null) socket.close(); } catch (Exception ignored) {}
            for (Socket s : clients.values()) try { s.close(); } catch (Exception ignored) {}
            clients.clear(); clientOuts.clear(); clientIns.clear();
        }
    }

    // ==================== ПАКЕТЫ ====================
    static class WorldSyncPacket implements Serializable { private static final long serialVersionUID = 1L; World world; double spawnX, spawnY; CompoundTag nbt; }
    static class PlayerUpdatePacket implements Serializable {
            private static final long serialVersionUID = 1L;
            int playerId; double x, y; int facing;
        }
    static class ChatPacket implements Serializable { private static final long serialVersionUID = 1L; String text; }
    static class BlockChangePacket implements Serializable { private static final long serialVersionUID = 1L; int x, y, block; }
    static class BgChangePacket implements Serializable { private static final long serialVersionUID = 1L; int x, y, block; }
    static class DamagePacket implements Serializable { private static final long serialVersionUID = 1L; int targetId, dmg; }
    static class PlayerJoinPacket implements Serializable {
        private static final long serialVersionUID = 1L;
        int playerId;
        String name;
    }
    static class PlayerLeavePacket implements Serializable {
        private static final long serialVersionUID = 1L;
        int playerId;
    }
    static class AssignIdPacket implements Serializable {
        private static final long serialVersionUID = 1L;
        int playerId;
    }

    // ==================== ACHIEVEMENT / FLOATINGTEXT / CHATMESSAGE / WORLDSAVE ====================
    static class Achievement { String id, title, description; boolean unlocked = false; Achievement(String id, String title, String desc) { this.id = id; this.title = title; this.description = desc; } }
    static class FloatingText { String text; double x, y; Color color; int life = 70; FloatingText(String t, double x, double y, Color c) { this.text = t; this.x = x; this.y = y; this.color = c; } }
    static class DroppedItem {
        ItemStack stack;
        double x, y, vx, vy;
        int lifetime = 20 * 60 * 5;   // 5 минут
        int pickupDelay = 20;          // 1 сек — не подбирается сразу
        boolean onGround = false;
        DroppedItem(ItemStack s, double x, double y, double vx, double vy) {
            this.stack = s; this.x = x; this.y = y; this.vx = vx; this.vy = vy;
        }
        void tick(World world) {
            if (lifetime > 0) lifetime--;
            if (pickupDelay > 0) pickupDelay--;
            if (!onGround) {
                vy += 0.5;
                if (vy > 15) vy = 15;
            }
            vx *= 0.92;
            if (Math.abs(vx) < 0.05) vx = 0;
            moveX(vx, world);
            moveY(vy, world);
        }
        void moveX(double dx, World world) {
            if (dx == 0) return;
            x += dx;
            int top = (int) (y / TILE), bottom = (int) ((y + 12) / TILE);
            if (dx > 0) {
                int right = (int) ((x + 12) / TILE);
                for (int ty = top; ty <= bottom; ty++) if (world.isSolid(right, ty)) { x = right * TILE - 12; vx = 0; break; }
            } else {
                int left = (int) (x / TILE);
                for (int ty = top; ty <= bottom; ty++) if (world.isSolid(left, ty)) { x = (left + 1) * TILE; vx = 0; break; }
            }
        }
        void moveY(double dy, World world) {
            if (dy == 0) return;
            y += dy;
            int left = (int) (x / TILE), right = (int) ((x + 12) / TILE);
            if (dy > 0) {
                int bottom = (int) ((y + 12) / TILE);
                for (int tx = left; tx <= right; tx++) if (world.isSolid(tx, bottom)) { y = bottom * TILE - 12; vy = 0; onGround = true; return; }
                onGround = false;
            } else {
                int top = (int) (y / TILE);
                for (int tx = left; tx <= right; tx++) if (world.isSolid(tx, top)) { y = (top + 1) * TILE; vy = 0; return; }
            }
        }
        void draw(Graphics2D g, int camX, int camY) {
            int px = (int) (x - camX), py = (int) (y - camY);
            int bob = (int) (Math.sin(System.currentTimeMillis() * 0.005 + x) * 2);
            g.drawImage(Textures.get(stack.id), px, py + bob, 16, 16, null);
        }
    }
    static class MonsterSyncPacket implements Serializable {
        private static final long serialVersionUID = 1L;
        int id, type;
        double x, y;
        double hp, maxHp;
        boolean dead, isBoss;
        int bossType;
    }

    static class MonsterSpawnPacket implements Serializable {
        private static final long serialVersionUID = 1L;
        int id, type;
        double x, y;
        double hp, maxHp;
        boolean isBoss;
        int bossType;
    }

    static class MonsterDamagePacket implements Serializable {
        private static final long serialVersionUID = 1L;
        int id;
        double dmg;
    }

    static class TimeSyncPacket implements Serializable {
        private static final long serialVersionUID = 1L;
        long gameTime;
    }
    // ==================== SCOREBOARD ====================
        static final class Scoreboard {
            private static final Map<String, Map<String, Integer>> scores = new LinkedHashMap<>();
            static void addObjective(String n) { scores.putIfAbsent(n, new LinkedHashMap<>()); }
            static Set<String> objectives() { return scores.keySet(); }
            static void setScore(String t, String o, int v) { scores.computeIfAbsent(o, k -> new LinkedHashMap<>()).put(t, v); }
            static void addScore(String t, String o, int d) { setScore(t, o, getScore(t, o) + d); }
            static int getScore(String t, String o) { return scores.getOrDefault(o, Map.of()).getOrDefault(t, 0); }
        }

        // ==================== BOSSBAR ====================
        static final class BossBar {
            static final class Bar { String id, name = ""; int value = 100, max = 100; boolean visible = true; }
            private static final Map<String, Bar> bars = new LinkedHashMap<>();
            static void create(String id) { Bar b = new Bar(); b.id = id; bars.put(id, b); }
            static void remove(String id) { bars.remove(id); }
            static void setName(String id, String n) { Bar b = bars.get(id); if (b != null) b.name = n; }
            static void setValue(String id, int v) { Bar b = bars.get(id); if (b != null) b.value = Math.max(0, Math.min(b.max, v)); }
            static Collection<Bar> all() { return bars.values(); }
        }

        // ==================== FUNC REGISTRY ====================
        static final class FuncRegistry {
            private static final Map<String, List<String>> funcs = new LinkedHashMap<>();
            static void loadFromDatapack(File dpDir) {
                funcs.clear();

                // ==================== ФУНКЦИИ ====================
                File dir = new File(dpDir, "data/terrariamini/functions");
                File[] files = dir.listFiles((d, n) -> n.endsWith(".json"));
                if (files != null) {
                    for (File f : files) {
                        try {
                            String c = java.nio.file.Files.readString(f.toPath());
                            int s = c.indexOf('['), e = c.lastIndexOf(']');
                            if (s < 0 || e < 0) continue;
                            List<String> cmds = new ArrayList<>();
                            for (String p : c.substring(s + 1, e).split("\",\\s*\""))
                                cmds.add(p.replace("\"", "").trim());
                            funcs.put(f.getName().replace(".json", ""), cmds);
                        } catch (Exception ignored) {}
                    }
                }

                // ==================== ДАНЖИ ====================
                File dungeonsDir = new File(dpDir, "data/terrariamini/dungeons");
                File[] dungeonFiles = dungeonsDir.listFiles((d, n) -> n.endsWith(".json"));
                if (dungeonFiles != null) {
                    for (File f : dungeonFiles) {
                        try {
                            String content = java.nio.file.Files.readString(f.toPath());
                            DungeonRegistry.loadFromJson(content);
                            System.out.println("[Датапак] Загружен данж: " + f.getName());
                        } catch (Exception ex) {
                            System.out.println("[Датапак] Ошибка данжа " + f.getName() + ": " + ex.getMessage());
                        }
                    }
                }

                // ==================== ЛОГ ====================
                System.out.println("[Датапак] Функций: " + funcs.size() + ", типов данжей: " + DungeonRegistry.types.size());
            }
            static void run(String name, GameContext ctx) {
                List<String> cmds = funcs.get(name);
                if (cmds == null) { ctx.chat("§cФункция не найдена: " + name); return; }
                for (String cmd : cmds) {
                    try { ctx.execute(cmd); } catch (Exception e) { ctx.chat("§c" + e.getMessage()); }
                }
            }
            static Set<String> names() { return funcs.keySet(); }
        }

        // ==================== COMMAND COMPLETER ====================
        static final class CommandCompleter {
            private static final Map<String, List<String>> HINTS = new LinkedHashMap<>();
            static {
                HINTS.put("give", List.of("<item>", "[count]"));
                HINTS.put("data", List.of("get", "merge", "entity", "block"));
                HINTS.put("scoreboard", List.of("objectives", "players"));
                HINTS.put("bossbar", List.of("add", "remove", "set"));
                HINTS.put("summon", List.of("<entity>", "[x]", "[y]"));
                HINTS.put("effect", List.of("give", "clear", "<effect>", "[duration]", "[amp]"));
                HINTS.put("func", List.of("<function>"));
                HINTS.put("slotreplace", List.of("<slot>", "<item>", "[count]"));
                HINTS.put("opengui", List.of("inventory","creative","chest","furnace","villager","settings"));
                HINTS.put("tp", List.of("<x>", "<y>"));
                HINTS.put("time", List.of("day", "night"));
                HINTS.put("weather", List.of("clear", "rain"));
                HINTS.put("biome", List.of("forest","desert","snow","jungle","corruption","hell"));
                HINTS.put("gamemode", List.of("survival", "creative"));
                HINTS.put("xp", List.of("<amount>"));
                HINTS.put("unlock", List.of("all"));
            }
            static List<String> complete(String input) {
                if (!input.startsWith("/")) return List.of();
                String[] parts = input.substring(1).split("\\s+", -1);
                if (parts.length <= 1) {
                    String p = parts[0].toLowerCase();
                    List<String> out = new ArrayList<>();
                    for (String c : HINTS.keySet()) if (c.startsWith(p)) out.add("/" + c);
                    for (String c : ModManager.Commands.names()) if (c.startsWith(p)) out.add("/" + c);
                    Collections.sort(out);
                    return out;
                }
                String cmd = parts[0].toLowerCase();
                List<String> hints = HINTS.get(cmd);
                List<String> dyn = List.of();
                if (hints != null) {
                    int i = parts.length - 2;
                    if (i < hints.size()) dyn = expand(hints.get(i));
                } else {
                    ModManager.ModRegistry.CommandHandler h = ModManager.Commands.get(cmd);
                    if (h != null) dyn = h.complete(null, parts);
                }
                String cur = parts[parts.length - 1].toLowerCase();
                List<String> out = new ArrayList<>();
                for (String d : dyn) if (d.toLowerCase().startsWith(cur)) out.add(d);
                return out;
            }
            private static List<String> expand(String token) {
                if (token.startsWith("<") && token.endsWith(">")) {
                    switch (token.substring(1, token.length() - 1)) {
                        case "item": return ModManager.Items.all().stream().map(d -> d.key).toList();
                        case "entity": return List.of("zombie","slime","skeleton","cow","pig","chicken","slime_boss","eye","skeleton_boss","hell_boss");
                        case "effect": return List.of("speed","strength","regen","night_vision","fire_resist","haste");
                        case "function": return new ArrayList<>(FuncRegistry.names());
                        case "slot": return java.util.stream.IntStream.range(0, 36).mapToObj(String::valueOf).toList();
                        case "amount": return List.of("10","50","100","500","1000");
                        default: return List.of();
                    }
                }
                return List.of(token);
            }
        }

        // ==================== SERVER LIST ====================
        static final class ServerList {
            static final class Entry implements Serializable {
                private static final long serialVersionUID = 1L;
                String name, address; int port = 25565; long lastPlayed;
                Entry(String n, String a, int p) { name = n; address = a; port = p; lastPlayed = System.currentTimeMillis(); }
            }
            private static final File FILE = new File("servers.dat");
            static List<Entry> load() {
                if (!FILE.exists()) return new ArrayList<>();
                try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(FILE))) {
                    return (List<Entry>) in.readObject();
                } catch (Exception e) { return new ArrayList<>(); }
            }
            static void save(List<Entry> servers) {
                try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(FILE))) {
                    out.writeObject(servers);
                } catch (Exception ignored) {}
            }
        }
    static class ChatMessage { String text; Color color; long time; ChatMessage(String t, Color c, long time) { this.text = t; this.color = c; this.time = time; } }
    static class WorldSave { File file; String name; long size; String dateStr; int sizeW, sizeH; File folder; }

    // ==================== DATAPACK ====================
    static class DataPack implements Serializable {
        String name;
        DataPackZip.Gamerules gamerules;
        File file;
        double treeDensity = 0.09;
        double oreDensity = 1.0;
        int caveCount = 18;
        int villageCount = 2;
        int mineCount = 2;
        int templeCount = 1;
        int ruinCount = 2;
        int mountainCount = 3;
        int riverCount = 2;
        boolean allowSnow = true;
        boolean allowDesert = true;
        boolean allowMountains = true;
        private static final long serialVersionUID = 1L;

        static DataPack load(File f) {
            DataPack dp = new DataPack();
            dp.file = f;
            dp.name = f.getName().replace(".json", "");
            try {
                String content = new String(java.nio.file.Files.readAllBytes(f.toPath()));
                dp.treeDensity = parseDouble(content, "treeDensity", dp.treeDensity);
                dp.oreDensity = parseDouble(content, "oreDensity", dp.oreDensity);
                dp.caveCount = (int) parseDouble(content, "caveCount", dp.caveCount);
                dp.villageCount = (int) parseDouble(content, "villageCount", dp.villageCount);
                dp.mineCount = (int) parseDouble(content, "mineCount", dp.mineCount);
                dp.templeCount = (int) parseDouble(content, "templeCount", dp.templeCount);
                dp.ruinCount = (int) parseDouble(content, "ruinCount", dp.ruinCount);
                dp.mountainCount = (int) parseDouble(content, "mountainCount", dp.mountainCount);
                dp.riverCount = (int) parseDouble(content, "riverCount", dp.riverCount);
                dp.allowSnow = parseBool(content, "allowSnow", dp.allowSnow);
                dp.allowDesert = parseBool(content, "allowDesert", dp.allowDesert);
                dp.allowMountains = parseBool(content, "allowMountains", dp.allowMountains);
            } catch (Exception e) { e.printStackTrace(); }
            return dp;
        }

        private static double parseDouble(String s, String key, double def) {
            try {
                int i = s.indexOf("\"" + key + "\"");
                if (i < 0) return def;
                int colon = s.indexOf(':', i);
                int end = s.indexOf(',', colon);
                if (end < 0) end = s.indexOf('}', colon);
                return Double.parseDouble(s.substring(colon + 1, end).trim());
            } catch (Exception e) { return def; }
        }

        private static boolean parseBool(String s, String key, boolean def) {
            try {
                int i = s.indexOf("\"" + key + "\"");
                if (i < 0) return def;
                int colon = s.indexOf(':', i);
                int end = s.indexOf(',', colon);
                if (end < 0) end = s.indexOf('}', colon);
                return Boolean.parseBoolean(s.substring(colon + 1, end).trim());
            } catch (Exception e) { return def; }
        }

        static void saveDefault(File f) {
            try {
                f.getParentFile().mkdirs();
                String json = "{\n"
                    + "  \"treeDensity\": 0.09,\n  \"oreDensity\": 1.0,\n  \"caveCount\": 18,\n"
                    + "  \"villageCount\": 2,\n  \"mineCount\": 2,\n  \"templeCount\": 1,\n"
                    + "  \"ruinCount\": 2,\n  \"mountainCount\": 3,\n  \"riverCount\": 2,\n"
                    + "  \"allowSnow\": true,\n  \"allowDesert\": true,\n  \"allowMountains\": true\n}\n";
                java.nio.file.Files.write(f.toPath(), json.getBytes());
            } catch (Exception e) { e.printStackTrace(); }
        }
    }

    // ==================== SOUND ====================
    static class Sound {
        public static final int CLICK = 0, MINE = 1, HIT = 2, HURT = 3, TRADE = 4, ACHIEVEMENT = 5, DEATH = 6, START = 7;
        private static boolean enabled = true;
        private static Map<Integer, byte[]> cache = new HashMap<>();
        static void init() {
            try {
                AudioFormat fmt = new AudioFormat(44100, 16, 1, true, false);
                DataLine.Info info = new DataLine.Info(SourceDataLine.class, fmt);
                if (!AudioSystem.isLineSupported(info)) enabled = false;
            } catch (Exception e) { enabled = false; }
        }

        private static final java.util.concurrent.ExecutorService POOL =
            java.util.concurrent.Executors.newFixedThreadPool(2);
        private static javax.sound.sampled.Clip clickClip;
        private static final Object clickLock = new Object();

        public static void play(final int soundId) {
            if (!enabled) return;

            // CLICK — через Clip (мгновенно после первого клика)
            if (soundId == CLICK) {
                synchronized (clickLock) {
                    try {
                        if (clickClip == null) {
                            byte[] data = cache.get(CLICK);
                            if (data == null) { data = generate(CLICK); cache.put(CLICK, data); }
                            AudioFormat fmt = new AudioFormat(44100, 16, 1, true, false);
                            clickClip = AudioSystem.getClip();
                            clickClip.open(fmt, data, 0, data.length);
                        }
                        clickClip.stop();
                        clickClip.setFramePosition(0);
                        clickClip.start();
                    } catch (Exception ignored) {}
                }
                return;
            }

            // Остальные звуки — через пул из 2 потоков
            POOL.submit(() -> {
                try {
                    byte[] data = cache.get(soundId);
                    if (data == null) { data = generate(soundId); cache.put(soundId, data); }
                    AudioFormat fmt = new AudioFormat(44100, 16, 1, true, false);
                    SourceDataLine line = (SourceDataLine) AudioSystem.getLine(new DataLine.Info(SourceDataLine.class, fmt));
                    line.open(fmt); line.start();
                    line.write(data, 0, data.length);
                    line.drain(); line.close();
                } catch (Exception ignored) {}
            });
        }
                private static byte[] generate(int soundId) {
            final int SR = 44100;
            double dur;
            double baseFreq;
            int waveform; // 0=sin, 1=soft-noise, 2=square
            double vol;
            switch (soundId) {
                case CLICK: dur = 0.05; baseFreq = 700;  waveform = 0; vol = 0.18; break;
                case MINE:  dur = 0.10; baseFreq = 160;  waveform = 1; vol = 0.22; break;
                case HIT:   dur = 0.08; baseFreq = 130;  waveform = 1; vol = 0.20; break;
                case HURT:  dur = 0.20; baseFreq = 110;  waveform = 0; vol = 0.25; break;
                case TRADE: dur = 0.30; baseFreq = 660;  waveform = 0; vol = 0.20; break;
                case ACHIEVEMENT: dur = 0.50; baseFreq = 880; waveform = 0; vol = 0.22; break;
                case DEATH: dur = 0.80; baseFreq = 90;   waveform = 0; vol = 0.22; break;
                case START: dur = 0.40; baseFreq = 440;  waveform = 0; vol = 0.20; break;
                default:    dur = 0.10; baseFreq = 440;  waveform = 0; vol = 0.18;
            }

            int n = (int) (SR * dur);
            float[] mix = new float[n];

            // ---- огибающая: плавный attack + release (без щелчков) ----
            int attack  = Math.max(1, (int) (SR * 0.008));
            int release = Math.max(1, (int) (SR * 0.08));
            int sustainEnd = Math.max(attack + 1, n - release);

            for (int i = 0; i < n; i++) {
                double t = i / (double) SR;
                double env;
                if (i < attack) env = i / (double) attack;
                else if (i >= sustainEnd) env = (n - i) / (double) release;
                else env = 1.0;
                env *= Math.exp(-1.2 * t); // мягкое затухание

                double v;
                if (waveform == 0) {
                    // синус + лёгкая вторая гармоника (без резкого 3-го)
                    v = Math.sin(2 * Math.PI * baseFreq * t)
                      + 0.18 * Math.sin(2 * Math.PI * 2 * baseFreq * t);
                } else if (waveform == 1) {
                    // «шум» — фильтрованный через скользящее среднее
                    double raw = (Math.random() * 2 - 1);
                    double prev = i > 0 ? mix[i - 1] : 0;
                    v = 0.35 * raw + 0.65 * prev; // низкочастотный фильтр, убирает «шипение»
                } else {
                    v = Math.signum(Math.sin(2 * Math.PI * baseFreq * t)) * 0.5;
                }
                mix[i] = (float) (v * env * vol);
            }

            // ---- простой low-pass фильтр (сглаживает пики) ----
            for (int i = 1; i < n; i++) {
                mix[i] = mix[i] * 0.7f + mix[i - 1] * 0.3f;
            }

            // ---- лёгкий реверб (10 мс) для «мягкости» ----
            int rev = (int) (SR * 0.01);
            for (int i = rev; i < n; i++) mix[i] += mix[i - rev] * 0.15f;

            // ---- нормализация + soft clip (tanh с малой амплитудой) ----
            float peak = 0.0001f;
            for (float s : mix) peak = Math.max(peak, Math.abs(s));
            float norm = 0.6f / peak;

            byte[] buf = new byte[n * 2];
            for (int i = 0; i < n; i++) {
                float s = (float) Math.tanh(mix[i] * norm * 1.5);
                short sh = (short) (s * 12000); // было 8000 + tanh*1.2 — теперь тише и мягче
                buf[i * 2] = (byte) (sh & 0xFF);
                buf[i * 2 + 1] = (byte) ((sh >> 8) & 0xFF);
            }
            return buf;
        }
    }

    // ==================== MUSIC ====================
    static class Music {
        public static final int TRACK_MENU  = 0;
        public static final int TRACK_DAY   = 1;
        public static final int TRACK_NIGHT = 2;
        public static final int TRACK_BOSS  = 3;
        public static final int TRACK_HELL  = 4;

        private static volatile boolean playing = false;
        private static volatile boolean loop = false;
        private static volatile int currentTrack = -1;
        private static volatile float volume = 0.55f;
        private static Thread musicThread;
        private static SourceDataLine currentLine;

        public static void playMenuMusic() { play(TRACK_MENU); }

        public static synchronized void play(int track) {
            if (playing && currentTrack == track) return;
            stop();
            playing = true; loop = true; currentTrack = track;
            musicThread = new Thread(() -> {
                try {
                    AudioFormat fmt = new AudioFormat(44100, 16, 1, true, false);
                    DataLine.Info info = new DataLine.Info(SourceDataLine.class, fmt);
                    if (!AudioSystem.isLineSupported(info)) { playing = false; return; }
                    byte[] melody = generate(track);
                    while (loop && !Thread.currentThread().isInterrupted()) {
                        currentLine = (SourceDataLine) AudioSystem.getLine(info);
                        currentLine.open(fmt); currentLine.start();
                        int chunk = 4096;
                        for (int i = 0; i < melody.length && loop; i += chunk) {
                            int len = Math.min(chunk, melody.length - i);
                            currentLine.write(melody, i, len);
                        }
                        currentLine.drain(); currentLine.stop(); currentLine.close();
                        currentLine = null;
                    }
                } catch (Exception ignored) {}
                playing = false;
            }, "Music-Thread");
            musicThread.setDaemon(true);
            musicThread.start();
        }

        public static synchronized void stop() {
            loop = false;
            if (currentLine != null) {
                try { currentLine.stop(); } catch (Exception ignored) {}
                try { currentLine.flush(); } catch (Exception ignored) {}
            }
            if (musicThread != null) { musicThread.interrupt(); musicThread = null; }
            playing = false; currentTrack = -1;
        }

        public static void setVolume(float v) { volume = Math.max(0f, Math.min(1f, v)); }

        // ==================== ГЕНЕРАЦИЯ ====================
        private static byte[] generate(int track) {
            final int SR = 44100;
            double[][] chords;
            double[] melody;
            double bpm;
            switch (track) {
                case TRACK_NIGHT:
                    chords = new double[][]{
                        {220.00, 261.63, 329.63}, {174.61, 220.00, 261.63},
                        {261.63, 329.63, 392.00}, {196.00, 246.94, 293.66}
                    };
                    melody = new double[]{
                        440, 523.25, 587.33, 523.25, 440, 392, 349.23, 392,
                        523.25, 659.25, 587.33, 523.25, 440, 392, 349.23, 329.63,
                        440, 523.25, 587.33, 659.25, 587.33, 523.25, 440, 392,
                        349.23, 392, 440, 392, 349.23, 329.63, 293.66, 261.63
                    };
                    bpm = 70; break;
                case TRACK_BOSS:
                    chords = new double[][]{
                        {146.83, 174.61, 220.00}, {174.61, 220.00, 261.63},
                        {130.81, 164.81, 196.00}, {146.83, 174.61, 220.00}
                    };
                    melody = new double[]{
                        293.66, 349.23, 440, 349.23, 293.66, 261.63, 220, 261.63,
                        349.23, 440, 523.25, 440, 349.23, 293.66, 261.63, 220,
                        293.66, 349.23, 440, 523.25, 440, 349.23, 293.66, 261.63,
                        220, 261.63, 293.66, 261.63, 220, 196, 174.61, 164.81
                    };
                    bpm = 140; break;
                case TRACK_HELL:
                    chords = new double[][]{
                        {110.00, 130.81, 155.56}, {116.54, 138.59, 164.81},
                        {103.83, 123.47, 146.83}, {98.00, 116.54, 138.59}
                    };
                    melody = new double[]{
                        220, 233.08, 246.94, 233.08, 220, 207.65, 196, 207.65,
                        233.08, 246.94, 261.63, 246.94, 233.08, 220, 207.65, 196,
                        220, 233.08, 246.94, 261.63, 246.94, 233.08, 220, 207.65,
                        196, 207.65, 220, 207.65, 196, 185, 174.61, 164.81
                    };
                    bpm = 100; break;
                case TRACK_DAY:
                    chords = new double[][]{
                        {261.63, 329.63, 392.00}, {196.00, 246.94, 293.66},
                        {220.00, 261.63, 329.63}, {174.61, 220.00, 261.63}
                    };
                    melody = new double[]{
                        523.25, 587.33, 659.25, 587.33, 523.25, 440, 392, 440,
                        587.33, 659.25, 783.99, 659.25, 587.33, 523.25, 440, 392,
                        523.25, 659.25, 783.99, 659.25, 523.25, 440, 392, 440,
                        392, 440, 523.25, 440, 392, 349.23, 329.63, 293.66
                    };
                    bpm = 110; break;
                default: // TRACK_MENU
                    chords = new double[][]{
                        {261.63, 329.63, 392.00}, {196.00, 246.94, 293.66},
                        {220.00, 261.63, 329.63}, {174.61, 220.00, 261.63}
                    };
                    melody = new double[]{
                        523.25, 587.33, 659.25, 587.33, 523.25, 440, 392, 440,
                        659.25, 783.99, 880.00, 783.99, 659.25, 523.25, 440, 523.25,
                        523.25, 587.33, 659.25, 783.99, 659.25, 587.33, 523.25, 440,
                        440, 523.25, 587.33, 523.25, 440, 392, 349.23, 329.63
                    };
                    bpm = 90; break;
            }

            double beat = 60.0 / bpm;
            double chordDur = beat * 4;
            double noteDur = chordDur / 8;
            int chordSamples = (int) (SR * chordDur);
            int noteSamples = (int) (SR * noteDur);
            int total = chordSamples * chords.length;
            float[] mix = new float[total];

            // pad + арпеджио
            for (int c = 0; c < chords.length; c++) {
                int base = c * chordSamples;
                for (int n = 0; n < chords[c].length; n++) {
                    double f = chords[c][n];
                    double amp = 0.08 / (n + 1);
                    for (int i = 0; i < chordSamples; i++) {
                        double t = i / (double) SR;
                        double env = Math.min(1.0, i / (SR * 0.6)) * Math.min(1.0, (chordSamples - i) / (SR * 0.8));
                        double trem = 0.85 + 0.15 * Math.sin(2 * Math.PI * 2.0 * t);
                        double v = Math.sin(2 * Math.PI * f * t) + 0.2 * Math.sin(2 * Math.PI * 2 * f * t);
                        mix[base + i] += (float) (v * amp * env * trem);
                    }
                }
                int[] arp = {0, 1, 2, 1};
                for (int a = 0; a < 4; a++) {
                    double f = chords[c][arp[a]];
                    int start = base + a * (chordSamples / 4);
                    int len = chordSamples / 4;
                    for (int i = 0; i < len; i++) {
                        double t = i / (double) SR;
                        double env = Math.exp(-3.0 * i / (double) len);
                        double v = Math.sin(2 * Math.PI * f * t) + 0.3 * Math.sin(2 * Math.PI * 2 * f * t);
                        mix[start + i] += (float) (v * 0.07 * env);
                    }
                }
            }

            // мелодия-колокольчик
            for (int m = 0; m < melody.length; m++) {
                double f = melody[m];
                int c = m / 8, idx = m % 8;
                int base = c * chordSamples + idx * noteSamples;
                for (int i = 0; i < noteSamples && base + i < total; i++) {
                    double t = i / (double) SR;
                    double attack = Math.min(1.0, i / (SR * 0.005));
                    double decay = Math.exp(-6.0 * t);
                    double vib = 1.0 + 0.004 * Math.sin(2 * Math.PI * 5 * t);
                    double v = Math.sin(2 * Math.PI * f * vib * t)
                            + 0.35 * Math.sin(2 * Math.PI * 2 * f * vib * t)
                            + 0.12 * Math.sin(2 * Math.PI * 3 * f * vib * t);
                    mix[base + i] += (float) (v * 0.10 * attack * decay);
                }
            }

            // бас
            for (int c = 0; c < chords.length; c++) {
                double f = chords[c][0] * 0.5;
                int base = c * chordSamples;
                for (int i = 0; i < chordSamples; i++) {
                    double t = i / (double) SR;
                    double env = Math.min(1.0, i / (SR * 0.1)) * Math.min(1.0, (chordSamples - i) / (SR * 1.0));
                    double v = Math.sin(2 * Math.PI * f * t);
                    mix[base + i] += (float) (v * 0.13 * env);
                }
            }

            // хорус + реверб
            int chorusDelay = (int) (SR * 0.018);
            int rev1 = (int) (SR * 0.12);
            int rev2 = (int) (SR * 0.23);
            float[] wet = new float[total];
            float[] rev = new float[total];
            for (int i = 0; i < total; i++) {
                float v = mix[i];
                if (i >= chorusDelay) v += wet[i - chorusDelay] * 0.25f;
                wet[i] = v;
                float r = v;
                if (i >= rev1) r += rev[i - rev1] * 0.35f;
                if (i >= rev2) r += rev[i - rev2] * 0.20f;
                rev[i] = r;
            }

            byte[] out = new byte[total * 2];
            int fadeIn = (int) (SR * 1.5);
            int fadeOut = (int) (SR * 2.5);
            for (int i = 0; i < total; i++) {
                double s = rev[i];
                if (i < fadeIn) s *= i / (double) fadeIn;
                if (i > total - fadeOut) s *= (total - i) / (double) fadeOut;
                s = Math.tanh(s * 1.2) * volume;
                short sh = (short) (s * 32767 * 0.55);
                out[i * 2] = (byte) (sh & 0xFF);
                out[i * 2 + 1] = (byte) ((sh >> 8) & 0xFF);
            }
            return out;
        }
    }

    // ==================== TEXTURES ====================
    static class Textures {
        private static final Map<Integer, BufferedImage> cache = new HashMap<>();
        private static final int SIZE = TILE; // 32
        private static final int P = 2;       // 16x16 * 2 = 32

        public static void clearCache() { cache.clear(); }

        public static BufferedImage get(int block) {
            BufferedImage img = cache.get(block);
            if (img != null) return img;

            // 1) кастомная текстура от модов
            BufferedImage modTex = ModManager.getModBlockTexture(block);
            if (modTex != null) {
                cache.put(block, modTex);
                return modTex;
            }

            // 2) стандартная
            img = generate(block);
            cache.put(block, img);
            return img;
        }

        private static BufferedImage generate(int block) {
            BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

            switch (block) {
                case World.DIRT:     drawDirt(g); break;
                case World.STONE:    drawStone(g); break;
                case World.GRASS:    drawGrass(g); break;
                case World.SAND:     drawSand(g); break;
                case World.WOOD:     drawWood(g); break;
                case World.LEAVES:   drawLeaves(g); break;
                case World.PLANK:    drawPlank(g); break;
                case World.SNOW:     drawSnow(g); break;
                case World.ICE:      drawIce(g); break;
                case World.SANDSTONE:drawSandstone(g); break;
                case World.SNOW_PLANK:drawSnowPlank(g); break;

                case World.COAL:       drawOre(g, new Color(40,40,45), new Color(20,20,25)); break;
                case World.IRON:       drawOre(g, new Color(200,180,160), new Color(150,130,110)); break;
                case World.GOLD:       drawOre(g, new Color(255,220,70), new Color(200,160,20)); break;
                case World.DIAMOND:    drawOre(g, new Color(150,230,240), new Color(80,170,190)); break;
                case World.COPPER_ORE: drawOre(g, new Color(220,120,60), new Color(160,80,30)); break;
                case World.EMERALD:    drawOre(g, new Color(60,220,120), new Color(30,150,70)); break;

                case World.IRON_INGOT:   drawIngot(g, new Color(210,210,225), new Color(150,150,170), new Color(250,250,255)); break;
                case World.GOLD_INGOT:   drawIngot(g, new Color(255,220,70),  new Color(190,150,20), new Color(255,250,150)); break;
                case World.COPPER_INGOT: drawIngot(g, new Color(220,140,80),  new Color(160,90,40), new Color(250,180,120)); break;
                case World.DIAMOND_GEM:  drawGem(g, new Color(150,240,250)); break;
                case World.EMERALD_GEM:  drawGem(g, new Color(60,220,120));  break;
                case World.COAL_ITEM:    drawLump(g); break;
                case World.COIN_GOLD:    drawCoin(g); break;

                case World.HELLSTONE: drawHellstone(g); break;
                case World.ASH:       drawAsh(g); break;
                case World.OBSIDIAN:  drawObsidian(g); break;
                case World.DEMONITE:  drawOre(g, new Color(200,60,220), new Color(140,20,160)); break;

                case World.TORCH:     drawTorch(g); break;
                case World.LANTERN:   drawLantern(g); break;
                case World.GLASS:     drawGlass(g); break;
                case World.LADDER:    drawLadder(g); break;
                case World.BED:       drawBed(g); break;
                case World.SIGN:      drawSign(g); break;
                case World.BOOKSHELF: drawBookshelf(g); break;

                case World.CHEST:        drawChest(g); break;
                case World.BARREL:       drawBarrel(g); break;
                case World.CAULDRON:     drawCauldron(g); break;
                case World.FURNACE:      drawFurnace(g); break;
                case World.STONE_FURNACE:drawStoneFurnace(g); break;
                case World.WORKBENCH:
                case World.CRAFT_TABLE:  drawWorkbench(g); break;
                case World.BREWING_STAND:drawBrewingStand(g); break;

                case World.DOOR_CLOSED: drawDoor(g, true); break;
                case World.DOOR_OPEN:   drawDoor(g, false); break;
                case World.BG_STONE:    drawBgBlock(g, new Color(55,55,70), new Color(40,40,55)); break;
                case World.BG_DIRT:     drawBgBlock(g, new Color(80,55,30), new Color(55,35,20)); break;
                case World.BG_WOOD:     drawBgBlock(g, new Color(95,65,35), new Color(65,45,25)); break;
                case World.BG_PLANK:    drawBgBlock(g, new Color(125,90,55), new Color(85,60,35)); break;

                case World.SWORD_WOOD:   drawSword(g, new Color(170,120,75));  break;
                case World.SWORD_STONE:  drawSword(g, new Color(140,140,150)); break;
                case World.SWORD_COPPER: drawSword(g, new Color(200,120,60));  break;
                case World.SWORD_IRON:   drawSword(g, new Color(200,200,210)); break;
                case World.SWORD_DIAMOND:drawSword(g, new Color(150,240,250)); break;
                case World.PICK_WOOD:   drawPickaxe(g, new Color(170,120,75));  break;
                case World.PICK_STONE:  drawPickaxe(g, new Color(140,140,150)); break;
                case World.PICK_COPPER: drawPickaxe(g, new Color(200,120,60));  break;
                case World.PICK_IRON:   drawPickaxe(g, new Color(200,200,210)); break;
                case World.PICK_DIAMOND:drawPickaxe(g, new Color(150,240,250)); break;
                case World.AXE_WOOD:   drawAxe(g, new Color(170,120,75));  break;
                case World.AXE_STONE:  drawAxe(g, new Color(140,140,150)); break;
                case World.AXE_COPPER: drawAxe(g, new Color(200,120,60));  break;
                case World.AXE_IRON:   drawAxe(g, new Color(200,200,210)); break;
                case World.AXE_DIAMOND:drawAxe(g, new Color(150,240,250)); break;

                case World.STICK:  drawStick(g); break;
                case World.CLOCK:  drawClock(g); break;
                case World.FLASK:  drawFlask(g); break;

                case World.BUCKET_EMPTY: drawBucket(g, null); break;
                case World.BUCKET_WATER: drawBucket(g, new Color(60,130,230)); break;
                case World.BUCKET_LAVA:  drawBucket(g, new Color(255,90,20));  break;

                case World.WHEAT:        drawWheat(g); break;
                case World.WHEAT_ITEM:   drawWheatItem(g); break;
                case World.BREAD:        drawBread(g); break;
                case World.APPLE:        drawApple(g, new Color(220,40,40));  break;
                case World.GOLDEN_APPLE: drawApple(g, new Color(255,215,60)); break;
                case World.CARROT:       drawCarrot(g); break;
                case World.MEAT_RAW:     drawMeat(g, new Color(210,100,100)); break;
                case World.MEAT_COOKED:  drawMeat(g, new Color(150,80,40));   break;
                case World.MUSHROOM:     drawMushroom(g); break;
                case World.MUSHROOM_SOUP:drawBowl(g); break;
                case World.WOOL_ITEM:    drawWool(g); break;

                case World.POTION_HEAL:     drawPotion(g, new Color(255,60,60));  break;
                case World.POTION_STRENGTH: drawPotion(g, new Color(255,140,60)); break;
                case World.POTION_SPEED:    drawPotion(g, new Color(60,180,255)); break;
                case World.POTION_NIGHT:    drawPotion(g, new Color(120,60,200)); break;
                case World.POTION_REGEN:    drawPotion(g, new Color(120,255,120));break;
                case World.POTION_FIRE:     drawPotion(g, new Color(255,100,20)); break;

                case World.LEATHER_HELMET: case World.LEATHER_CHEST: case World.LEATHER_LEGS: case World.LEATHER_BOOTS:
                    drawArmor(g, new Color(140,90,50), getArmorPiece(block)); break;
                case World.COPPER_HELMET: case World.COPPER_CHEST: case World.COPPER_LEGS: case World.COPPER_BOOTS:
                    drawArmor(g, new Color(220,130,70), getArmorPiece(block)); break;
                case World.IRON_HELMET: case World.IRON_CHEST: case World.IRON_LEGS: case World.IRON_BOOTS:
                    drawArmor(g, new Color(210,210,225), getArmorPiece(block)); break;
                case World.GOLD_HELMET: case World.GOLD_CHEST: case World.GOLD_LEGS: case World.GOLD_BOOTS:
                    drawArmor(g, new Color(255,215,60), getArmorPiece(block)); break;
                case World.DIAMOND_HELMET: case World.DIAMOND_CHEST: case World.DIAMOND_LEGS: case World.DIAMOND_BOOTS:
                    drawArmor(g, new Color(150,240,250), getArmorPiece(block)); break;

                case World.DUNGEON_BRICK:        drawBrick(g, new Color(70,80,110)); break;
                case World.DUNGEON_BRICK_ICE:    drawBrick(g, new Color(120,180,220)); break;
                case World.DUNGEON_BRICK_HELL:   drawBrick(g, new Color(140,50,30)); break;
                case World.DUNGEON_BRICK_JUNGLE: drawBrick(g, new Color(60,130,70)); break;
                case World.DUNGEON_BRICK_DESERT: drawBrick(g, new Color(200,170,90)); break;

                default: drawStone(g); break;
            }
            g.dispose();
            return img;
        }

        // ==================== ХЕЛПЕРЫ ====================
        private static void drawPixelGrid(Graphics2D g, int[][] grid, Color[] palette) {
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    int c = grid[y][x];
                    if (c == 0) continue;
                    g.setColor(palette[c - 1]);
                    g.fillRect(x * P, y * P, P, P);
                }
            }
        }

        private static void drawBorder(Graphics2D g, Color c) {
            g.setColor(c);
            g.fillRect(0, 0, SIZE, 1);
            g.fillRect(0, SIZE - 1, SIZE, 1);
            g.fillRect(0, 0, 1, SIZE);
            g.fillRect(SIZE - 1, 0, 1, SIZE);
        }

        // ==================== БЛОКИ (ПАТТЕРНЫ) ====================
        private static void drawDirt(Graphics2D g) {
            Color[] pal = {new Color(120,80,45), new Color(150,105,65), new Color(85,55,30)};
            int[][] grid = {
                {1,1,2,1,1,1,3,1,1,2,1,1,1,3,1,1},
                {1,3,1,1,2,1,1,1,3,1,1,2,1,1,1,2},
                {2,1,1,3,1,1,2,1,1,1,3,1,1,2,1,1},
                {1,1,2,1,1,3,1,1,2,1,1,1,3,1,1,2},
                {1,2,1,1,1,1,3,2,1,1,2,1,1,1,3,1},
                {3,1,1,2,1,1,1,1,1,3,1,1,2,1,1,1},
                {1,1,3,1,2,1,1,1,2,1,1,3,1,1,2,1},
                {1,2,1,1,1,3,1,2,1,1,2,1,1,3,1,1},
                {2,1,1,1,2,1,1,1,3,1,1,1,2,1,1,3},
                {1,1,2,3,1,1,2,1,1,1,3,1,1,2,1,1},
                {1,3,1,1,1,2,1,1,3,2,1,1,1,1,2,1},
                {2,1,1,2,1,1,1,3,1,1,2,1,3,1,1,1},
                {1,1,3,1,1,2,1,1,1,2,1,1,1,2,1,3},
                {1,2,1,1,3,1,2,1,2,1,1,3,1,1,2,1},
                {3,1,1,2,1,1,1,3,1,1,2,1,1,1,3,1},
                {1,1,2,1,1,3,1,1,2,1,1,1,2,3,1,1}
            };
            drawPixelGrid(g, grid, pal);
        }

        private static void drawStone(Graphics2D g) {
            Color[] pal = {new Color(130,130,140), new Color(150,150,160), new Color(100,100,110)};
            int[][] grid = {
                {1,1,2,1,1,3,1,1,2,1,1,1,3,1,2,1},
                {1,2,1,1,2,1,1,2,1,1,3,1,1,2,1,1},
                {3,1,1,2,1,1,2,1,1,2,1,1,2,1,1,2},
                {1,1,2,1,1,3,1,1,2,1,1,3,1,1,2,1},
                {1,3,1,1,2,1,1,2,1,1,2,1,1,3,1,1},
                {2,1,1,2,1,1,3,1,1,2,1,1,2,1,1,3},
                {1,1,3,1,1,2,1,1,2,1,1,2,1,1,2,1},
                {1,2,1,1,3,1,1,2,1,1,3,1,1,2,1,1},
                {3,1,1,2,1,1,2,1,1,2,1,1,3,1,1,2},
                {1,1,2,1,1,3,1,1,3,1,1,2,1,1,2,1},
                {1,2,1,1,2,1,1,2,1,1,2,1,1,3,1,1},
                {2,1,1,3,1,1,3,1,1,3,1,1,2,1,1,2},
                {1,1,2,1,1,2,1,1,2,1,1,2,1,1,2,1},
                {1,3,1,1,2,1,1,3,1,1,2,1,1,2,1,1},
                {2,1,1,2,1,1,2,1,1,2,1,1,3,1,1,2},
                {1,1,3,1,1,3,1,1,3,1,1,3,1,1,3,1}
            };
            drawPixelGrid(g, grid, pal);
            // Трещины
            g.setColor(new Color(70,70,80));
            g.fillRect(5*P, 3*P, P, 3*P);
            g.fillRect(10*P, 9*P, P, 4*P);
            g.fillRect(12*P, 4*P, 2*P, P);
        }

        private static void drawGrass(Graphics2D g) {
            Color[] pal = {new Color(120,80,45), new Color(85,55,30), new Color(70,160,70), new Color(100,200,100)};
            int[][] grid = {
                {3,3,2,3,3,3,2,3,3,3,2,3,3,3,3,2},
                {2,3,3,3,2,3,3,3,3,2,3,3,3,2,3,3},
                {3,3,2,3,3,3,3,2,3,3,3,3,2,3,3,3},
                {1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1},
                {1,2,1,1,1,2,1,1,1,1,2,1,1,1,1,2},
                {1,1,1,2,1,1,1,2,1,1,1,1,2,1,1,1},
                {2,1,1,1,1,1,2,1,1,1,2,1,1,1,2,1},
                {1,1,2,1,1,1,1,1,2,1,1,1,1,2,1,1},
                {1,2,1,1,2,1,1,2,1,1,2,1,1,1,1,2},
                {1,1,1,2,1,1,1,1,1,2,1,1,2,1,1,1},
                {2,1,1,1,1,2,1,1,1,1,1,2,1,1,2,1},
                {1,1,2,1,1,1,1,2,1,1,1,1,2,1,1,1},
                {1,2,1,1,2,1,1,1,2,1,2,1,1,1,1,2},
                {2,1,1,2,1,1,2,1,1,1,1,2,1,1,2,1},
                {1,1,2,1,1,2,1,1,2,1,2,1,1,2,1,1},
                {1,2,1,1,1,1,2,1,1,2,1,1,2,1,1,2}
            };
            drawPixelGrid(g, grid, pal);
        }

        private static void drawSand(Graphics2D g) {
            Color[] pal = {new Color(230,210,130), new Color(255,235,170), new Color(200,180,95)};
            int[][] grid = {
                {1,1,2,1,1,1,3,1,1,2,1,1,1,3,1,1},
                {1,3,1,1,2,1,1,1,3,1,1,2,1,1,1,2},
                {2,1,1,3,1,1,2,1,1,1,3,1,1,2,1,1},
                {1,1,2,1,1,3,1,1,2,1,1,1,3,1,1,2},
                {1,2,1,1,1,1,3,2,1,1,2,1,1,1,3,1},
                {3,1,1,2,1,1,1,1,1,3,1,1,2,1,1,1},
                {1,1,3,1,2,1,1,1,2,1,1,3,1,1,2,1},
                {1,2,1,1,1,3,1,2,1,1,2,1,1,3,1,1},
                {2,1,1,1,2,1,1,1,3,1,1,1,2,1,1,3},
                {1,1,2,3,1,1,2,1,1,1,3,1,1,2,1,1},
                {1,3,1,1,1,2,1,1,3,2,1,1,1,1,2,1},
                {2,1,1,2,1,1,1,3,1,1,2,1,3,1,1,1},
                {1,1,3,1,1,2,1,1,1,2,1,1,1,2,1,3},
                {1,2,1,1,3,1,2,1,2,1,1,3,1,1,2,1},
                {3,1,1,2,1,1,1,3,1,1,2,1,1,1,3,1},
                {1,1,2,1,1,3,1,1,2,1,1,1,2,3,1,1}
            };
            drawPixelGrid(g, grid, pal);
        }

        private static void drawWood(Graphics2D g) {
            Color[] pal = {new Color(140,95,55), new Color(170,125,80), new Color(100,65,35)};
            int[][] grid = new int[16][16];
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    if (x % 4 == 0) grid[y][x] = 3;
                    else if ((x + y) % 3 == 0) grid[y][x] = 2;
                    else grid[y][x] = 1;
                }
            }
            drawPixelGrid(g, grid, pal);
        }

        private static void drawLeaves(Graphics2D g) {
            Color[] pal = {new Color(55,135,55), new Color(90,185,90), new Color(30,90,30)};
            int[][] grid = {
                {1,1,2,1,1,1,3,1,1,2,1,1,1,3,1,1},
                {1,3,1,1,2,1,1,1,3,1,1,2,1,1,1,2},
                {2,1,1,3,1,1,2,1,1,1,3,1,1,2,1,1},
                {1,1,2,1,1,3,1,1,2,1,1,1,3,1,1,2},
                {1,2,1,1,1,1,3,2,1,1,2,1,1,1,3,1},
                {3,1,1,2,1,1,1,1,1,3,1,1,2,1,1,1},
                {1,1,3,1,2,1,1,1,2,1,1,3,1,1,2,1},
                {1,2,1,1,1,3,1,2,1,1,2,1,1,3,1,1},
                {2,1,1,1,2,1,1,1,3,1,1,1,2,1,1,3},
                {1,1,2,3,1,1,2,1,1,1,3,1,1,2,1,1},
                {1,3,1,1,1,2,1,1,3,2,1,1,1,1,2,1},
                {2,1,1,2,1,1,1,3,1,1,2,1,3,1,1,1},
                {1,1,3,1,1,2,1,1,1,2,1,1,1,2,1,3},
                {1,2,1,1,3,1,2,1,2,1,1,3,1,1,2,1},
                {3,1,1,2,1,1,1,3,1,1,2,1,1,1,3,1},
                {1,1,2,1,1,3,1,1,2,1,1,1,2,3,1,1}
            };
            drawPixelGrid(g, grid, pal);
            g.clearRect(4*P, 5*P, P, P);
            g.clearRect(11*P, 9*P, 2*P, P);
        }

        private static void drawPlank(Graphics2D g) {
            Color[] pal = {new Color(175,125,80), new Color(200,150,100), new Color(95,60,30)};
            int[][] grid = new int[16][16];
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    if (y % 4 == 0 || (y % 4 == 1 && x % 8 == 0)) grid[y][x] = 3;
                    else if ((x + y) % 3 == 0) grid[y][x] = 2;
                    else grid[y][x] = 1;
                }
            }
            drawPixelGrid(g, grid, pal);
        }

        private static void drawSnow(Graphics2D g) {
            Color[] pal = {new Color(245,250,255), Color.WHITE, new Color(220,230,245)};
            int[][] grid = {
                {1,1,2,1,1,1,3,1,1,2,1,1,1,3,1,1},
                {1,3,1,1,2,1,1,1,3,1,1,2,1,1,1,2},
                {2,1,1,3,1,1,2,1,1,1,3,1,1,2,1,1},
                {1,1,2,1,1,3,1,1,2,1,1,1,3,1,1,2},
                {1,2,1,1,1,1,3,2,1,1,2,1,1,1,3,1},
                {3,1,1,2,1,1,1,1,1,3,1,1,2,1,1,1},
                {1,1,3,1,2,1,1,1,2,1,1,3,1,1,2,1},
                {1,2,1,1,1,3,1,2,1,1,2,1,1,3,1,1},
                {2,1,1,1,2,1,1,1,3,1,1,1,2,1,1,3},
                {1,1,2,3,1,1,2,1,1,1,3,1,1,2,1,1},
                {1,3,1,1,1,2,1,1,3,2,1,1,1,1,2,1},
                {2,1,1,2,1,1,1,3,1,1,2,1,3,1,1,1},
                {1,1,3,1,1,2,1,1,1,2,1,1,1,2,1,3},
                {1,2,1,1,3,1,2,1,2,1,1,3,1,1,2,1},
                {3,1,1,2,1,1,1,3,1,1,2,1,1,1,3,1},
                {1,1,2,1,1,3,1,1,2,1,1,1,2,3,1,1}
            };
            drawPixelGrid(g, grid, pal);
        }

        private static void drawIce(Graphics2D g) {
            Color[] pal = {new Color(150,200,240), new Color(100,160,210), new Color(220,240,255)};
            int[][] grid = new int[16][16];
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    if (x == y || x == y + 8 || (x + y) == 15) grid[y][x] = 3;
                    else grid[y][x] = 1;
                }
            }
            drawPixelGrid(g, grid, pal);
        }

        private static void drawSandstone(Graphics2D g) {
            Color[] pal = {new Color(225,205,140), new Color(245,230,170), new Color(180,150,90)};
            int[][] grid = new int[16][16];
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    if (y % 5 == 0) grid[y][x] = 3;
                    else if ((x + y) % 4 == 0) grid[y][x] = 2;
                    else grid[y][x] = 1;
                }
            }
            drawPixelGrid(g, grid, pal);
        }

        private static void drawSnowPlank(Graphics2D g) {
            Color[] pal = {new Color(230,240,250), new Color(255,255,255), new Color(160,175,195)};
            int[][] grid = new int[16][16];
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    if (y % 4 == 0) grid[y][x] = 3;
                    else grid[y][x] = 1;
                }
            }
            drawPixelGrid(g, grid, pal);
        }

        // ==================== РУДЫ ====================
        private static void drawOre(Graphics2D g, Color ore, Color oreDark) {
            // База: камень
            drawStone(g);

            // Вкрапления (без кругов, строго по пикселям)
            int[][] pattern = {
                {0,0,0,0,1,1,1,0,0,0,0,0,0,0,0,0},
                {0,0,0,1,1,2,1,0,0,0,0,1,1,1,0,0},
                {0,0,1,1,1,1,1,0,0,0,1,1,2,1,0,0},
                {0,0,0,1,1,1,0,0,0,0,1,1,1,1,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,1,1,0,0,0},
                {0,1,1,1,0,0,0,0,0,0,0,0,0,0,0,0},
                {1,1,2,1,0,0,0,0,0,0,0,0,0,1,1,0},
                {1,1,1,1,0,0,0,0,0,0,0,0,1,1,1,1},
                {0,1,1,0,0,0,0,0,0,0,0,0,0,1,1,0},
                {0,0,0,0,0,0,0,1,1,1,0,0,0,0,0,0},
                {0,0,0,0,0,0,1,1,2,1,0,0,0,0,0,0},
                {0,0,0,0,0,0,1,1,1,1,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,1,1,0,0,0,0,0,0,0},
                {0,0,1,1,0,0,0,0,0,0,0,0,1,1,1,0},
                {0,1,1,1,1,0,0,0,0,0,0,1,1,2,1,0},
                {0,0,1,1,0,0,0,0,0,0,0,0,1,1,1,0}
            };

            Color[] pal = {ore, oreDark};
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    int c = pattern[y][x];
                    if (c == 0) continue;
                    g.setColor(pal[c - 1]);
                    g.fillRect(x * P, y * P, P, P);
                }
            }
        }

        // ==================== СЛИТКИ / ГЕМЫ ====================
        private static void drawIngot(Graphics2D g, Color base, Color dark, Color light) {
            Color[] pal = {base, dark, light};
            int[][] grid = {
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,3,3,3,3,0,0,0,0,0,0},
                {0,0,0,0,0,3,1,1,1,1,3,0,0,0,0,0},
                {0,0,0,0,3,1,1,1,1,1,1,3,0,0,0,0},
                {0,0,0,3,1,1,1,1,1,1,1,1,3,0,0,0},
                {0,0,0,3,2,2,2,2,2,2,2,2,3,0,0,0},
                {0,0,0,3,2,2,2,2,2,2,2,2,3,0,0,0},
                {0,0,0,0,3,3,3,3,3,3,3,3,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0}
            };
            drawPixelGrid(g, grid, pal);
        }

        private static void drawGem(Graphics2D g, Color c) {
            Color[] pal = {c, c.darker(), c.brighter()};
            int[][] grid = {
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,2,2,2,2,0,0,0,0,0,0},
                {0,0,0,0,0,2,1,1,1,1,2,0,0,0,0,0},
                {0,0,0,0,2,1,3,1,1,1,1,2,0,0,0,0},
                {0,0,0,2,1,1,1,1,1,1,1,1,2,0,0,0},
                {0,0,0,2,1,1,1,1,1,1,1,1,2,0,0,0},
                {0,0,0,2,1,1,1,1,1,1,1,1,2,0,0,0},
                {0,0,0,2,1,1,1,1,1,1,1,1,2,0,0,0},
                {0,0,0,0,2,1,1,1,1,1,1,2,0,0,0,0},
                {0,0,0,0,0,2,1,1,1,1,2,0,0,0,0,0},
                {0,0,0,0,0,0,2,2,2,2,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0}
            };
            drawPixelGrid(g, grid, pal);
        }

        private static void drawLump(Graphics2D g) {
            Color[] pal = {new Color(40,40,50), new Color(20,20,25), new Color(70,70,80)};
            int[][] grid = {
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,3,3,3,3,0,0,0,0,0,0,0},
                {0,0,0,0,3,1,1,1,1,3,0,0,0,0,0,0},
                {0,0,0,3,1,1,1,1,1,1,3,0,0,0,0,0},
                {0,0,0,3,1,2,2,1,1,1,3,0,0,0,0,0},
                {0,0,0,3,1,2,1,1,1,1,3,0,0,0,0,0},
                {0,0,0,3,1,1,1,1,2,1,3,0,0,0,0,0},
                {0,0,0,3,1,1,1,1,2,1,3,0,0,0,0,0},
                {0,0,0,0,3,1,1,1,1,3,0,0,0,0,0,0},
                {0,0,0,0,0,3,3,3,3,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0}
            };
            drawPixelGrid(g, grid, pal);
        }

        private static void drawCoin(Graphics2D g) {
            Color[] pal = {new Color(255,215,60), new Color(190,150,20), new Color(255,245,140)};
            int[][] grid = {
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,3,3,3,3,3,3,0,0,0,0,0},
                {0,0,0,0,3,3,1,1,1,1,3,3,0,0,0,0},
                {0,0,0,3,3,1,1,1,1,1,1,3,3,0,0,0},
                {0,0,0,3,1,1,1,2,2,1,1,1,3,0,0,0},
                {0,0,0,3,1,1,2,2,2,2,1,1,3,0,0,0},
                {0,0,0,3,1,1,2,2,2,2,1,1,3,0,0,0},
                {0,0,0,3,1,1,1,2,2,1,1,1,3,0,0,0},
                {0,0,0,3,3,1,1,1,1,1,1,3,3,0,0,0},
                {0,0,0,0,3,3,1,1,1,1,3,3,0,0,0,0},
                {0,0,0,0,0,3,3,3,3,3,3,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
                {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0}
            };
            drawPixelGrid(g, grid, pal);
        }

        // ==================== АД ====================
        private static void drawHellstone(Graphics2D g) {
            Color[] pal = {new Color(180,50,30), new Color(255,200,60), new Color(120,20,10)};
            int[][] grid = {
                {1,1,2,1,1,1,3,1,1,2,1,1,1,3,1,1},
                {1,3,1,1,2,1,1,1,3,1,1,2,1,1,1,2},
                {2,1,1,3,1,1,2,1,1,1,3,1,1,2,1,1},
                {1,1,2,1,1,3,1,1,2,1,1,1,3,1,1,2},
                {1,2,1,1,1,1,3,2,1,1,2,1,1,1,3,1},
                {3,1,1,2,1,1,1,1,1,3,1,1,2,1,1,1},
                {1,1,3,1,2,1,1,1,2,1,1,3,1,1,2,1},
                {1,2,1,1,1,3,1,2,1,1,2,1,1,3,1,1},
                {2,1,1,1,2,1,1,1,3,1,1,1,2,1,1,3},
                {1,1,2,3,1,1,2,1,1,1,3,1,1,2,1,1},
                {1,3,1,1,1,2,1,1,3,2,1,1,1,1,2,1},
                {2,1,1,2,1,1,1,3,1,1,2,1,3,1,1,1},
                {1,1,3,1,1,2,1,1,1,2,1,1,1,2,1,3},
                {1,2,1,1,3,1,2,1,2,1,1,3,1,1,2,1},
                {3,1,1,2,1,1,1,3,1,1,2,1,1,1,3,1},
                {1,1,2,1,1,3,1,1,2,1,1,1,2,3,1,1}
            };
            drawPixelGrid(g, grid, pal);
        }

        private static void drawAsh(Graphics2D g) {
            Color[] pal = {new Color(70,70,70), new Color(90,90,90), new Color(50,50,50)};
            int[][] grid = new int[16][16];
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) grid[y][x] = 1 + ((x * 7 + y * 3) % 3);
            drawPixelGrid(g, grid, pal);
        }

        private static void drawObsidian(Graphics2D g) {
            Color[] pal = {new Color(35,25,55), new Color(60,40,90), new Color(20,10,30)};
            int[][] grid = new int[16][16];
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                if (x == y || x == y + 8) grid[y][x] = 2;
                else grid[y][x] = 1;
            }
            drawPixelGrid(g, grid, pal);
        }

        // ==================== ДЕКОР ====================
        private static void drawTorch(Graphics2D g) {
            g.setColor(new Color(120,80,45));
            g.fillRect(7*P, 6*P, 2*P, 10*P);
            g.setColor(new Color(255,140,40));
            g.fillRect(6*P, 3*P, 4*P, 5*P);
            g.setColor(new Color(255,220,80));
            g.fillRect(7*P, 2*P, 2*P, 4*P);
            g.setColor(new Color(255,255,180));
            g.fillRect(7*P, 2*P, P, P);
        }

        private static void drawLantern(Graphics2D g) {
            g.setColor(new Color(120,80,45));
            g.fillRect(7*P, 0, 2*P, 2*P);
            g.setColor(new Color(255,220,80));
            g.fillRect(5*P, 3*P, 6*P, 8*P);
            g.setColor(new Color(255,250,200));
            g.fillRect(6*P, 4*P, 4*P, 6*P);
            g.setColor(new Color(120,80,45));
            g.fillRect(5*P, 11*P, 6*P, P);
        }

        private static void drawGlass(Graphics2D g) {
            g.setColor(new Color(180,220,240,90));
            g.fillRect(0, 0, SIZE, SIZE);
            g.setColor(new Color(255,255,255,180));
            g.fillRect(0, 0, SIZE, 2);
            g.fillRect(0, 0, 2, SIZE);
            g.drawLine(P, SIZE - P, SIZE - P, P);
        }

        private static void drawLadder(Graphics2D g) {
            g.setColor(new Color(140,95,55));
            g.fillRect(3*P, 0, 2*P, SIZE);
            g.fillRect(11*P, 0, 2*P, SIZE);
            for (int i = 2; i < 16; i += 4) g.fillRect(3*P, i*P, 10*P, P);
        }

        private static void drawBed(Graphics2D g) {
            g.setColor(new Color(140,95,55));
            g.fillRect(0, 8*P, SIZE, 6*P);
            g.setColor(new Color(200,60,60));
            g.fillRect(P, 6*P, SIZE - 2*P, 3*P);
            g.setColor(Color.WHITE);
            g.fillRect(3*P, 3*P, 4*P, 4*P);
        }

        private static void drawSign(Graphics2D g) {
            g.setColor(new Color(140,95,55));
            g.fillRect(7*P, 8*P, 2*P, 8*P);
            g.setColor(new Color(180,130,80));
            g.fillRect(2*P, 3*P, 12*P, 6*P);
            g.setColor(new Color(120,80,45));
            g.drawRect(2*P, 3*P, 12*P, 6*P);
        }

        private static void drawBookshelf(Graphics2D g) {
            g.setColor(new Color(140,95,55));
            g.fillRect(0, 0, SIZE, SIZE);
            Color[] colors = {new Color(180,60,60), new Color(60,120,180), new Color(60,160,80), new Color(200,160,60), new Color(140,80,180)};
            for (int row = 0; row < 4; row++) {
                for (int i = 0; i < 5; i++) {
                    g.setColor(colors[(row * 5 + i) % colors.length]);
                    g.fillRect((i * 3 + 1) * P, (row * 4 + 1) * P, 2 * P, 3 * P);
                }
            }
        }

        // ==================== КОНТЕЙНЕРЫ ====================
        private static void drawChest(Graphics2D g) {
            g.setColor(new Color(160,100,45));
            g.fillRect(0, 0, SIZE, SIZE);
            g.setColor(new Color(190,130,70));
            g.fillRect(0, 0, SIZE, 3*P);
            g.setColor(new Color(90,55,20));
            g.fillRect(0, 0, SIZE, P);
            g.fillRect(0, 3*P, SIZE, P);
            g.fillRect(0, 0, P, SIZE);
            g.fillRect(SIZE - P, 0, P, SIZE);
            g.fillRect(0, SIZE - P, SIZE, P);
            g.setColor(new Color(255,220,80));
            g.fillRect(7*P, 5*P, 2*P, 3*P);
            g.setColor(new Color(200,160,30));
            g.fillRect(7*P, 6*P, 2*P, P);
        }

        private static void drawBarrel(Graphics2D g) {
            g.setColor(new Color(140,90,50));
            g.fillRect(2*P, 2*P, 12*P, 12*P);
            g.setColor(new Color(90,55,25));
            g.drawRect(2*P, 2*P, 12*P, 12*P);
            g.drawLine(2*P, 6*P, 14*P, 6*P);
            g.drawLine(2*P, 10*P, 14*P, 10*P);
            g.setColor(new Color(200,160,100));
            g.fillRect(7*P, P, P, 2*P);
        }

        private static void drawCauldron(Graphics2D g) {
            g.setColor(new Color(40,40,50));
            g.fillOval(2*P, 4*P, 12*P, 10*P);
            g.setColor(new Color(80,80,100));
            g.fillOval(3*P, 5*P, 10*P, 4*P);
            g.setColor(new Color(120,60,160));
            g.fillOval(4*P, 6*P, 8*P, 3*P);
            g.setColor(new Color(160,100,200,200));
            g.fillOval(5*P, 6*P, 3*P, P);
        }

        private static void drawFurnace(Graphics2D g) {
            g.setColor(new Color(90,90,95));
            g.fillRect(0, 0, SIZE, SIZE);
            g.setColor(new Color(30,30,30));
            g.fillRect(4*P, 8*P, 8*P, 6*P);
            g.setColor(new Color(255,140,40));
            g.fillRect(5*P, 11*P, 6*P, 3*P);
            g.setColor(new Color(255,220,80));
            g.fillRect(5*P, 12*P, 6*P, 2*P);
            drawBorder(g, new Color(60,60,65));
        }

        private static void drawStoneFurnace(Graphics2D g) {
            g.setColor(new Color(130,130,135));
            g.fillRect(0, 0, SIZE, SIZE);
            g.setColor(new Color(30,30,30));
            g.fillRect(4*P, 8*P, 8*P, 6*P);
            g.setColor(new Color(255,120,30));
            g.fillRect(5*P, 11*P, 6*P, 3*P);
            g.setColor(new Color(255,210,60));
            g.fillRect(5*P, 12*P, 6*P, 2*P);
            drawBorder(g, new Color(95,95,100));
        }

        private static void drawWorkbench(Graphics2D g) {
            g.setColor(new Color(180,130,80));
            g.fillRect(0, 0, SIZE, 3*P);
            g.setColor(new Color(140,95,55));
            g.fillRect(0, 0, SIZE, P);
            g.fillRect(P, 3*P, 3*P, 13*P);
            g.fillRect(SIZE - 4*P, 3*P, 3*P, 13*P);
            g.setColor(new Color(120,80,45));
            g.fillRect(0, 8*P, SIZE, 2*P);
        }

        private static void drawBrewingStand(Graphics2D g) {
            g.setColor(new Color(150,150,160));
            g.fillRect(3*P, 3*P, 2*P, 12*P);
            g.fillRect(11*P, 3*P, 2*P, 12*P);
            g.setColor(new Color(200,200,210));
            g.fillRect(2*P, 8*P, 12*P, 2*P);
            g.setColor(new Color(255,100,200));
            g.fillRect(7*P, 5*P, 2*P, 4*P);
        }

        // ==================== ДВЕРИ / ФОНЫ ====================
        private static void drawDoor(Graphics2D g, boolean closed) {
            if (closed) {
                g.setColor(new Color(150,90,40));
                g.fillRect(0, 0, SIZE, SIZE);
                g.setColor(new Color(90,55,20));
                g.drawRect(0, 0, SIZE - 1, SIZE - 1);
                g.drawRect(P, P, SIZE - 2*P, SIZE - 2*P);
                g.setColor(new Color(255,220,80));
                g.fillRect(SIZE - 3*P, SIZE/2 - P, P, P);
            } else {
                g.setColor(new Color(150,90,40));
                g.fillRect(0, 0, 3*P, SIZE);
            }
        }

        private static void drawBgBlock(Graphics2D g, Color base, Color dark) {
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    g.setColor((x + y) % 2 == 0 ? base : dark);
                    g.fillRect(x*P, y*P, P, P);
                }
            }
        }

        // ==================== ИНСТРУМЕНТЫ ====================
        private static void drawSword(Graphics2D g, Color head) {
            g.setColor(new Color(90,55,25));
            g.fillRect(2*P, 12*P, 6*P, 3*P);
            g.setColor(new Color(120,80,40));
            g.fillRect(2*P, 12*P, P, P);
            g.setColor(new Color(80,50,25));
            g.fillRect(6*P, 10*P, 4*P, 2*P);
            g.setColor(head);
            for (int i = 0; i < 8; i++) {
                g.fillRect((7 - i/2) * P, (9 - i) * P, P, P);
                g.fillRect((8 - i/2) * P, (9 - i) * P, P, P);
            }
            g.setColor(head.brighter());
            for (int i = 0; i < 8; i++) g.fillRect((7 - i/2) * P, (9 - i) * P, P, P);
        }

        private static void drawPickaxe(Graphics2D g, Color head) {
            g.setColor(new Color(100,65,35));
            for (int i = 0; i < 10; i++) {
                g.fillRect((4 + i/2) * P, (13 - i) * P, P, P);
                g.fillRect((5 + i/2) * P, (13 - i) * P, P, P);
            }
            g.setColor(head);
            g.fillRect(5*P, 2*P, 2*P, P);
            g.fillRect(7*P, P, 3*P, P);
            g.fillRect(10*P, 2*P, 2*P, P);
            g.setColor(head.brighter());
            g.fillRect(7*P, P, 3*P, P);
        }

        private static void drawAxe(Graphics2D g, Color head) {
            g.setColor(new Color(100,65,35));
            for (int i = 0; i < 10; i++) {
                g.fillRect((4 + i/2) * P, (13 - i) * P, P, P);
                g.fillRect((5 + i/2) * P, (13 - i) * P, P, P);
            }
            g.setColor(head);
            g.fillRect(7*P, 2*P, 5*P, 5*P);
            g.setColor(head.brighter());
            g.fillRect(7*P, 2*P, 3*P, 2*P);
        }

        // ==================== РАЗНОЕ ====================
        private static void drawStick(Graphics2D g) {
            g.setColor(new Color(140,95,55));
            for (int i = 2; i < 14; i++) g.fillRect((7 + i/3) * P, (14 - i) * P, P, P);
            g.setColor(new Color(100,65,35));
            g.fillRect(9*P, 4*P, P, P);
        }

        private static void drawClock(Graphics2D g) {
            g.setColor(new Color(180,140,60));
            g.fillOval(2*P, 2*P, 12*P, 12*P);
            g.setColor(new Color(240,220,160));
            g.fillOval(3*P, 3*P, 10*P, 10*P);
            g.setColor(Color.BLACK);
            g.fillRect(7*P, 4*P, P, 5*P);
            g.fillRect(7*P, 8*P, 3*P, P);
        }

        private static void drawFlask(Graphics2D g) {
            g.setColor(new Color(200,200,220));
            g.fillRect(6*P, 2*P, 4*P, 12*P);
            g.setColor(new Color(240,240,255,120));
            g.fillRect(7*P, 4*P, 2*P, 8*P);
        }

        // ==================== ВЁДРА ====================
        private static void drawBucket(Graphics2D g, Color liquid) {
            g.setColor(new Color(120,120,130));
            g.fillRect(3*P, 3*P, 10*P, 10*P);
            g.setColor(new Color(60,60,70));
            g.drawRect(3*P, 3*P, 10*P, 10*P);
            g.drawLine(P, 3*P, 2*P, 8*P);
            g.drawLine(15*P, 3*P, 14*P, 8*P);
            if (liquid != null) {
                g.setColor(liquid);
                g.fillRect(4*P, 5*P, 8*P, 6*P);
            }
        }

        // ==================== ЕДА ====================
        private static void drawWheat(Graphics2D g) {
            g.setColor(new Color(200,180,60));
            g.fillRect(7*P, 2*P, 2*P, 14*P);
            g.setColor(new Color(240,220,100));
            for (int i = 0; i < 4; i++) g.fillRect(7*P, (2 + i*3) * P, P, P);
        }

        private static void drawWheatItem(Graphics2D g) {
            g.setColor(new Color(220,190,80));
            g.fillRect(6*P, 4*P, 4*P, 8*P);
            g.setColor(new Color(240,220,120));
            for (int i = 0; i < 4; i++) g.fillRect(6*P, (4 + i*2) * P, 4*P, P);
        }

        private static void drawBread(Graphics2D g) {
            g.setColor(new Color(200,140,70));
            g.fillOval(2*P, 5*P, 12*P, 7*P);
            g.setColor(new Color(230,180,100));
            g.fillOval(4*P, 6*P, 8*P, 4*P);
        }

        private static void drawApple(Graphics2D g, Color c) {
            g.setColor(c);
            g.fillOval(3*P, 4*P, 10*P, 10*P);
            g.setColor(new Color(80,50,20));
            g.fillRect(7*P, P, P, 4*P);
            g.setColor(new Color(50,160,50));
            g.fillRect(8*P, 2*P, 3*P, P);
            g.setColor(c.brighter());
            g.fillOval(5*P, 6*P, 2*P, 2*P);
        }

        private static void drawCarrot(Graphics2D g) {
            g.setColor(new Color(255,140,40));
            g.fillOval(5*P, 5*P, 6*P, 9*P);
            g.setColor(new Color(50,160,50));
            g.fillRect(7*P, P, P, 4*P);
        }

        private static void drawMeat(Graphics2D g, Color c) {
            g.setColor(c);
            g.fillOval(3*P, 4*P, 10*P, 8*P);
            g.setColor(new Color(240,240,240));
            g.fillRect(5*P, 6*P, 2*P, 4*P);
        }

        private static void drawMushroom(Graphics2D g) {
            g.setColor(new Color(200,60,60));
            g.fillOval(3*P, 3*P, 10*P, 7*P);
            g.setColor(new Color(240,240,240));
            g.fillRect(7*P, 9*P, 2*P, 5*P);
            g.setColor(new Color(255,200,200));
            g.fillRect(5*P, 5*P, P, P);
            g.fillRect(9*P, 6*P, P, P);
        }

        private static void drawBowl(Graphics2D g) {
            g.setColor(new Color(180,120,60));
            g.fillOval(2*P, 5*P, 12*P, 8*P);
            g.setColor(new Color(230,180,120));
            g.fillOval(3*P, 6*P, 10*P, 3*P);
        }

        private static void drawWool(Graphics2D g) {
            g.setColor(new Color(240,240,230));
            g.fillRect(0, 0, SIZE, SIZE);
            g.setColor(new Color(220,220,210));
            for (int y = 0; y < 16; y += 2) {
                for (int x = 0; x < 16; x += 2) {
                    if ((x + y) % 4 == 0) g.fillRect(x*P, y*P, P, P);
                }
            }
        }

        // ==================== ЗЕЛЬЯ ====================
        private static void drawPotion(Graphics2D g, Color c) {
            g.setColor(new Color(200,200,220));
            g.fillRect(6*P, P, 4*P, 3*P);
            g.setColor(c);
            g.fillOval(3*P, 4*P, 10*P, 10*P);
            g.setColor(new Color(255,255,255,100));
            g.fillRect(5*P, 6*P, 2*P, 3*P);
        }

        // ==================== БРОНЯ ====================
        private static int getArmorPiece(int block) {
            if (block == World.LEATHER_HELMET || block == World.GOLD_HELMET || block == World.COPPER_HELMET
                || block == World.IRON_HELMET || block == World.DIAMOND_HELMET) return 0;
            if (block == World.LEATHER_CHEST || block == World.GOLD_CHEST || block == World.COPPER_CHEST
                || block == World.IRON_CHEST || block == World.DIAMOND_CHEST) return 1;
            if (block == World.LEATHER_LEGS || block == World.GOLD_LEGS || block == World.COPPER_LEGS
                || block == World.IRON_LEGS || block == World.DIAMOND_LEGS) return 2;
            return 3;
        }

        private static void drawArmor(Graphics2D g, Color c, int piece) {
            switch (piece) {
                case 0:
                    g.setColor(c);
                    g.fillRoundRect(3*P, 3*P, 10*P, 8*P, 3*P, 3*P);
                    g.setColor(c.darker());
                    g.drawRoundRect(3*P, 3*P, 10*P, 8*P, 3*P, 3*P);
                    g.setColor(c.brighter());
                    g.fillRect(5*P, 4*P, 6*P, P);
                    break;
                case 1:
                    g.setColor(c);
                    g.fillRoundRect(3*P, 3*P, 10*P, 11*P, 3*P, 3*P);
                    g.setColor(c.darker());
                    g.drawRoundRect(3*P, 3*P, 10*P, 11*P, 3*P, 3*P);
                    g.setColor(c.brighter());
                    g.fillRect(5*P, 4*P, 6*P, P);
                    break;
                case 2:
                    g.setColor(c);
                    g.fillRoundRect(4*P, 4*P, 8*P, 10*P, 2*P, 2*P);
                    g.setColor(c.darker());
                    g.drawRoundRect(4*P, 4*P, 8*P, 10*P, 2*P, 2*P);
                    break;
                case 3:
                    g.setColor(c);
                    g.fillRoundRect(3*P, 8*P, 10*P, 6*P, 2*P, 2*P);
                    g.setColor(c.darker());
                    g.drawRoundRect(3*P, 8*P, 10*P, 6*P, 2*P, 2*P);
                    break;
            }
        }

        // ==================== КИРПИЧИ ДАНЖЕЙ ====================
        private static void drawBrick(Graphics2D g, Color base) {
            g.setColor(base);
            g.fillRect(0, 0, SIZE, SIZE);
            g.setColor(base.darker());
            for (int y = 0; y < 16; y += 4) g.fillRect(0, y*P, SIZE, P);
            for (int y = 0; y < 16; y += 4) {
                int off = ((y/4) % 2 == 0) ? 0 : 4;
                for (int x = 0; x < 16; x += 4) g.fillRect((x + off) * P, y*P, P, 4*P);
            }
        }
    }

    // ==================== MOD LOADER ====================
    static class ModLoader {
        static class ModRecipe {
            int resultId, resultCount;
            int[] ingredientIds, ingredientCounts;
            boolean needsTable;
            String modName;
        }

        static final List<ModRecipe> loadedRecipes = new ArrayList<>();
        static final List<String> loadedMods = new ArrayList<>();

        static void loadAll() {
            loadedRecipes.clear();
            loadedMods.clear();
            File modsDir = new File("mods");
            modsDir.mkdirs();
            File[] files = modsDir.listFiles((d, n) -> n.endsWith(".json"));
            if (files == null) return;
            for (File f : files) {
                try { loadMod(f); } catch (Exception e) { System.out.println("Ошибка мода " + f.getName() + ": " + e.getMessage()); }
            }
            System.out.println("Загружено модов: " + loadedMods.size() + ", рецептов: " + loadedRecipes.size());
        }

        static void loadMod(File f) throws Exception {
            String content = new String(java.nio.file.Files.readAllBytes(f.toPath()));
            String modName = f.getName().replace(".json", "");
            int recipesStart = content.indexOf("\"recipes\"");
            if (recipesStart < 0) return;
            int arrStart = content.indexOf('[', recipesStart);
            int arrEnd = content.lastIndexOf(']');
            if (arrStart < 0 || arrEnd < 0) return;
            String arr = content.substring(arrStart + 1, arrEnd);
            String[] recipeStrings = arr.split("\\}\\s*,\\s*\\{");
            for (String rs : recipeStrings) {
                try {
                    rs = rs.replace("{", "").replace("}", "");
                    String resultStr = extractStr(rs, "result");
                    int resultCount = (int) extractNum(rs, "count", 1);
                    boolean needsTable = extractBool(rs, "needsTable", true);
                    int resultId = TerrariaMini.parseBlockIdPublic(resultStr);
                    if (resultId < 0) continue;
                    int ingStart = rs.indexOf("\"ingredients\"");
                    if (ingStart < 0) continue;
                    int ingObjStart = rs.indexOf('{', ingStart);
                    int ingObjEnd = rs.indexOf('}', ingObjStart);
                    if (ingObjStart < 0 || ingObjEnd < 0) continue;
                    String ingStr = rs.substring(ingObjStart + 1, ingObjEnd);
                    String[] ingPairs = ingStr.split(",");
                    List<Integer> ids = new ArrayList<>();
                    List<Integer> counts = new ArrayList<>();
                    for (String pair : ingPairs) {
                        String[] kv = pair.split(":");
                        if (kv.length != 2) continue;
                        String ingName = kv[0].replace("\"", "").trim();
                        int ingCount = Integer.parseInt(kv[1].trim());
                        int ingId = TerrariaMini.parseBlockIdPublic(ingName);
                        if (ingId >= 0) { ids.add(ingId); counts.add(ingCount); }
                    }
                    if (ids.isEmpty()) continue;
                    ModRecipe mr = new ModRecipe();
                    mr.resultId = resultId;
                    mr.resultCount = resultCount;
                    mr.needsTable = needsTable;
                    mr.modName = modName;
                    mr.ingredientIds = ids.stream().mapToInt(Integer::intValue).toArray();
                    mr.ingredientCounts = counts.stream().mapToInt(Integer::intValue).toArray();
                    loadedRecipes.add(mr);
                } catch (Exception ignored) {}
            }
            loadedMods.add(modName);
        }

        private static String extractStr(String s, String key) {
            int i = s.indexOf("\"" + key + "\"");
            if (i < 0) return null;
            int colon = s.indexOf(':', i);
            int start = s.indexOf('"', colon) + 1;
            int end = s.indexOf('"', start);
            return s.substring(start, end);
        }
        private static double extractNum(String s, String key, double def) {
            try {
                int i = s.indexOf("\"" + key + "\"");
                if (i < 0) return def;
                int colon = s.indexOf(':', i);
                int end = s.indexOf(',', colon);
                if (end < 0) end = s.length();
                return Double.parseDouble(s.substring(colon + 1, end).trim());
            } catch (Exception e) { return def; }
        }
        private static boolean extractBool(String s, String key, boolean def) {
            try {
                int i = s.indexOf("\"" + key + "\"");
                if (i < 0) return def;
                int colon = s.indexOf(':', i);
                int end = s.indexOf(',', colon);
                if (end < 0) end = s.length();
                return Boolean.parseBoolean(s.substring(colon + 1, end).trim());
            } catch (Exception e) { return def; }
        }
    }

    static class PlayerSave implements Serializable {
        double x, y, hp, maxHp, hunger;
        int satiety;
        int xp, xpLevel, xpToNext;
        int selectedSlot;
        ItemStack[] inventory;
        List<String> unlockedAchievements = new ArrayList<>();
        String name;
        CompoundTag nbt;
        int armorHelmet, armorChest, armorLegs, armorBoots;
        int skinRGB, shirtRGB, pantsRGB, hairRGB;
        int hairStyle;
    }
    static class DataPackZip {
        static class LootEntry implements Serializable { int itemId, min, max; double chance; private static final long serialVersionUID = 1L; }
        static class Gamerules implements Serializable {
            boolean keepInventory = false;
            boolean pvp = false;
            int maxPlayers = 8;
            boolean spawnMonsters = true;
            double hungerRate = 1.0;
            private static final long serialVersionUID = 1L;
        }

        static DataPack load(File zipFile) throws IOException {
            DataPack dp = new DataPack();
            dp.name = zipFile.getName().replace(".zip", "");
            dp.gamerules = new Gamerules();
            try (java.util.zip.ZipInputStream zis =
                        new java.util.zip.ZipInputStream(new FileInputStream(zipFile))) {
                java.util.zip.ZipEntry e;
                while ((e = zis.getNextEntry()) != null) {
                    if (e.isDirectory()) continue;
                    String path = e.getName().replace('\\', '/');
                    if (!path.startsWith("data/terrariamini/")) continue;
                    String content = new String(zis.readAllBytes(),
                            java.nio.charset.StandardCharsets.UTF_8);
                    if (path.startsWith("data/terrariamini/gamerules/")) parseGamerules(dp, content);
                    // commands / loots — сюда можно добавить парсеры
                }
            }
            return dp;
        }

        private static void parseGamerules(DataPack dp, String json) {
            dp.gamerules.keepInventory = bool(json, "keepInventory", false);
            dp.gamerules.pvp = bool(json, "pvp", false);
            dp.gamerules.maxPlayers = (int) num(json, "maxPlayers", 8);
            dp.gamerules.spawnMonsters = bool(json, "spawnMonsters", true);
            dp.gamerules.hungerRate = num(json, "hungerRate", 1.0);
        }

        static boolean bool(String s, String k, boolean def) {
            try {
                int i = s.indexOf("\"" + k + "\"");
                if (i < 0) return def;
                int c = s.indexOf(':', i);
                int e = s.indexOf(',', c);
                if (e < 0) e = s.indexOf('}', c);
                return Boolean.parseBoolean(s.substring(c + 1, e).trim());
            } catch (Exception ex) { return def; }
        }
        static double num(String s, String k, double def) {
            try {
                int i = s.indexOf("\"" + k + "\"");
                if (i < 0) return def;
                int c = s.indexOf(':', i);
                int e = s.indexOf(',', c);
                if (e < 0) e = s.indexOf('}', c);
                return Double.parseDouble(s.substring(c + 1, e).trim());
            } catch (Exception ex) { return def; }
        }
    }
    static class Enchant {
        static final String SHARPNESS = "sharpness";
        static final String PROTECTION = "protection";
        static final String EFFICIENCY = "efficiency";
        static final String UNBREAKING = "unbreaking";
        static final String FORTUNE = "fortune";
        static final String FIRE_ASPECT = "fire_aspect";

        static final String[] ALL = {SHARPNESS, PROTECTION, EFFICIENCY, UNBREAKING, FORTUNE, FIRE_ASPECT};

        static String name(String id) {
            switch (id) {
                case SHARPNESS: return "Острота";
                case PROTECTION: return "Защита";
                case EFFICIENCY: return "Эффективность";
                case UNBREAKING: return "Неразрушимость";
                case FORTUNE: return "Удача";
                case FIRE_ASPECT: return "Огненный аспект";
                default: return id;
            }
        }

        static String desc(String id, int lvl) {
            switch (id) {
                case SHARPNESS: return "+" + (lvl * 3) + " к урону";
                case PROTECTION: return "+" + (lvl * 4) + "% защиты";
                case EFFICIENCY: return "+" + lvl + " к скорости копания";
                case UNBREAKING: return "шанс не тратить прочность";
                case FORTUNE: return "+" + lvl + " к дропу руды";
                case FIRE_ASPECT: return "поджигает на " + lvl + " сек";
                default: return "";
            }
        }

        static int getLevel(ItemStack s, String id) {
            if (s == null) return 0;
            return s.nbt.getInt("ench." + id);
        }

        static void setLevel(ItemStack s, String id, int lvl) {
            if (s == null) return;
            if (lvl <= 0) s.nbt.remove("ench." + id);
            else s.nbt.putInt("ench." + id, lvl);
        }
    }
}