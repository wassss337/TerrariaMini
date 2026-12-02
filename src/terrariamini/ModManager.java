package terrariamini;

import java.awt.image.BufferedImage;
import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.util.*;

public final class ModManager {
    private static final List<TerrariaMiniAPI> mods = new ArrayList<>();
    private static final List<URLClassLoader> loaders = new ArrayList<>();
    private static GameContext ctx;

    private ModManager() {}

    public static void loadAll(GameContext context) {
        long start = System.currentTimeMillis();
        TerrariaMini.log("mod", false, false, "TerrariaMiniModsLoader", "Mods Loading");
        ctx = context;
        mods.clear();
        closeAll();

        File dir = new File("mods");
        dir.mkdirs();
        File[] jars = dir.listFiles((d, n) -> n.toLowerCase().endsWith(".jar"));
        if (jars == null || jars.length == 0) {
            TerrariaMini.log("mod", false, true, "TerrariaMiniModsLoader", "mods/ is empty");
            return;
        }

        TerrariaMini.log("mod", false, false, "TerrariaMiniModsLosder", "Found mod count: " + jars.length);
        for (File jar : jars) {
            TerrariaMini.log("mod", false, false, "TerrariaMiniModsLoader", "Mods: " + jar.getName());
            try {
                URLClassLoader cl = new URLClassLoader(
                        new URL[]{ jar.toURI().toURL() },
                        TerrariaMini.class.getClassLoader());
                loaders.add(cl);

                List<String> classes = readClassNames(jar);
                int loaded = 0;
                for (String cn : classes) {
                    try {
                        Class<?> c = Class.forName(cn, true, cl);
                        if (TerrariaMiniAPI.class.isAssignableFrom(c)
                                && !c.isInterface()
                                && !Modifier.isAbstract(c.getModifiers())) {
                            TerrariaMiniAPI mod = (TerrariaMiniAPI) c.getDeclaredConstructor().newInstance();
                            mods.add(mod);
                            TerrariaMini.log("mod", false, false, "TerrariaMiniModsLoader", mod.getName() + " v" + mod.getVersion());
                            TerrariaMini.log("mod", false, false, "TerrariaMiniModsLoader", "Author: " + mod.getAuthor());
                            TerrariaMini.log("mod", false, false, "TerrariaMiniModsLoader", "Description: " + mod.getDescription());
                            try { mod.registerContent(new ModRegistry(mod.getName())); TerrariaMini.log("mod", false, false, "TerrariaMiniModsLoader", "RegisterContent Load Done"); }
                            catch (Throwable t) { TerrariaMini.log("mod", true, false, "TerrariaMiniModsLoader", "Register Content Error " + t); }
                            try { mod.onLoad(ctx); TerrariaMini.log("mod", false, false, "TerrariaMiniModsLoader", "OnLoad Done"); }
                            catch (Throwable t) { TerrariaMini.log("mod", true, false, "TerrariaMiniModsLoader", "OnLoad Error " + t); }
                            try { mod.registerRecipes(new RecipeRegistry(TerrariaMini.Crafting.recipes)); TerrariaMini.log("mod", false, false, "TerrariaMiniModsLoader", "Recipes Load Done"); }
                            catch (Throwable t) { TerrariaMini.log("mod", true, false, "TerrariaMiniModsLoader", "Recipes Load Error"); }
                            loaded++;
                        }
                    } catch (Throwable t) {
                        TerrariaMini.log("mod", true, false, "TerrariaMiniModsLoader", "Error" + cn + ": " + t);
                    }
                }
                if (loaded == 0) TerrariaMini.log("mod", false, true, "TerrariaMiniModsLoader", "No Mods in mods/");
            } catch (Throwable t) {
                TerrariaMini.log("mod", true, false, "TerrariaMiniModsLoader", "Error to load .jar");
            }
        }
        TerrariaMini.log("mod", false, false, "TerrariaMiniModsLoader", "Mods total: "  + mods.size() + " (" + (System.currentTimeMillis() - start) + " ms)");
    }

    public static List<TerrariaMiniAPI> getLoadedMods() { return new ArrayList<>(mods); }

