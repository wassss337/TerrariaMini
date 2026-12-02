package terrariamini;

import java.awt.Color;
import java.awt.image.BufferedImage;

public interface TerrariaMiniAPI {
    String getName();
    String getVersion();

    default String getAuthor() { return "Unknown"; }
    default String getDescription() { return "No description"; }
    default BufferedImage getIcon() { return null; }

    // ==================== ЖИЗНЕННЫЙ ЦИКЛ ====================
    default void onLoad(GameContext ctx) {}
    default void onUnload(GameContext ctx) {}
    default void onTick(GameContext ctx) {}
    default void onPlayerJoin(GameContext ctx) {}
    default void onPlayerDeath(GameContext ctx) {}
    default void onWorldSave(GameContext ctx) {}
    default void onWorldLoad(GameContext ctx) {}

    // ==================== СОБЫТИЯ МИРА ====================
    default void onBlockBreak(GameContext ctx, int x, int y, int blockId) {}
    default void onBlockPlace(GameContext ctx, int x, int y, int blockId) {}
    default void onMonsterKilled(GameContext ctx, int monsterType) {}
    default void onMonsterSpawn(GameContext ctx, int monsterType, double x, double y) {}
    default void onItemPickup(GameContext ctx, int itemId, int count) {}
    default void onItemDrop(GameContext ctx, int itemId, int count) {}
    default void onCraft(GameContext ctx, int resultId, int count) {}
    default void onTrade(GameContext ctx, int giveId, int getId) {}
    default void onDamage(GameContext ctx, double dmg) {}
    default void onHeal(GameContext ctx, double amount) {}
    default void onLevelUp(GameContext ctx, int newLevel) {}

    // ==================== ВВОД ====================
    default boolean onKeyPress(GameContext ctx, int keyCode) { return false; }
    default boolean onMouseClick(GameContext ctx, int x, int y, int button) { return false; }

    // ==================== КОМАНДЫ ====================
    default void onCommand(GameContext ctx, String[] args) {}

    // ==================== РЕГИСТРАЦИЯ ====================
    default void registerRecipes(RecipeRegistry registry) {}
    default void registerContent(ModManager.ModRegistry registry) {}

    // ==================== РЕНДЕР ====================
    default void onPreRenderWorld(GameContext ctx, Object g, int camX, int camY) {}
    default void onPostRenderWorld(GameContext ctx, Object g, int camX, int camY) {}
    default void onPreRenderHUD(GameContext ctx, Object g) {}
    default void onPostRenderHUD(GameContext ctx, Object g) {}

    // ==================== ТЕКСТУРЫ / ЗВУКИ / ЦВЕТА ====================
    default BufferedImage getBlockTexture(int blockId) { return null; }
    default BufferedImage getMonsterTexture(int monsterType) { return null; }
    default BufferedImage getPlayerTexture() { return null; }
    default BufferedImage getUITexture(String key) { return null; }
    default BufferedImage getItemTexture(int itemId) { return null; }
    default byte[] getSound(int soundId) { return null; }
    default Color getBlockColor(int blockId) { return null; }
    default Color getItemColor(int itemId) { return null; }
}