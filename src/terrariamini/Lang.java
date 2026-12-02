package terrariamini;

import java.io.File;
import java.nio.file.Files;
import java.util.*;

public final class Lang {
    private static final Map<String, String> strings = new HashMap<>();
    private static String currentLang = "ru";
    private static final File LANG_DIR = new File("lang");

    public static void init() {
        LANG_DIR.mkdirs();
        TerrariaMini.log("vanila", false, false, null, "Lang: init dir = " + LANG_DIR.getAbsolutePath());
        createDefaults();
        load(currentLang);
        TerrariaMini.log("vanila", false, false, null, "Lang: init done, currentLang = " + currentLang + ", strings = " + strings.size());
    }

    private static void createDefaults() {
        File ru = new File(LANG_DIR, "ru.txt");
        if (!ru.exists()) {
            try {
                Files.writeString(ru.toPath(), DEFAULT_RU);
                TerrariaMini.log("vanila", false, false, null, "Lang: Created default ru.txt");
            } catch (Exception e) {
                TerrariaMini.log("vanila", true, false, null, "Lang: Failed to create ru.txt: " + e);
            }
        }
        File en = new File(LANG_DIR, "en.txt");
        if (!en.exists()) {
            try {
                Files.writeString(en.toPath(), DEFAULT_EN);
                TerrariaMini.log("vanila", false, false, null, "Lang: Created default en.txt");
            } catch (Exception e) {
                TerrariaMini.log("vanila", true, false, null, "Lang: Failed to create en.txt: " + e);
            }
        }
    }