    // ==================== ТЕКСТУРЫ / ЗВУКИ / ЦВЕТА ====================
    public static BufferedImage getModBlockTexture(int id) { for (TerrariaMiniAPI m : mods) { try { BufferedImage i = m.getBlockTexture(id); if (i != null) return i; } catch (Throwable ignored) {} } return null; }
    public static BufferedImage getModMonsterTexture(int id) { for (TerrariaMiniAPI m : mods) { try { BufferedImage i = m.getMonsterTexture(id); if (i != null) return i; } catch (Throwable ignored) {} } return null; }
    public static BufferedImage getModPlayerTexture() { for (TerrariaMiniAPI m : mods) { try { BufferedImage i = m.getPlayerTexture(); if (i != null) return i; } catch (Throwable ignored) {} } return null; }
    public static BufferedImage getModUITexture(String key) { for (TerrariaMiniAPI m : mods) { try { BufferedImage i = m.getUITexture(key); if (i != null) return i; } catch (Throwable ignored) {} } return null; }
    public static BufferedImage getModItemTexture(int id) { for (TerrariaMiniAPI m : mods) { try { BufferedImage i = m.getItemTexture(id); if (i != null) return i; } catch (Throwable ignored) {} } return null; }
    public static byte[] getModSound(int id) { for (TerrariaMiniAPI m : mods) { try { byte[] s = m.getSound(id); if (s != null) return s; } catch (Throwable ignored) {} } return null; }
    public static java.awt.Color getModBlockColor(int id) { for (TerrariaMiniAPI m : mods) { try { java.awt.Color c = m.getBlockColor(id); if (c != null) return c; } catch (Throwable ignored) {} } return null; }
    public static java.awt.Color getModItemColor(int id) { for (TerrariaMiniAPI m : mods) { try { java.awt.Color c = m.getItemColor(id); if (c != null) return c; } catch (Throwable ignored) {} } return null; }

    // ==================== СОБЫТИЯ ====================
    public static void tick() { for (TerrariaMiniAPI m : mods) try { m.onTick(ctx); } catch (Throwable t) { t.printStackTrace(); } }
    public static void playerJoin() { for (TerrariaMiniAPI m : mods) try { m.onPlayerJoin(ctx); } catch (Throwable t) {} }
    public static void playerDeath() { for (TerrariaMiniAPI m : mods) try { m.onPlayerDeath(ctx); } catch (Throwable t) {} }
    public static void worldSave() { for (TerrariaMiniAPI m : mods) try { m.onWorldSave(ctx); } catch (Throwable t) {} }
    public static void worldLoad() { for (TerrariaMiniAPI m : mods) try { m.onWorldLoad(ctx); } catch (Throwable t) {} }
    public static void blockBreak(int x, int y, int id) { for (TerrariaMiniAPI m : mods) try { m.onBlockBreak(ctx, x, y, id); } catch (Throwable t) {} }
    public static void blockPlace(int x, int y, int id) { for (TerrariaMiniAPI m : mods) try { m.onBlockPlace(ctx, x, y, id); } catch (Throwable t) {} }
    public static void monsterKilled(int type) { for (TerrariaMiniAPI m : mods) try { m.onMonsterKilled(ctx, type); } catch (Throwable t) {} }
    public static void monsterSpawn(int type, double x, double y) { for (TerrariaMiniAPI m : mods) try { m.onMonsterSpawn(ctx, type, x, y); } catch (Throwable t) {} }
    public static void itemPickup(int id, int count) { for (TerrariaMiniAPI m : mods) try { m.onItemPickup(ctx, id, count); } catch (Throwable t) {} }
    public static void itemDrop(int id, int count) { for (TerrariaMiniAPI m : mods) try { m.onItemDrop(ctx, id, count); } catch (Throwable t) {} }
    public static void craft(int resultId, int count) { for (TerrariaMiniAPI m : mods) try { m.onCraft(ctx, resultId, count); } catch (Throwable t) {} }
    public static void trade(int giveId, int getId) { for (TerrariaMiniAPI m : mods) try { m.onTrade(ctx, giveId, getId); } catch (Throwable t) {} }
    public static void damage(double dmg) { for (TerrariaMiniAPI m : mods) try { m.onDamage(ctx, dmg); } catch (Throwable t) {} }
    public static void heal(double amount) { for (TerrariaMiniAPI m : mods) try { m.onHeal(ctx, amount); } catch (Throwable t) {} }
    public static void levelUp(int lvl) { for (TerrariaMiniAPI m : mods) try { m.onLevelUp(ctx, lvl); } catch (Throwable t) {} }

