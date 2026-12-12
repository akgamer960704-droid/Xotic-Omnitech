package net.xoticstudioz.omnitech.client.smartphone;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.registries.ForgeRegistries;
import net.xoticstudioz.omnitech.network.ModNetwork;
import net.xoticstudioz.omnitech.network.packet.AccountActionPacket;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Clean-room rendering & logic modules for advanced Smartphone apps:
 * GPS (2D/3D interactive terrain heightmap), BuildCalc, XPlay (Snake / 2048 / Minesweeper),
 * Weather & Slime Chunk Radar, BioScan, Mob Dex, and Craft Companion.
 */
public final class SmartphoneAppsHelper {
    private SmartphoneAppsHelper() {}

    /** Renders clean-room 2D Top-Down OR interactive 3D Isometric Terrain Map directly from client chunks. */
    public static void renderGpsTerrainMap(GuiGraphics g, Font font, int x, int y, int w, int h,
                                           boolean mode3D, float yawDeg) {
        Minecraft mc = Minecraft.getInstance();
        g.fill(x, y, x + w, y + h, 0xFF0A141D);
        g.fill(x, y, x + w, y + 1, 0xFF56E4F8);
        if (mc.player == null || mc.level == null) return;

        Level level = mc.level;
        int px = mc.player.blockPosition().getX();
        int pz = mc.player.blockPosition().getZ();
        int py = mc.player.blockPosition().getY();
        int radius = mode3D ? 12 : 16;

        if (!mode3D) {
            int cellW = Math.max(2, w / (radius * 2 + 1));
            int cellH = Math.max(2, h / (radius * 2 + 1));
            int ox = x + (w - cellW * (radius * 2 + 1)) / 2;
            int oy = y + (h - cellH * (radius * 2 + 1)) / 2;

            for (int dz = -radius; dz <= radius; dz++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    int wx = px + dx * 2;
                    int wz = pz + dz * 2;
                    int sy = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz);
                    BlockState st = level.getBlockState(new BlockPos(wx, Math.max(level.getMinBuildHeight(), sy - 1), wz));
                    int col = shadeHeightColor(st, sy - py);
                    int cx = ox + (dx + radius) * cellW;
                    int cy = oy + (dz + radius) * cellH;
                    g.fill(cx, cy, cx + cellW, cy + cellH, col);
                }
            }
            // Center player arrow
            g.fill(x + w / 2 - 2, y + h / 2 - 2, x + w / 2 + 2, y + h / 2 + 2, 0xFFFF4455);
            g.drawString(font, "N", x + w / 2 - 2, y + 3, 0xFF77E9FA, false);
        } else {
            // Interactive 3D Isometric Terrain Projection (rotatable by yawDeg)
            double rad = Math.toRadians(yawDeg);
            double cos = Math.cos(rad);
            double sin = Math.sin(rad);
            int centerX = x + w / 2;
            int centerY = y + h / 2 + 10;

            for (int dz = -radius; dz <= radius; dz++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    int wx = px + dx * 2;
                    int wz = pz + dz * 2;
                    int sy = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz);
                    BlockState st = level.getBlockState(new BlockPos(wx, Math.max(level.getMinBuildHeight(), sy - 1), wz));
                    int relH = Mth.clamp(sy - py, -24, 24);

                    double rx = dx * cos - dz * sin;
                    double rz = dx * sin + dz * cos;
                    int sx = centerX + (int) ((rx - rz) * 3.1);
                    int syt = centerY + (int) ((rx + rz) * 1.55) - (int) (relH * 0.85);

                    if (sx >= x + 2 && sx <= x + w - 4 && syt >= y + 2 && syt <= y + h - 4) {
                        int col = shadeHeightColor(st, relH);
                        int sideCol = darken(col, 0.65F);
                        g.fill(sx, syt, sx + 4, syt + 3, col);
                        g.fill(sx, syt + 3, sx + 4, Math.min(y + h - 2, syt + 6), sideCol);
                    }
                }
            }
            // Player marker
            g.fill(centerX - 2, centerY - 5, centerX + 2, centerY - 1, 0xFFFF4455);
            g.drawString(font, "3D TERRAIN", x + 4, y + 3, 0xFF77E9FA, false);
        }
    }

    private static int shadeHeightColor(BlockState st, int relH) {
        if (!st.getFluidState().isEmpty()) return 0xFF1F6FA8;
        int base = 0xFF3A7D4F;
        String name = st.getBlock().getDescriptionId().toLowerCase(Locale.ROOT);
        if (name.contains("sand")) base = 0xFFCDB97E;
        else if (name.contains("snow") || name.contains("ice")) base = 0xFFD6EEF8;
        else if (name.contains("stone") || name.contains("deepslate")) base = 0xFF6B747E;
        else if (name.contains("wood") || name.contains("log") || name.contains("plank")) base = 0xFF7D5A38;

        float factor = Mth.clamp(1.0F + relH * 0.015F, 0.55F, 1.35F);
        int r = Mth.clamp((int) (((base >> 16) & 0xFF) * factor), 0, 255);
        int gr = Mth.clamp((int) (((base >> 8) & 0xFF) * factor), 0, 255);
        int b = Mth.clamp((int) ((base & 0xFF) * factor), 0, 255);
        return 0xFF000000 | (r << 16) | (gr << 8) | b;
    }

    private static int darken(int argb, float f) {
        int r = (int) (((argb >> 16) & 0xFF) * f);
        int gr = (int) (((argb >> 8) & 0xFF) * f);
        int b = (int) ((argb & 0xFF) * f);
        return 0xFF000000 | (r << 16) | (gr << 8) | b;
    }

    /** Deterministic Minecraft Slime Chunk checker for client-side Weather & Radar. */
    public static boolean isSlimeChunk(long seed, int chunkX, int chunkZ) {
        Random rnd = new Random(
                seed + (long) (chunkX * chunkX * 0x4c1906)
                        + (long) (chunkX * 0x5ac0db)
                        + (long) (chunkZ * chunkZ) * 0x4307a7L
                        + (long) (chunkZ * 0x5f24f) ^ 0x3ad8025fL
        );
        return rnd.nextInt(10) == 0;
    }

    public static String getWeatherLightSummary() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return "Offline";
        BlockPos pos = mc.player.blockPosition();
        int blockLight = mc.level.getBrightness(LightLayer.BLOCK, pos);
        int skyLight = mc.level.getBrightness(LightLayer.SKY, pos);
        String weather = mc.level.isThundering() ? "THUNDERSTORM" : (mc.level.isRaining() ? "RAINING" : "CLEAR");
        String spawnSafe = blockLight > 0 ? "Spawn-Safe (Block Light " + blockLight + ")" : "DARK! Hostiles can spawn";
        return weather + " | Sky:" + skyLight + " | " + spawnSafe;
    }

    /** BioScan field probe: scans looked-at mob or inspects looked-at crop growth %. */
    public static String runBioScanProbe(String accountUsername) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return "No target in view.";
        HitResult hit = mc.hitResult;
        if (hit instanceof EntityHitResult ehr) {
            Entity ent = ehr.getEntity();
            ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(ent.getType());
            String id = key != null ? key.toString() : "unknown";
            if (accountUsername != null && !accountUsername.isEmpty()) {
                CompoundTag tag = new CompoundTag();
                tag.putString("MobId", id);
                ModNetwork.sendToServer(new AccountActionPacket(AccountActionPacket.Action.ADD_BIOSCAN, accountUsername, tag));
            }
            if (ent instanceof LivingEntity lv) {
                return "SCANNED: " + ent.getType().getDescription().getString()
                        + " (" + id + ") HP: " + (int) lv.getHealth() + "/" + (int) lv.getMaxHealth();
            }
            return "SCANNED: " + id;
        }
        if (hit instanceof BlockHitResult bhr) {
            BlockState st = mc.level.getBlockState(bhr.getBlockPos());
            if (st.getBlock() instanceof CropBlock crop) {
                int age = crop.getAge(st);
                int max = crop.getMaxAge();
                int pct = (int) Math.round((age * 100.0) / Math.max(1, max));
                return "CROP: " + crop.getName().getString() + " " + pct + "% (" + age + "/" + max + ") | +1 XZ if 100% natural";
            }
            return "BLOCK: " + st.getBlock().getName().getString();
        }
        return "Aim at a mob or crop and press Scan.";
    }

    /** Dynamic Mob Dex query across all vanilla and modded EntityTypes. */
    public static List<String> searchMobDex(String query, int limit) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (EntityType<?> et : ForgeRegistries.ENTITY_TYPES.getValues()) {
            ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(et);
            if (key == null) continue;
            String name = et.getDescription().getString();
            String full = name + " [" + key + "]";
            if (q.isEmpty() || full.toLowerCase(Locale.ROOT).contains(q)) {
                out.add(full);
                if (out.size() >= limit) break;
            }
        }
        return out;
    }

    /** BuildCalc: computes exact block count & renders a 2D slice blueprint for Circle, Sphere, Dome, Arch, Spiral. */
    public static int renderBuildCalcBlueprint(GuiGraphics g, Font font, int x, int y, int size,
                                               String shape, int radius, int layer) {
        g.fill(x, y, x + size, y + size, 0xFF0A141D);
        int r = Mth.clamp(radius, 2, 14);
        int grid = r * 2 + 1;
        int cell = Math.max(3, (size - 8) / grid);
        int ox = x + (size - cell * grid) / 2;
        int oy = y + (size - cell * grid) / 2;

        int layerBlocks = 0;
        int totalBlocks = 0;

        if ("Circle".equals(shape) || "Arch".equals(shape)) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dx = -r; dx <= r; dx++) {
                    if ("Arch".equals(shape) && dz > 0) continue;
                    double dist = Math.hypot(dx, dz);
                    if (Math.abs(dist - r) <= 0.55) {
                        layerBlocks++;
                        g.fill(ox + (dx + r) * cell, oy + (dz + r) * cell,
                                ox + (dx + r + 1) * cell - 1, oy + (dz + r + 1) * cell - 1, 0xFF56E4F8);
                    }
                }
            }
            totalBlocks = layerBlocks;
        } else if ("Sphere".equals(shape) || "Dome".equals(shape)) {
            int minY = "Dome".equals(shape) ? 0 : -r;
            int clampedLayer = Mth.clamp(layer, minY, r);
            for (int dy = minY; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    for (int dx = -r; dx <= r; dx++) {
                        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                        if (Math.abs(d - r) <= 0.58) {
                            totalBlocks++;
                            if (dy == clampedLayer) {
                                layerBlocks++;
                                g.fill(ox + (dx + r) * cell, oy + (dz + r) * cell,
                                        ox + (dx + r + 1) * cell - 1, oy + (dz + r + 1) * cell - 1, 0xFFFFB347);
                            }
                        }
                    }
                }
            }
        } else {
            // Spiral staircase / tower
            for (int step = 0; step < r * 8; step++) {
                double ang = step * 0.45;
                int dx = (int) Math.round(Math.cos(ang) * r);
                int dz = (int) Math.round(Math.sin(ang) * r);
                totalBlocks++;
                if (step < r * 4) {
                    layerBlocks++;
                    g.fill(ox + (dx + r) * cell, oy + (dz + r) * cell,
                            ox + (dx + r + 1) * cell - 1, oy + (dz + r + 1) * cell - 1, 0xFF52E5A8);
                }
            }
        }
        g.drawString(font, "Layer: " + layerBlocks + " | Total: " + totalBlocks, x + 4, y + size - 10, 0xFFD7FDFF, false);
        return totalBlocks;
    }

    /** Craft Companion XP level math: total XP required from level 0 to target level. */
    public static int xpForLevel(int level) {
        if (level <= 16) return level * level + 6 * level;
        if (level <= 31) return (int) (2.5 * level * level - 40.5 * level + 360);
        return (int) (4.5 * level * level - 162.5 * level + 2220);
    }

    /** Playable XPlay Mini-Game State: Snake, 2048 & Minesweeper. */
    public static class ArcadeState {
        public String game = "snake"; // snake, 2048, minesweeper
        // Snake (10x10)
        public final List<int[]> snake = new ArrayList<>();
        public int sDx = 1, sDy = 0;
        public int foodX = 7, foodY = 5;
        public int snakeScore = 0;
        public boolean snakeOver = false;
        private long lastSnakeStep = 0L;

        // 2048 (4x4)
        public final int[][] board2048 = new int[4][4];
        public int score2048 = 0;

        // Minesweeper (6x6)
        public final boolean[][] mines = new boolean[6][6];
        public final boolean[][] revealed = new boolean[6][6];
        public int mineScore = 0;
        public boolean mineOver = false;

        private final Random rnd = new Random();

        public ArcadeState() {
            resetSnake();
            reset2048();
            resetMines();
        }

        public void resetSnake() {
            snake.clear();
            snake.add(new int[]{4, 5});
            snake.add(new int[]{3, 5});
            sDx = 1; sDy = 0;
            snakeScore = 0;
            snakeOver = false;
            foodX = 7; foodY = 5;
        }

        public void tickSnake(String accountUser) {
            if (!"snake".equals(game) || snakeOver) return;
            long now = System.currentTimeMillis();
            if (now - lastSnakeStep < 260L) return;
            lastSnakeStep = now;

            int[] head = snake.get(0);
            int nx = head[0] + sDx;
            int ny = head[1] + sDy;
            if (nx < 0 || nx >= 10 || ny < 0 || ny >= 10) {
                snakeOver = true;
                pushScore(accountUser, "snake", snakeScore);
                return;
            }
            for (int[] seg : snake) {
                if (seg[0] == nx && seg[1] == ny) {
                    snakeOver = true;
                    pushScore(accountUser, "snake", snakeScore);
                    return;
                }
            }
            snake.add(0, new int[]{nx, ny});
            if (nx == foodX && ny == foodY) {
                snakeScore += 10;
                foodX = rnd.nextInt(10);
                foodY = rnd.nextInt(10);
            } else {
                snake.remove(snake.size() - 1);
            }
        }

        public void reset2048() {
            for (int r = 0; r < 4; r++) for (int c = 0; c < 4; c++) board2048[r][c] = 0;
            score2048 = 0;
            spawn2048Tile();
            spawn2048Tile();
        }

        private void spawn2048Tile() {
            List<int[]> empty = new ArrayList<>();
            for (int r = 0; r < 4; r++) for (int c = 0; c < 4; c++) if (board2048[r][c] == 0) empty.add(new int[]{r, c});
            if (!empty.isEmpty()) {
                int[] pick = empty.get(rnd.nextInt(empty.size()));
                board2048[pick[0]][pick[1]] = rnd.nextInt(10) == 0 ? 4 : 2;
            }
        }

        public void move2048(int dir, String accountUser) { // 0=L, 1=R, 2=U, 3=D
            boolean moved = false;
            for (int i = 0; i < 4; i++) {
                int[] line = new int[4];
                for (int j = 0; j < 4; j++) {
                    line[j] = switch (dir) {
                        case 0 -> board2048[i][j];
                        case 1 -> board2048[i][3 - j];
                        case 2 -> board2048[j][i];
                        default -> board2048[3 - j][i];
                    };
                }
                int[] merged = compressMerge(line);
                for (int j = 0; j < 4; j++) {
                    int prev = switch (dir) {
                        case 0 -> board2048[i][j];
                        case 1 -> board2048[i][3 - j];
                        case 2 -> board2048[j][i];
                        default -> board2048[3 - j][i];
                    };
                    if (prev != merged[j]) moved = true;
                    switch (dir) {
                        case 0 -> board2048[i][j] = merged[j];
                        case 1 -> board2048[i][3 - j] = merged[j];
                        case 2 -> board2048[j][i] = merged[j];
                        default -> board2048[3 - j][i] = merged[j];
                    }
                }
            }
            if (moved) {
                spawn2048Tile();
                pushScore(accountUser, "2048", score2048);
            }
        }

        private int[] compressMerge(int[] line) {
            List<Integer> vals = new ArrayList<>();
            for (int v : line) if (v != 0) vals.add(v);
            int[] out = new int[4];
            int idx = 0;
            for (int i = 0; i < vals.size(); i++) {
                if (i + 1 < vals.size() && vals.get(i).equals(vals.get(i + 1))) {
                    int m = vals.get(i) * 2;
                    out[idx++] = m;
                    score2048 += m;
                    i++;
                } else {
                    out[idx++] = vals.get(i);
                }
            }
            return out;
        }

        public void resetMines() {
            for (int r = 0; r < 6; r++) for (int c = 0; c < 6; c++) { mines[r][c] = false; revealed[r][c] = false; }
            int placed = 0;
            while (placed < 6) {
                int r = rnd.nextInt(6), c = rnd.nextInt(6);
                if (!mines[r][c]) { mines[r][c] = true; placed++; }
            }
            mineScore = 0;
            mineOver = false;
        }

        public void clickMine(int r, int c, String accountUser) {
            if (mineOver || r < 0 || r >= 6 || c < 0 || c >= 6 || revealed[r][c]) return;
            revealed[r][c] = true;
            if (mines[r][c]) {
                mineOver = true;
                pushScore(accountUser, "minesweeper", mineScore);
            } else {
                mineScore += 5;
                pushScore(accountUser, "minesweeper", mineScore);
            }
        }

        public int adjacentMines(int r, int c) {
            int cnt = 0;
            for (int dr = -1; dr <= 1; dr++) for (int dc = -1; dc <= 1; dc++) {
                int nr = r + dr, nc = c + dc;
                if (nr >= 0 && nr < 6 && nc >= 0 && nc < 6 && mines[nr][nc]) cnt++;
            }
            return cnt;
        }

        private static void pushScore(String acc, String g, int sc) {
            if (acc == null || acc.isEmpty() || sc <= 0) return;
            CompoundTag tag = new CompoundTag();
            tag.putString("Game", g);
            tag.putInt("Score", sc);
            ModNetwork.sendToServer(new AccountActionPacket(AccountActionPacket.Action.SAVE_HIGHSCORE, acc, tag));
        }
    }
}