    public static void load(String lang) {
        currentLang = lang;
        strings.clear();
        File f = new File(LANG_DIR, lang + ".txt");
        TerrariaMini.log("vanila", false, false, null, "Lang: Loading: " + f.getAbsolutePath());
        TerrariaMini.log("vanila", false, false, null, "Lang: exists: " + f.exists());
        if (!f.exists()) {
            TerrariaMini.log("vanila", false, true, null, "Lang: File not found, using keys as fallback");
            return;
        }
        try {
            List<String> lines = Files.readAllLines(f.toPath());
            TerrariaMini.log("vanila", false, false, null, "Lang: Lines read: " + lines.size());
            for (String line : lines) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                int colon = line.indexOf(':');
                if (colon < 0) continue;
                String key = line.substring(0, colon).trim();
                String value = line.substring(colon + 1).trim();
                if (!key.isEmpty()) strings.put(key, value);
            }
            TerrariaMini.log("vanila", false, false, null, "Lang: Loaded " + strings.size() + " strings from " + f.getName());
        } catch (Exception e) {
            TerrariaMini.log("vanila", true, false, null, "Lang: EXPECTION" + e);
            e.printStackTrace();
        }
    }

    public static String t(String key) {
        String v = strings.get(key);
        return v != null ? v : key;
    }

    public static List<String> availableLanguages() {
        List<String> out = new ArrayList<>();
        File[] files = LANG_DIR.listFiles((d, n) -> n.toLowerCase().endsWith(".txt"));
        if (files != null) {
            Arrays.sort(files);
            for (File f : files) out.add(f.getName().replace(".txt", ""));
        }
        if (out.isEmpty()) out.add("ru");
        return out;
    }

    public static String getCurrentLang() { return currentLang; }

    public static void setCurrentLang(String lang) {
        currentLang = lang;
        load(lang);
        try {
            Files.writeString(new File("lang.txt").toPath(), lang);
        } catch (Exception ignored) {}
    }

    public static void loadFromFile() {
        File f = new File("lang.txt");
        if (f.exists()) {
            try {
                String s = Files.readString(f.toPath()).trim();
                if (!s.isEmpty()) currentLang = s;
            } catch (Exception ignored) {}
        }
    }

    // ==================== ПЕРЕВОДЫ ====================

    private static final String DEFAULT_RU = """
# TerrariaMini — Русский
# Формат: lang.key: значение
# Чтобы добавить свой язык — создай .txt в папке lang/

# === МЕНЮ ===
menu.title: TerrariaMini
menu.subtitle: gamma 1.1 Mods Update
menu.single: Одиночная игра
menu.multiplayer: Мультиплеер
menu.settings: Настройки
menu.exit: Выход
menu.changelog: Что нового
menu.achievements: Достижения
menu.character: Персонаж
menu.mods: Моды
menu.datapacks: Датапаки
menu.language: Язык

# === НАСТРОЙКИ ===
settings.title: НАСТРОЙКИ
settings.datapacks: Датапаки
settings.language: Язык
settings.character: Персонаж
settings.mods: Моды
settings.achievements: Достижения
settings.texture: Стиль текстур
settings.name: Имя игрока
settings.back: Назад [Esc]

# === ЯЗЫК ===
lang.title: ВЫБОР ЯЗЫКА
lang.current: Текущий язык
lang.hint: Положи .txt в папку lang/ рядом с игрой

# === МОДЫ ===
mods.title: МОДЫ
mods.loaded: Загружено модов
mods.none: Модов не найдено
mods.hint: Положи .jar в папку mods/ рядом с игрой
mods.author: Автор
mods.version: Версия
mods.refresh: Обновить

# === МУЛЬТИПЛЕЕР ===
mp.title: МУЛЬТИПЛЕЕР
mp.ip: IP хоста
mp.host: Создать сервер
mp.join: Подключиться
mp.saved: Сохранённые серверы
mp.add: Добавить сервер
mp.refresh: Обновить
mp.none: Нет сохранённых серверов
mp.hint: Порт 25565. Хост запускает сервер.
mp.back: Назад [Esc]
mp.ip_format: "IP: "
mp.port: Порт
mp.connecting: Подключение к
mp.waiting: Ожидание мира от хоста
mp.connected: Мир получен от хоста!
mp.you_playing: Ты играешь в общем мире с другими игроками.
mp.server_started: Сервер запущен на порту 25565
mp.others_connect: Другие игроки могут подключиться к вашему IP
mp.failed: Не удалось подключиться
mp.connection_lost: Соединение потеряно
mp.player_joined: игрок подключился
mp.player_left: игрок отключился

# === ЗАГРУЗКА ===
loading.title: Загрузка мира...
loading.wait: Ожидание мира от хоста
loading.back: Отмена [Esc]

# === СМЕРТЬ ===
death.title: ТЫ УМЕР
death.respawn: Возродиться
death.menu: В меню
death.keys: [ R ] Возродиться    [ Q ] В меню

# === ПАУЗА ===
pause.title: ПАУЗА
pause.resume: Продолжить [Esc]
pause.save: Сохранить [S]
pause.menu: В меню [Q]

# === МИР ===
world.select: Выбор мира
world.create: Создание мира
world.seed: Сид (пусто = случайный мир)
world.create_btn: Создать [Enter]
world.cancel: Отмена [Esc]
world.hint: Мир 2400×400 блоков. Одинаковый сид = одинаковый мир.
world.play: Играть [Enter]
world.delete: Удалить [Del]
world.new: Создать [N]
world.back: Назад [Esc]
world.size: Размер
world.empty: Пока нет миров. Создай новый!

# === ДОСТИЖЕНИЯ ===
ach.title: ДОСТИЖЕНИЯ
ach.unlocked: Открыто
ach.back: Назад [Esc]

# === ЧТО НОВОГО ===
changelog.title: ЧТО НОВОГО
changelog.back: Назад [Esc]

# === ПЕРСОНАЖ ===
char.title: ПЕРСОНАЖ
char.skin: Скин
char.load: Загрузить скин
char.remove: Убрать скин
char.change: Сменить скин
char.hint: Положи .png в папку skin/
char.folder: Папка
char.refresh: Обновить
char.no_skins: Скинов нет
char.active: активен
char.back: Назад [Esc]
char.skin_select: ВЫБОР СКИНА
char.skin_hint: Положи любой .png в папку /skin, чтобы он появился здесь
char.skin_folder: Папка
char.hair: Причёска
char.skin_color: Кожа
char.shirt_color: Рубашка
char.pants_color: Штаны
char.hair_color: Волосы
char.hair_short: Короткие
char.hair_long: Длинные
char.hair_bald: Лысый

# === ДАТАПАКИ ===
dp.title: ДАТАПАКИ
dp.hint: Папка datapacks/ — сюда кидай .json
dp.back: Назад [Esc]

# === ИНТЕРФЕЙС ===
ui.item.dirt: Земля
ui.item.stone: Камень
ui.item.grass: Трава
ui.item.sand: Песок
ui.item.wood: Дерево
ui.item.leaves: Листва
ui.item.coal: Угольная руда
ui.item.iron: Железная руда
ui.item.gold: Золотая руда
ui.item.diamond: Алмазная руда
ui.item.copper_ore: Медная руда
ui.item.emerald: Изумрудная руда
ui.item.iron_ingot: Железный слиток
ui.item.gold_ingot: Золотой слиток
ui.item.copper_ingot: Медный слиток
ui.item.diamond_gem: Алмаз
ui.item.emerald_gem: Изумруд
ui.item.coal_item: Уголь
ui.item.coin_gold: Золотая монета
ui.item.stick: Палка
ui.item.clock: Часы
ui.item.sword_wood: Деревянный меч
ui.item.sword_stone: Каменный меч
ui.item.sword_iron: Железный меч
ui.item.sword_diamond: Алмазный меч
ui.item.sword_copper: Медный меч
ui.item.pick_wood: Деревянная кирка
ui.item.pick_stone: Каменная кирка
ui.item.pick_iron: Железная кирка
ui.item.pick_diamond: Алмазная кирка
ui.item.pick_copper: Медная кирка
ui.item.axe_wood: Деревянный топор
ui.item.axe_stone: Каменный топор
ui.item.axe_iron: Железный топор
ui.item.axe_diamond: Алмазный топор
ui.item.axe_copper: Медный топор
ui.item.heart: Сердце
ui.item.hunger: Голод
ui.item.xp: Опыт
ui.button.ok: OK
ui.button.cancel: Отмена
ui.button.back: Назад
ui.button.load: Загрузить
ui.button.save: Сохранить
ui.button.remove: Убрать
ui.button.refresh: Обновить

# === ИГРОК ===
player.day: ДЕНЬ
player.night: НОЧЬ
player.creative: КРЕАТИВ
player.survival: ВЫЖИВАНИЕ
player.host: ХОСТ
player.client: КЛИЕНТ
player.death: Ты умер!
player.welcome: Добро пожаловать в TerrariaMini!
player.name: Игрок
""";

    private static final String DEFAULT_EN = """
# TerrariaMini — English
# Format: lang.key: value
# To add your own language — create .txt in lang/ folder

# === MENU ===
menu.title: TerrariaMini
menu.subtitle: gamma 1.1 Mods Update
menu.single: Singleplayer
menu.multiplayer: Multiplayer
menu.settings: Settings
menu.exit: Exit
menu.changelog: What's new
menu.achievements: Achievements
menu.character: Character
menu.mods: Mods
menu.datapacks: Datapacks
menu.language: Language

# === SETTINGS ===
settings.title: SETTINGS
settings.datapacks: Datapacks
settings.language: Language
settings.character: Character
settings.mods: Mods
settings.achievements: Achievements
settings.texture: Texture style
settings.name: Player name
settings.back: Back [Esc]

# === LANGUAGE ===
lang.title: LANGUAGE SELECT
lang.current: Current language
lang.hint: Put .txt in lang/ folder next to the game

# === MODS ===
mods.title: MODS
mods.loaded: Loaded mods
mods.none: No mods found
mods.hint: Place .jar in mods/ folder next to the game
mods.author: Author
mods.version: Version
mods.refresh: Refresh

# === MULTIPLAYER ===
mp.title: MULTIPLAYER
mp.ip: Host IP
mp.host: Create server
mp.join: Connect
mp.saved: Saved servers
mp.add: Add server
mp.refresh: Refresh
mp.none: No saved servers
mp.hint: Port 25565. Host starts the server.
mp.back: Back [Esc]
mp.ip_format: "IP: "
mp.port: Port
mp.connecting: Connecting to
mp.waiting: Waiting for world from host
mp.connected: World received from host!
mp.you_playing: You are playing in a shared world with other players.
mp.server_started: Server started on port 25565
mp.others_connect: Other players can connect to your IP
mp.failed: Failed to connect
mp.connection_lost: Connection lost
mp.player_joined: player joined
mp.player_left: player left

# === LOADING ===
loading.title: Loading world...
loading.wait: Waiting for world from host
loading.back: Cancel [Esc]

# === DEATH ===
death.title: YOU DIED
death.respawn: Respawn
death.menu: Menu
death.keys: [ R ] Respawn    [ Q ] Menu

# === PAUSE ===
pause.title: PAUSED
pause.resume: Resume [Esc]
pause.save: Save [S]
pause.menu: Menu [Q]

# === WORLD ===
world.select: World Select
world.create: Create World
world.seed: Seed (empty = random world)
world.create_btn: Create [Enter]
world.cancel: Cancel [Esc]
world.hint: World 2400×400 blocks. Same seed = same world.
world.play: Play [Enter]
world.delete: Delete [Del]
world.new: Create [N]
world.back: Back [Esc]
world.size: Size
world.empty: No worlds yet. Create a new one!

# === ACHIEVEMENTS ===
ach.title: ACHIEVEMENTS
ach.unlocked: Unlocked
ach.back: Back [Esc]

# === CHANGELOG ===
changelog.title: WHAT'S NEW
changelog.back: Back [Esc]

# === CHARACTER ===
char.title: CHARACTER
char.skin: Skin
char.load: Load skin
char.remove: Remove skin
char.change: Change skin
char.hint: Put .png in skin/ folder
char.folder: Folder
char.refresh: Refresh
char.no_skins: No skins found
char.active: active
char.back: Back [Esc]
char.skin_select: SKIN SELECT
char.skin_hint: Put any .png in /skin folder to see it here
char.skin_folder: Folder
char.hair: Hair
char.skin_color: Skin
char.shirt_color: Shirt
char.pants_color: Pants
char.hair_color: Hair
char.hair_short: Short
char.hair_long: Long
char.hair_bald: Bald

# === DATAPACKS ===
dp.title: DATAPACKS
dp.hint: datapacks/ folder — put .json files here
dp.back: Back [Esc]

# === UI ===
ui.item.dirt: Dirt
ui.item.stone: Stone
ui.item.grass: Grass
ui.item.sand: Sand
ui.item.wood: Wood
ui.item.leaves: Leaves
ui.item.coal: Coal Ore
ui.item.iron: Iron Ore
ui.item.gold: Gold Ore
ui.item.diamond: Diamond Ore
ui.item.copper_ore: Copper Ore
ui.item.emerald: Emerald Ore
ui.item.iron_ingot: Iron Ingot
ui.item.gold_ingot: Gold Ingot
ui.item.copper_ingot: Copper Ingot
ui.item.diamond_gem: Diamond
ui.item.emerald_gem: Emerald
ui.item.coal_item: Coal
ui.item.coin_gold: Gold Coin
ui.item.stick: Stick
ui.item.clock: Clock
ui.item.sword_wood: Wooden Sword
ui.item.sword_stone: Stone Sword
ui.item.sword_iron: Iron Sword
ui.item.sword_diamond: Diamond Sword
ui.item.sword_copper: Copper Sword
ui.item.pick_wood: Wooden Pickaxe
ui.item.pick_stone: Stone Pickaxe
ui.item.pick_iron: Iron Pickaxe
ui.item.pick_diamond: Diamond Pickaxe
ui.item.pick_copper: Copper Pickaxe
ui.item.axe_wood: Wooden Axe
ui.item.axe_stone: Stone Axe
ui.item.axe_iron: Iron Axe
ui.item.axe_diamond: Diamond Axe
ui.item.axe_copper: Copper Axe
ui.item.heart: Heart
ui.item.hunger: Hunger
ui.item.xp: XP
ui.button.ok: OK
ui.button.cancel: Cancel
ui.button.back: Back
ui.button.load: Load
ui.button.save: Save
ui.button.remove: Remove
ui.button.refresh: Refresh

# === PLAYER ===
player.day: DAY
player.night: NIGHT
player.creative: CREATIVE
player.survival: SURVIVAL
player.host: HOST
player.client: CLIENT
player.death: You died!
player.welcome: Welcome to TerrariaMini!
player.name: Player
""";
}