    public static boolean keyPress(int code) {
        for (TerrariaMiniAPI m : mods) try { if (m.onKeyPress(ctx, code)) return true; } catch (Throwable t) {}
        return false;
    }

    public static boolean mouseClick(int x, int y, int btn) {
        for (TerrariaMiniAPI m : mods) try { if (m.onMouseClick(ctx, x, y, btn)) return true; } catch (Throwable t) {}
        return false;
    }

    public static void renderPreWorld(Object g, int camX, int camY) { for (TerrariaMiniAPI m : mods) try { m.onPreRenderWorld(ctx, g, camX, camY); } catch (Throwable t) {} }
    public static void renderPostWorld(Object g, int camX, int camY) { for (TerrariaMiniAPI m : mods) try { m.onPostRenderWorld(ctx, g, camX, camY); } catch (Throwable t) {} }
    public static void renderPreHUD(Object g) { for (TerrariaMiniAPI m : mods) try { m.onPreRenderHUD(ctx, g); } catch (Throwable t) {} }
    public static void renderPostHUD(Object g) { for (TerrariaMiniAPI m : mods) try { m.onPostRenderHUD(ctx, g); } catch (Throwable t) {} }

    public static boolean dispatchCommand(String[] args) {
        if (ctx == null || mods.isEmpty()) return false;
        for (TerrariaMiniAPI m : mods) try { m.onCommand(ctx, args); } catch (Throwable t) {}
        return true;
    }

    public static void closeAll() {
        for (URLClassLoader cl : loaders) try { cl.close(); } catch (Exception ignored) {}
        loaders.clear();
        mods.clear();
    }

    private static List<String> readClassNames(File jar) throws IOException {
        List<String> names = new ArrayList<>();
        try (java.util.zip.ZipFile zf = new java.util.zip.ZipFile(jar)) {
            Enumeration<? extends java.util.zip.ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                String n = en.nextElement().getName();
                if (n.endsWith(".class") && !n.contains("$")) names.add(n.substring(0, n.length() - 6).replace('/', '.'));
            }
        }
        return names;
    }

    // ==================== MOD REGISTRY ====================
    public static final class ModRegistry {
        private final String modName;
        public ModRegistry(String modName) { this.modName = modName; }

        public ItemBuilder item(String key) { return new ItemBuilder(key); }
        public BlockBuilder block(String key) { return new BlockBuilder(key); }
        public MobDef mob(String key, int hp, int dmg) { return Mobs.register(modName + ":" + key, hp, dmg); }
        public void mechanic(String id, Mechanic m) { Mechanics.register(modName + ":" + id, m); }
        public void recipe(int resId, int resCnt, int[] ingIds, int[] ingCnts, boolean needsTable) {
            TerrariaMini.Crafting.recipes.add(new TerrariaMini.Crafting.Recipe(resId, resCnt, ingIds, ingCnts, needsTable, "mod:" + modName));
        }
        public void command(String name, CommandHandler h) { Commands.register(name, h); }

        public interface Mechanic {
            void onTick(GameContext ctx);
            default void onPlayerJoin(GameContext ctx) {}
            default void onBlockBreak(GameContext ctx, int x, int y, int blockId) {}
        }
        public interface CommandHandler {
            void execute(GameContext ctx, String[] args);
            default List<String> complete(GameContext ctx, String[] args) { return List.of(); }
        }

        public final class ItemBuilder {
            private final String key;
            private String name;
            private int maxStack = 999, maxDur = 0;
            private String tooltip = "";
            private java.util.function.BiConsumer<GameContext, ItemStack> onUse = null;
            private java.awt.image.BufferedImage texture = null;
            private java.awt.Color color = null;

            private ItemBuilder(String k) { key = modName + ":" + k; name = k; }
            public ItemBuilder name(String n) { name = n; return this; }
            public ItemBuilder maxStack(int n) { maxStack = n; return this; }
            public ItemBuilder durability(int n) { maxDur = n; return this; }
            public ItemBuilder tooltip(String t) { tooltip = t; return this; }
            public ItemBuilder texture(java.awt.image.BufferedImage img) { texture = img; return this; }
            public ItemBuilder color(java.awt.Color c) { color = c; return this; }
            public ItemBuilder onUse(java.util.function.BiConsumer<GameContext, ItemStack> a) { onUse = a; return this; }

            public ItemDef build() {
                ItemDef d = Items.register(key, name, maxStack, maxDur, tooltip);
                if (onUse != null) ItemUse.register(d.numericId, onUse);
                if (texture != null) Items.setTextures(d.numericId, texture);
                if (color != null) Items.setColor(d.numericId, color);
                return d;
            }
        }

        public final class BlockBuilder {
            private final String key;
            private String name;
            private boolean solid = true;
            private int hardness = 2, light = 0;
            private java.awt.image.BufferedImage texture = null;
            private java.awt.Color color = null;

            private BlockBuilder(String k) { key = modName + ":" + k; name = k; }
            public BlockBuilder name(String n) { name = n; return this; }
            public BlockBuilder solid(boolean s) { solid = s; return this; }
            public BlockBuilder hardness(int h) { hardness = h; return this; }
            public BlockBuilder light(int l) { light = l; return this; }
            public BlockBuilder texture(java.awt.image.BufferedImage img) { texture = img; return this; }
            public BlockBuilder color(java.awt.Color c) { color = c; return this; }

            public BlockDef build() {
                BlockDef d = Blocks.register(key, name, solid, hardness, light);
                if (texture != null) Blocks.setTextures(d.numericId, texture);
                if (color != null) Blocks.setColor(d.numericId, color);
                return d;
            }
        }
    }

    // ---------- ITEM REGISTRY ----------
    public static final class ItemDef implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String key, name, tooltip;
        public final int numericId, maxStack, maxDurability;
        ItemDef(String k, String n, int id, int ms, int md, String t) {
            key = k; name = n; numericId = id; maxStack = ms; maxDurability = md; tooltip = t;
        }
    }
    public static final class Items {
        private static final Map<String, ItemDef> byKey = new LinkedHashMap<>();
        private static final Map<Integer, ItemDef> byId = new HashMap<>();
        private static final Map<Integer, BufferedImage> textures = new HashMap<>();
        private static final Map<Integer, java.awt.Color> colors = new HashMap<>();
        private static int nextId = 1000;
        public static ItemDef register(String k, String n, int ms, int md, String t) {
            ItemDef d = new ItemDef(k, n, nextId++, ms, md, t);
            byKey.put(k, d); byId.put(d.numericId, d); return d;
        }
        public static ItemDef get(String k) { return byKey.get(k); }
        public static ItemDef get(int id) { return byId.get(id); }
        public static Collection<ItemDef> all() { return byKey.values(); }
        public static void setTextures(int id, BufferedImage img) { textures.put(id, img); }
        public static void setColor(int id, java.awt.Color c) { colors.put(id, c); }
        public static BufferedImage getTexture(int id) { return textures.get(id); }
        public static java.awt.Color getColor(int id) { return colors.get(id); }
        public static ItemStack create(String k, int c) {
            ItemDef d = byKey.get(k); if (d == null) return null;
            ItemStack s = new ItemStack(d.numericId, c);
            s.maxDurability = d.maxDurability; s.durability = d.maxDurability;
            return s;
        }
    }

    // ---------- BLOCK REGISTRY ----------
    public static final class BlockDef implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String key, name;
        public final boolean solid;
        public final int numericId, hardness, light;
        BlockDef(String k, String n, int id, boolean s, int h, int l) {
            key = k; name = n; numericId = id; solid = s; hardness = h; light = l;
        }
    }
    public static final class Blocks {
        private static final Map<String, BlockDef> byKey = new LinkedHashMap<>();
        private static final Map<Integer, BlockDef> byId = new HashMap<>();
        private static final Map<Integer, BufferedImage> textures = new HashMap<>();
        private static final Map<Integer, java.awt.Color> colors = new HashMap<>();
        private static int nextId = 2000;
        public static BlockDef register(String k, String n, boolean s, int h, int l) {
            BlockDef d = new BlockDef(k, n, nextId++, s, h, l);
            byKey.put(k, d); byId.put(d.numericId, d); return d;
        }
        public static BlockDef get(String k) { return byKey.get(k); }
        public static BlockDef get(int id) { return byId.get(id); }
        public static Collection<BlockDef> all() { return byKey.values(); }
        public static void setTextures(int id, BufferedImage img) { textures.put(id, img); }
        public static void setColor(int id, java.awt.Color c) { colors.put(id, c); }
        public static BufferedImage getTexture(int id) { return textures.get(id); }
        public static java.awt.Color getColor(int id) { return colors.get(id); }
    }

    // ---------- MOB REGISTRY ----------
    public static final class MobDef implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String key; public final int hp, damage;
        MobDef(String k, int h, int d) { key = k; hp = h; damage = d; }
    }
    public static final class Mobs {
        private static final Map<String, MobDef> byKey = new LinkedHashMap<>();
        private static final Map<Integer, MobDef> byId = new HashMap<>();
        private static final Map<Integer, BufferedImage> textures = new HashMap<>();
        private static int nextId = 5000;
        public static MobDef register(String k, int h, int d) {
            MobDef m = new MobDef(k, h, d);
            byKey.put(k, m); byId.put(nextId++, m); return m;
        }
        public static MobDef get(String k) { return byKey.get(k); }
        public static MobDef get(int id) { return byId.get(id); }
        public static void setTextures(int id, BufferedImage img) { textures.put(id, img); }
        public static BufferedImage getTexture(int id) { return textures.get(id); }
    }

    public static final class Mechanics {
        private static final Map<String, ModRegistry.Mechanic> all = new LinkedHashMap<>();
        public static void register(String id, ModRegistry.Mechanic m) { all.put(id, m); }
        public static Collection<ModRegistry.Mechanic> all() { return all.values(); }
    }

    public static final class ItemUse {
        private static final Map<Integer, java.util.function.BiConsumer<GameContext, ItemStack>> map = new HashMap<>();
        public static void register(int id, java.util.function.BiConsumer<GameContext, ItemStack> fn) { map.put(id, fn); }
        public static java.util.function.BiConsumer<GameContext, ItemStack> get(int id) { return map.get(id); }
    }

    public static final class Commands {
        private static final Map<String, ModRegistry.CommandHandler> all = new HashMap<>();
        public static void register(String n, ModRegistry.CommandHandler h) { all.put(n, h); }
        public static ModRegistry.CommandHandler get(String n) { return all.get(n); }
        public static Set<String> names() { return all.keySet(); }
    }

    public static final class Sounds {
        private static final Map<Integer, byte[]> custom = new HashMap<>();
        public static void register(int soundId, byte[] data) { custom.put(soundId, data); }
        public static byte[] get(int soundId) { return custom.get(soundId); }
    }

    public static final class TexturesRegistry {
        private static final Map<Integer, BufferedImage> blockTex = new HashMap<>();
        private static final Map<Integer, java.awt.Color> blockCol = new HashMap<>();
        private static final Map<Integer, BufferedImage> mobTex = new HashMap<>();
        public static void setBlockTexture(int id, BufferedImage img) { blockTex.put(id, img); }
        public static void setBlockColor(int id, java.awt.Color c) { blockCol.put(id, c); }
        public static void setMobTexture(int id, BufferedImage img) { mobTex.put(id, img); }
        public static BufferedImage getBlockTexture(int id) { return blockTex.get(id); }
        public static java.awt.Color getBlockColor(int id) { return blockCol.get(id); }
        public static BufferedImage getMobTexture(int id) { return mobTex.get(id); }
    }
}