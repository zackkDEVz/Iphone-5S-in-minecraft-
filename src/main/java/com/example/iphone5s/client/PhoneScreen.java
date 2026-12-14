package com.example.iphone5s.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Tela do iPhone 5S (branco) com interface estilo iOS 7. Tudo é desenhado por código. */
public class PhoneScreen extends Screen {
    // medidas do aparelho (unidades de design) e da tela
    static final int PW = 340, PH = 680, SX = 10, SY = 56, SW = 320, SH = 568;
    static final int LOCK = 0, HOME = 1, CAMERA = 2, PHOTOS = 3, SETTINGS = 4, CLOCK = 5, WEATHER = 6, GAME = 7;
    static final int BLUE = 0xFF007AFF;
    static final Locale PT = new Locale("pt", "BR");
    static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    static final String[] NAMES = {"Mensagens", "Calendário", "Fotos", "Câmera", "Tempo", "Relógio", "Notas", "Ajustes", "Cube Dash"};
    static final String[] WP_NAMES = {"Aurora", "Pôr do sol", "Oceano", "Menta", "Lavanda", "Noite"};
    static final int[][] WP = {
            {0xFF5B8DEF, 0xFFB06AD8, 0xFFF7A3B7},
            {0xFFFFB35A, 0xFFFF5E7E, 0xFF7A3FA0},
            {0xFF39D0F0, 0xFF2A6FD6, 0xFF1B2A6B},
            {0xFFB8F2E6, 0xFF6FD6B8, 0xFF2F8F86},
            {0xFFE3D4FA, 0xFF9D8DF1, 0xFF5E5CE6},
            {0xFF263353, 0xFF3A4A8A, 0xFF7B4FA8}};

    private static boolean unlockedOnce = false;

    private float k = 1f, ox, oy;
    private int app = LOCK;
    private String toast;
    private long toastUntil;
    private boolean homeDown, shotPending, hudChanged, prevHud;
    private long flashStart = -1, lastShot;
    private long lastNano;
    private File lastPhoto;
    private List<File> photoList = java.util.Collections.emptyList();
    private int photoView = -1;
    private float scroll, maxScroll;
    private int settingsPage;
    private final CubeDash game = new CubeDash();

    public PhoneScreen() {
        super(Text.literal("iPhone 5S"));
        if (unlockedOnce) app = HOME;
    }

    @Override
    protected void init() {
        k = (height - 8f) / PH;
        ox = (width - PW * k) / 2f;
        oy = (height - PH * k) / 2f;
        if (lastNano == 0) lastNano = System.nanoTime();
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void removed() {
        restoreHud();
        PhotoStore.clear();
    }

    // ------------------------------------------------------------ navegação

    private void enterApp(int a) {
        if (app == CAMERA) restoreHud();
        app = a;
        scroll = 0;
        photoView = -1;
        settingsPage = 0;
        if (a == CAMERA) {
            if (client != null && client.options != null) {
                prevHud = client.options.hudHidden;
                client.options.hudHidden = true;
                hudChanged = true;
            }
            refreshLastPhoto();
        }
        if (a == GAME) game.reset();
        if (a == PHOTOS) photoList = PhotoStore.photos();
    }

    private void restoreHud() {
        if (hudChanged && client != null && client.options != null) client.options.hudHidden = prevHud;
        hudChanged = false;
    }

    private void goHome() {
        if (app == LOCK) { unlockedOnce = true; app = HOME; return; }
        if (app != HOME) enterApp(HOME);
    }

    private void refreshLastPhoto() {
        List<File> l = PhotoStore.photos();
        lastPhoto = l.isEmpty() ? null : l.get(0);
    }

    private void toast(String s) { toast = s; toastUntil = System.currentTimeMillis() + 1800; }

    private void click(float pitch) {
        client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, pitch));
    }

    private static boolean in(double px, double py, int x, int y, int w, int h) {
        return px >= x && px < x + w && py >= y && py < y + h;
    }

    // ------------------------------------------------------------ entrada

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        double lx = (mx - ox) / k, ly = (my - oy) / k;
        double sx = lx - SX, sy = ly - SY;
        if (Math.hypot(lx - 170, ly - 652) <= 26) {
            homeDown = true;
            click(1f);
            goHome();
            return true;
        }
        if (in(sx, sy, 0, 0, SW, SH)) appClick(sx, sy);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        homeDown = false;
        if (app == GAME) game.release();
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double amount) {
        if (app == PHOTOS && photoView < 0) scroll = MathHelper.clamp(scroll - (float) amount * 40f, 0, maxScroll);
        else if (app == SETTINGS && settingsPage == 1)
            scroll = MathHelper.clamp(scroll - (float) Math.signum(amount) * 158f, 0, maxScroll);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (client.options.inventoryKey.matchesKey(key, scan)) { close(); return true; }
        boolean act = key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_ENTER;
        if (app == LOCK && act) { goHome(); return true; }
        if (app == CAMERA && act) { shutter(); return true; }
        if (app == GAME && (act || key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_W)) { game.press(); return true; }
        if (app == PHOTOS && photoView >= 0) {
            if (key == GLFW.GLFW_KEY_LEFT && photoView > 0) { photoView--; return true; }
            if (key == GLFW.GLFW_KEY_RIGHT && photoView < photoList.size() - 1) { photoView++; return true; }
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        if (app == GAME) game.release();
        return super.keyReleased(key, scan, mods);
    }

    @Override
    public void tick() {
        if (app == CAMERA && client != null && client.player != null) {
            long h = client.getWindow().getHandle();
            float dy = 0, dp = 0;
            if (InputUtil.isKeyPressed(h, GLFW.GLFW_KEY_LEFT)) dy -= 3f;
            if (InputUtil.isKeyPressed(h, GLFW.GLFW_KEY_RIGHT)) dy += 3f;
            if (InputUtil.isKeyPressed(h, GLFW.GLFW_KEY_UP)) dp -= 2f;
            if (InputUtil.isKeyPressed(h, GLFW.GLFW_KEY_DOWN)) dp += 2f;
            if (dy != 0 || dp != 0) {
                client.player.setYaw(client.player.getYaw() + dy);
                client.player.setPitch(MathHelper.clamp(client.player.getPitch() + dp, -90f, 90f));
            }
        }
    }

    private void shutter() {
        if (System.currentTimeMillis() - lastShot < 350) return;
        lastShot = System.currentTimeMillis();
        shotPending = true;
    }

    private void openIcon(int id) {
        click(1f);
        switch (id) {
            case 2: enterApp(PHOTOS); break;
            case 3: enterApp(CAMERA); break;
            case 4: enterApp(WEATHER); break;
            case 5: enterApp(CLOCK); break;
            case 7: enterApp(SETTINGS); break;
            case 8: enterApp(GAME); break;
            default: toast("Este app não está disponível"); break;
        }
    }

    private void appClick(double sx, double sy) {
        switch (app) {
            case LOCK:
                if (sy > 420) { click(1f); goHome(); }
                break;
            case HOME:
                for (int i = 0; i < 9; i++)
                    if (in(sx, sy, 20 + (i % 4) * 75, 36 + (i / 4) * 88, 60, 60)) { openIcon(i); return; }
                for (int i = 0; i < 4; i++)
                    if (in(sx, sy, 20 + i * 75, 490, 60, 60)) { openIcon(9 + i); return; }
                break;
            case CAMERA:
                if (Math.hypot(sx - 160, sy - 516) <= 30) shutter();
                else if (in(sx, sy, 20, 484, 56, 56)) { click(1f); enterApp(PHOTOS); }
                break;
            case PHOTOS: photosClick(sx, sy); break;
            case SETTINGS: settingsClick(sx, sy); break;
            case GAME: game.press(); break;
            default: break;
        }
    }

    private void photosClick(double sx, double sy) {
        int n = photoList.size();
        if (photoView < 0) {
            if (sy < 65) return;
            int col = (int) (sx / 80), row = (int) ((sy - 64 + scroll) / 80);
            int idx = row * 4 + col;
            if (col < 4 && sx % 80 < 79 && idx >= 0 && idx < n) { click(1f); photoView = idx; }
            return;
        }
        if (sy < 64) {
            if (sx < 110) { click(1f); photoView = -1; }
        } else if (sy >= 524) {
            File f = photoList.get(photoView);
            if (sx < 160) {
                PhotoStore.setWallpaper("p:" + f.getName());
                toast("Papel de parede definido");
            } else {
                PhotoStore.forget(f);
                f.delete();
                photoList = PhotoStore.photos();
                photoView = photoList.isEmpty() ? -1 : Math.min(photoView, photoList.size() - 1);
                toast("Foto apagada");
            }
            click(1f);
        } else if (sx < 70 && photoView > 0) photoView--;
        else if (sx > 250 && photoView < n - 1) photoView++;
    }

    private void settingsClick(double sx, double sy) {
        if (settingsPage == 0) {
            if (in(sx, sy, 0, 88, 320, 44)) { click(1f); settingsPage = 1; scroll = 0; }
            else if (in(sx, sy, 0, 132, 320, 44)) { click(1f); settingsPage = 2; }
            return;
        }
        if (sy < 64 && sx < 110) { click(1f); settingsPage = 0; scroll = 0; return; }
        if (settingsPage == 1 && sy > 65) {
            for (int i = 0; i < 6 + PhotoStore.customWallpapers().size(); i++) {
                int x = 17 + (i % 3) * 101, y = 72 + (i / 3) * 158 - (int) scroll;
                if (in(sx, sy, x, y, 84, 149)) {
                    if (i < 6) PhotoStore.setWallpaper("b:" + i);
                    else PhotoStore.setWallpaper("w:" + PhotoStore.customWallpapers().get(i - 6).getName());
                    click(1f);
                    toast("Papel de parede alterado");
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------ câmera

    private void takePhoto() {
        try {
            NativeImage full = ScreenshotRecorder.takeScreenshot(client.getFramebuffer());
            Window w = client.getWindow();
            float f = (float) full.getWidth() / w.getScaledWidth();
            int x = Math.max(0, Math.round((ox + SX * k) * f));
            int y = Math.max(0, Math.round((oy + SY * k) * f));
            int cw = Math.min(full.getWidth() - x, Math.round(SW * k * f));
            int ch = Math.min(full.getHeight() - y, Math.round(SH * k * f));
            if (cw < 8 || ch < 8) { full.close(); return; }
            NativeImage out = new NativeImage(cw, ch, false);
            full.resizeSubRectTo(x, y, cw, ch, out);
            full.close();
            File file = new File(PhotoStore.photosDir(), "IMG_" + new SimpleDateFormat("yyyyMMdd_HHmmss_SSS").format(new Date()) + ".png");
            out.writeTo(file);
            out.close();
            lastPhoto = file;
            flashStart = System.currentTimeMillis();
            click(0.6f);
        } catch (Exception e) {
            toast("Erro ao salvar a foto");
        }
    }

    // ------------------------------------------------------------ render

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        if (shotPending) { shotPending = false; takePhoto(); } // antes de desenhar qualquer coisa: foto limpa do mundo
        long nowN = System.nanoTime();
        float dt = Math.min(0.05f, (nowN - lastNano) / 1e9f);
        lastNano = nowN;
        long ms = System.currentTimeMillis();
        PhotoStore.resetBudget();
        if (app == GAME) game.update(dt);

        boolean cam = app == CAMERA;
        MatrixStack m = c.getMatrices();
        m.push();
        m.translate(ox, oy, 0);
        m.scale(k, k, 1f);

        Gfx.roundRectHole(c, 0, 0, PW, PH, 46, 0xFFE9EAED, 0xFFC4C6CC,
                cam ? SX : 0, cam ? SY : 0, cam ? SX + SW : 0, cam ? SY + SH : 0);
        if (!cam) Gfx.rect(c, SX, SY, SX + SW, SY + SH, 0xFF000000);

        m.push();
        m.translate(SX, SY, 0);
        switch (app) {
            case LOCK: renderLock(c, ms); break;
            case HOME: renderHome(c); break;
            case CAMERA: renderCamera(c, ms); break;
            case PHOTOS: renderPhotos(c); break;
            case SETTINGS: renderSettings(c); break;
            case CLOCK: renderClock(c); break;
            case WEATHER: renderWeather(c, ms); break;
            default:
                game.render(c, textRenderer);
                statusBar(c, false);
                break;
        }
        renderToast(c, ms);
        m.pop();

        // frente branca do aparelho (cobre qualquer sobra) + detalhes
        Gfx.roundRectHole(c, 3, 3, PW - 6, PH - 6, 43, 0xFFFDFDFE, 0xFFF1F1F3, SX, SY, SX + SW, SY + SH);
        Gfx.roundRect(c, 145, 27, 50, 6, 3, 0xFFC1C2C7, 0xFFB0B1B6);
        Gfx.circle(c, 122, 30, 4.5f, 0xFF2B2F3A);
        Gfx.circle(c, 122, 30, 2f, 0xFF4C5B7A);
        Gfx.circle(c, 105, 30, 2f, 0xFF3A3A40);
        Gfx.circle(c, 170, 652, 26, 0xFFCFD0D5);
        Gfx.circle(c, 170, 652, 24.5f, homeDown ? 0xFFDADBE0 : 0xFFF6F6F8);
        Gfx.rect(c, 162, 644, 178, 645, 0xFF9A9CA3);
        Gfx.rect(c, 162, 659, 178, 660, 0xFF9A9CA3);
        Gfx.rect(c, 162, 644, 163, 660, 0xFF9A9CA3);
        Gfx.rect(c, 177, 644, 178, 660, 0xFF9A9CA3);
        m.pop();

        c.drawText(textRenderer, "ESC ou E: guardar o iPhone", 8, 8, 0xFFFFFFFF, true);
    }

    private void renderToast(DrawContext c, long ms) {
        if (toast == null || ms > toastUntil) return;
        int w = (int) (textRenderer.getWidth(toast) * 0.95f) + 28;
        int x = (SW - w) / 2;
        Gfx.roundRect(c, x, 500, w, 28, 10, 0xE6222226, 0xE6222226);
        Gfx.text(c, textRenderer, toast, 160, 510, 0.95f, 0xFFFFFFFF, true, false);
    }

    // ------------------------------------------------------------ barra de status / navegação

    private void statusBar(DrawContext c, boolean dark) {
        int col = dark ? 0xFF000000 : 0xFFFFFFFF;
        for (int i = 0; i < 5; i++) Gfx.circle(c, 10 + i * 8, 10, 2.2f, i < 4 ? col : ((col & 0xFFFFFF) | 0x66000000));
        Gfx.text(c, textRenderer, "Minecraft", 52, 6, 0.85f, col, false, false);
        Gfx.text(c, textRenderer, "§l" + LocalTime.now().format(HM), 160, 6, 0.95f, col, true, false);
        Gfx.text(c, textRenderer, "100%", 246, 6, 0.85f, col, false, false);
        Gfx.rect(c, 276, 5, 300, 6, col);
        Gfx.rect(c, 276, 14, 300, 15, col);
        Gfx.rect(c, 276, 5, 277, 15, col);
        Gfx.rect(c, 299, 5, 300, 15, col);
        Gfx.rect(c, 278, 7, 298, 13, col);
        Gfx.rect(c, 300, 8, 302, 12, col);
    }

    private void navBar(DrawContext c, String title, String back) {
        Gfx.rect(c, 0, 0, 320, 64, 0xFFF7F7F7);
        Gfx.rect(c, 0, 64, 320, 65, 0xFFB2B2B2);
        statusBar(c, true);
        Gfx.text(c, textRenderer, "§l" + title, 160, 36, 1.1f, 0xFF000000, true, false);
        if (back != null) {
            Gfx.line(c, 17, 29, 9, 37, 3, BLUE);
            Gfx.line(c, 9, 37, 17, 45, 3, BLUE);
            Gfx.text(c, textRenderer, back, 24, 33, 1.05f, BLUE, false, false);
        }
    }

    // ------------------------------------------------------------ papéis de parede

    private void builtinWallpaper(DrawContext c, int idx) {
        int[] p = WP[idx];
        for (int y = 0; y < SH; y++) Gfx.rect(c, 0, y, SW, y + 1, Gfx.lerp3(p[0], p[1], p[2], y / (float) (SH - 1)));
        Random r = new Random(idx * 977L + 5);
        for (int i = 0; i < 6; i++) {
            int rad = 30 + r.nextInt(50);
            Gfx.circle(c, rad + r.nextInt(SW - 2 * rad), rad + r.nextInt(SH - 2 * rad), rad, 0x14FFFFFF);
        }
    }

    private void drawWallpaper(DrawContext c) {
        String key = PhotoStore.wallpaper();
        if (key.startsWith("b:")) {
            int i = 0;
            try { i = Integer.parseInt(key.substring(2)); } catch (Exception ignored) {}
            builtinWallpaper(c, Math.floorMod(i, WP.length));
            return;
        }
        File f = key.startsWith("w:") ? new File(PhotoStore.wallpapersDir(), key.substring(2))
                : new File(PhotoStore.photosDir(), key.substring(2));
        if (f.exists()) {
            PhotoStore.Tex t = PhotoStore.get(f, 640);
            if (t != null) { Gfx.cover(c, t, 0, 0, SW, SH, 0, SH); return; }
        }
        builtinWallpaper(c, 0);
    }

    // ------------------------------------------------------------ bloqueio e início

    private void renderLock(DrawContext c, long ms) {
        drawWallpaper(c);
        statusBar(c, false);
        Gfx.text(c, textRenderer, LocalTime.now().format(HM), 160, 62, 5f, 0xFFFFFFFF, true, false);
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", PT));
        Gfx.text(c, textRenderer, date, 160, 118, 1.2f, 0xFFFFFFFF, true, false);
        int a = 0x70 + (int) (0x8F * (0.5 + 0.5 * Math.sin(ms / 400.0)));
        Gfx.text(c, textRenderer, ">  deslize para desbloquear", 160, 520, 1.1f, (a << 24) | 0xFFFFFF, true, false);
    }

    private void renderHome(DrawContext c) {
        drawWallpaper(c);
        statusBar(c, false);
        for (int i = 0; i < 9; i++) {
            int x = 20 + (i % 4) * 75, y = 36 + (i / 4) * 88;
            drawIcon(c, i, x, y);
            Gfx.text(c, textRenderer, NAMES[i], x + 30, y + 64, 0.85f, 0xFFFFFFFF, true, true);
        }
        Gfx.rect(c, 0, 476, 320, 568, 0x40FFFFFF);
        for (int i = 0; i < 4; i++) drawIcon(c, 9 + i, 20 + i * 75, 490);
        Gfx.circle(c, 160, 462, 3, 0xFFFFFFFF);
    }

    private void drawIcon(DrawContext c, int id, int x, int y) {
        MatrixStack m = c.getMatrices();
        m.push();
        m.translate(x, y, 0);
        switch (id) {
            case 0: // Mensagens
                Gfx.roundRect(c, 0, 0, 60, 60, 13, 0xFF7DF06F, 0xFF12B034);
                Gfx.circle(c, 30, 28, 19, 0xFFFFFFFF);
                Gfx.triangle(c, 15, 38, 12, 12, false, 0xFFFFFFFF, 0, 60);
                break;
            case 1: { // Calendário
                Gfx.roundRect(c, 0, 0, 60, 60, 13, 0xFFFFFFFF, 0xFFF2F2F2);
                String wd = LocalDate.now().getDayOfWeek().getDisplayName(TextStyle.FULL, PT).split("-")[0];
                wd = wd.substring(0, 1).toUpperCase() + wd.substring(1);
                Gfx.text(c, textRenderer, wd, 30, 6, 0.8f, 0xFFFF3B30, true, false);
                Gfx.text(c, textRenderer, String.valueOf(LocalDate.now().getDayOfMonth()), 30, 19, 2.6f, 0xFF1C1C1E, true, false);
                break;
            }
            case 2: { // Fotos
                Gfx.roundRect(c, 0, 0, 60, 60, 13, 0xFFFFFFFF, 0xFFF2F2F2);
                int[] cols = {0xFFFFA000, 0xFFFFD600, 0xFF7CD62B, 0xFF1EC8D0, 0xFF2E86F5, 0xFF8A5CF0, 0xFFF050A0, 0xFFFF4E3D};
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4;
                    Gfx.circle(c, 30 + (float) Math.cos(a) * 11, 30 + (float) Math.sin(a) * 11, 9, (0xB0 << 24) | (cols[i] & 0xFFFFFF));
                }
                break;
            }
            case 3: // Câmera
                Gfx.roundRect(c, 0, 0, 60, 60, 13, 0xFFC9CDD3, 0xFF858A93);
                Gfx.rect(c, 20, 16, 32, 21, 0xFF2B2B2E);
                Gfx.roundRect(c, 10, 20, 40, 26, 5, 0xFF2B2B2E, 0xFF1A1A1C);
                Gfx.circle(c, 30, 33, 9, 0xFFB8BCC4);
                Gfx.circle(c, 30, 33, 6, 0xFF0E1530);
                Gfx.circle(c, 28, 31, 2, 0x88FFFFFF);
                Gfx.circle(c, 43, 25, 1.5f, 0xFFFF9500);
                break;
            case 4: // Tempo
                Gfx.roundRect(c, 0, 0, 60, 60, 13, 0xFF4DB8FF, 0xFF1C77E8);
                Gfx.circle(c, 22, 22, 10, 0xFFFFD84D);
                Gfx.circle(c, 24, 41, 9, 0xFFFFFFFF);
                Gfx.circle(c, 35, 36, 11, 0xFFFFFFFF);
                Gfx.circle(c, 44, 42, 8, 0xFFFFFFFF);
                Gfx.rect(c, 24, 40, 44, 50, 0xFFFFFFFF);
                break;
            case 5: { // Relógio
                Gfx.roundRect(c, 0, 0, 60, 60, 13, 0xFF1E1E20, 0xFF121214);
                Gfx.circle(c, 30, 30, 25, 0xFFFFFFFF);
                LocalTime t = LocalTime.now();
                float mi = t.getMinute() + t.getSecond() / 60f, h = (t.getHour() % 12) + mi / 60f;
                hand(c, 30, 30, h / 12f * 6.2832f, 12, 3, 0xFF1C1C1E);
                hand(c, 30, 30, mi / 60f * 6.2832f, 18, 2, 0xFF1C1C1E);
                hand(c, 30, 30, t.getSecond() / 60f * 6.2832f, 20, 1, 0xFFFF3B30);
                break;
            }
            case 6: // Notas
                Gfx.roundRectEx(c, 0, 0, 60, 18, 13, 0xFFFFD84A, 0xFFFFC83A, true, false, 0, 0, 0, 0);
                Gfx.roundRectEx(c, 0, 18, 60, 42, 13, 0xFFFFFFFF, 0xFFF3F3F3, false, true, 0, 0, 0, 0);
                for (int i = 0; i < 3; i++) Gfx.rect(c, 8, 28 + i * 9, 52, 29 + i * 9, 0xFFD9D9DE);
                break;
            case 7: // Ajustes
                Gfx.roundRect(c, 0, 0, 60, 60, 13, 0xFFC4C8CE, 0xFF858A93);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4;
                    int cx = 30 + (int) Math.round(Math.cos(a) * 17), cy = 30 + (int) Math.round(Math.sin(a) * 17);
                    Gfx.rect(c, cx - 4, cy - 4, cx + 4, cy + 4, 0xFF3A3D44);
                }
                Gfx.circle(c, 30, 30, 16, 0xFF3A3D44);
                Gfx.circle(c, 30, 30, 7, 0xFFA6AAB1);
                break;
            case 8: // Cube Dash
                Gfx.roundRect(c, 0, 0, 60, 60, 13, 0xFF1B2A7B, 0xFF7A2FB8);
                Gfx.roundRectEx(c, 0, 44, 60, 16, 13, 0xFF0B0B22, 0xFF0B0B22, false, true, 0, 0, 0, 0);
                Gfx.rect(c, 0, 44, 60, 46, 0xFF37E6FF);
                Gfx.rect(c, 10, 26, 28, 44, 0xFF000000);
                Gfx.rect(c, 12, 28, 26, 42, 0xFF37E6FF);
                Gfx.triangle(c, 34, 28, 16, 16, true, 0xFFFFFFFF, 0, 60);
                break;
            case 9: // Telefone
                Gfx.roundRect(c, 0, 0, 60, 60, 13, 0xFF7DF06F, 0xFF12B034);
                Gfx.line(c, 20, 40, 40, 20, 8, 0xFFFFFFFF);
                Gfx.circle(c, 19, 41, 7, 0xFFFFFFFF);
                Gfx.circle(c, 41, 19, 7, 0xFFFFFFFF);
                break;
            case 10: // Mail
                Gfx.roundRect(c, 0, 0, 60, 60, 13, 0xFF4DB6FF, 0xFF1A78E5);
                Gfx.rect(c, 12, 19, 48, 41, 0xFFFFFFFF);
                Gfx.triangle(c, 12, 19, 36, 14, false, 0xFFC9DEF5, 0, 60);
                break;
            case 11: // Safari
                Gfx.roundRect(c, 0, 0, 60, 60, 13, 0xFFEAF3FF, 0xFFBCD8F7);
                Gfx.circle(c, 30, 30, 23, 0xFF3A97F2);
                Gfx.circle(c, 30, 30, 20, 0xFFF6FAFF);
                Gfx.line(c, 30, 30, 40, 20, 4, 0xFFFF3B30);
                Gfx.line(c, 30, 30, 20, 40, 4, 0xFF8E8E93);
                Gfx.circle(c, 30, 30, 2, 0xFFFFFFFF);
                break;
            default: // Música
                Gfx.roundRect(c, 0, 0, 60, 60, 13, 0xFFFF6A88, 0xFFF4204E);
                Gfx.circle(c, 23, 41, 7, 0xFFFFFFFF);
                Gfx.rect(c, 28, 16, 32, 41, 0xFFFFFFFF);
                Gfx.rect(c, 32, 16, 43, 23, 0xFFFFFFFF);
                break;
        }
        m.pop();
    }

    private void hand(DrawContext c, float cx, float cy, float ang, float len, float th, int col) {
        Gfx.line(c, cx, cy, cx + (float) Math.sin(ang) * len, cy - (float) Math.cos(ang) * len, th, col);
    }

    // ------------------------------------------------------------ câmera (visor)

    private void renderCamera(DrawContext c, long ms) {
        Gfx.rect(c, 0, 0, 320, 20, 0x66000000);
        statusBar(c, false);
        for (int i = 1; i <= 2; i++) {
            Gfx.rect(c, 106 * i + i / 2, 20, 106 * i + i / 2 + 1, 458, 0x30FFFFFF);
            Gfx.rect(c, 0, 20 + 146 * i, 320, 21 + 146 * i, 0x30FFFFFF);
        }
        Gfx.rect(c, 0, 458, 320, 568, 0xB0000000);
        Gfx.text(c, textRenderer, "Setas: mirar   Espaço: foto", 160, 466, 0.8f, 0xCCFFFFFF, true, false);
        Gfx.circle(c, 160, 516, 30, 0xFFFFFFFF);
        Gfx.circle(c, 160, 516, 27, 0xFF1C1C1E);
        Gfx.circle(c, 160, 516, 24, (ms - lastShot < 150) ? 0xFFBBBBBB : 0xFFFFFFFF);
        Gfx.rect(c, 19, 483, 77, 541, 0x99FFFFFF);
        PhotoStore.Tex t = lastPhoto != null ? PhotoStore.get(lastPhoto, 160) : null;
        if (t != null) Gfx.cover(c, t, 20, 484, 56, 56, 0, SH);
        else Gfx.rect(c, 20, 484, 76, 540, 0xFF3A3A3C);
        if (flashStart > 0) {
            float f = 1f - (ms - flashStart) / 250f;
            if (f > 0) Gfx.rect(c, 0, 0, 320, 568, ((int) (f * 255) << 24) | 0xFFFFFF);
            else flashStart = -1;
        }
    }

    // ------------------------------------------------------------ fotos

    private void renderPhotos(DrawContext c) {
        int n = photoList.size();
        if (photoView < 0) {
            Gfx.rect(c, 0, 0, 320, 568, 0xFFFFFFFF);
            int rows = (n + 3) / 4;
            maxScroll = Math.max(0, 64 + rows * 80 + 34 - 568);
            scroll = MathHelper.clamp(scroll, 0, maxScroll);
            if (n == 0) {
                Gfx.text(c, textRenderer, "Nenhuma foto", 160, 250, 1.6f, 0xFF8E8E93, true, false);
                Gfx.text(c, textRenderer, "Tire fotos com o app Câmera.", 160, 280, 1f, 0xFF8E8E93, true, false);
            }
            for (int i = 0; i < n; i++) {
                int x = (i % 4) * 80, y = 64 + (i / 4) * 80 - (int) scroll;
                if (y + 79 < 64 || y > 568) continue;
                PhotoStore.Tex t = PhotoStore.get(photoList.get(i), 240);
                if (t != null) Gfx.cover(c, t, x, y, 79, 79, 65, 568);
                else Gfx.rect(c, x, Math.max(y, 65), x + 79, Math.min(y + 79, 568), 0xFFE5E5EA);
            }
            int fy = 64 + rows * 80 + 10 - (int) scroll;
            if (n > 0 && fy < 556) Gfx.text(c, textRenderer, n + (n == 1 ? " foto" : " fotos"), 160, fy, 1f, 0xFF8E8E93, true, false);
            navBar(c, "Rolo da Câmera", null);
        } else {
            Gfx.rect(c, 0, 0, 320, 568, 0xFF000000);
            PhotoStore.Tex t = PhotoStore.get(photoList.get(photoView), 720);
            if (t != null) Gfx.contain(c, t, 0, 65, 320, 459);
            Gfx.rect(c, 0, 524, 320, 568, 0xFFF7F7F7);
            Gfx.rect(c, 0, 524, 320, 525, 0xFFB2B2B2);
            Gfx.text(c, textRenderer, "Papel de parede", 80, 539, 1f, BLUE, true, false);
            Gfx.text(c, textRenderer, "Apagar", 240, 539, 1f, 0xFFFF3B30, true, false);
            if (photoView > 0) Gfx.text(c, textRenderer, "<", 14, 285, 2.2f, 0xAAFFFFFF, false, true);
            if (photoView < n - 1) Gfx.text(c, textRenderer, ">", 296, 285, 2.2f, 0xAAFFFFFF, false, true);
            navBar(c, (photoView + 1) + " de " + n, "Fotos");
        }
    }

    // ------------------------------------------------------------ ajustes

    private void row(DrawContext c, int y, String label, String value, boolean arrow) {
        Gfx.rect(c, 0, y, 320, y + 44, 0xFFFFFFFF);
        Gfx.rect(c, 0, y, 320, y + 1, 0xFFC8C7CC);
        Gfx.rect(c, 0, y + 44, 320, y + 45, 0xFFC8C7CC);
        Gfx.text(c, textRenderer, label, 14, y + 17, 1.1f, 0xFF000000, false, false);
        if (arrow) {
            Gfx.line(c, 303, y + 15, 310, y + 22, 2, 0xFFC7C7CC);
            Gfx.line(c, 310, y + 22, 303, y + 29, 2, 0xFFC7C7CC);
        } else if (value != null) {
            Gfx.text(c, textRenderer, value, 306 - textRenderer.getWidth(value) * 0.95f, y + 17, 0.95f, 0xFF8E8E93, false, false);
        }
    }

    private void renderSettings(DrawContext c) {
        Gfx.rect(c, 0, 0, 320, 568, 0xFFEFEFF4);
        if (settingsPage == 0) {
            Gfx.text(c, textRenderer, "GERAL", 14, 72, 0.8f, 0xFF6D6D72, false, false);
            row(c, 88, "Papel de parede", null, true);
            row(c, 132, "Sobre", null, true);
            navBar(c, "Ajustes", null);
        } else if (settingsPage == 1) {
            List<File> custom = PhotoStore.customWallpapers();
            int n = 6 + custom.size();
            int rows = (n + 2) / 3;
            maxScroll = Math.max(0, rows - 3) * 158;
            scroll = MathHelper.clamp(scroll, 0, maxScroll);
            String cur = PhotoStore.wallpaper();
            MatrixStack m = c.getMatrices();
            for (int i = 0; i < n; i++) {
                int x = 17 + (i % 3) * 101, y = 72 + (i / 3) * 158 - (int) scroll;
                if (y < 66 || y + 149 > 568) continue;
                String key = i < 6 ? "b:" + i : "w:" + custom.get(i - 6).getName();
                if (key.equals(cur)) Gfx.rect(c, x - 3, y - 3, x + 87, y + 152, BLUE);
                if (i < 6) {
                    m.push();
                    m.translate(x, y, 0);
                    m.scale(84f / SW, 149f / SH, 1f);
                    builtinWallpaper(c, i);
                    m.pop();
                } else {
                    PhotoStore.Tex t = PhotoStore.get(custom.get(i - 6), 240);
                    if (t != null) Gfx.cover(c, t, x, y, 84, 149, 66, 568);
                    else Gfx.rect(c, x, y, x + 84, y + 149, 0xFFD1D1D6);
                }
            }
            if (custom.isEmpty())
                Gfx.text(c, textRenderer, "Seus PNGs: pasta .minecraft/iphone5s/wallpapers", 160, 552, 0.7f, 0xFF8E8E93, true, false);
            navBar(c, "Papel de parede", "Ajustes");
        } else {
            row(c, 88, "Nome", "iPhone 5S", false);
            row(c, 132, "Modelo", "A1457 (branco)", false);
            row(c, 176, "Versão", "iOS 7.1", false);
            row(c, 220, "Minecraft", "1.20.1", false);
            row(c, 264, "Fotos", String.valueOf(PhotoStore.photos().size()), false);
            navBar(c, "Sobre", "Ajustes");
        }
    }

    // ------------------------------------------------------------ relógio

    private void renderClock(DrawContext c) {
        Gfx.rect(c, 0, 0, 320, 568, 0xFF000000);
        statusBar(c, false);
        float cx = 160, cy = 220;
        Gfx.ring(c, cx, cy, 122, 118, 0xFFFFFFFF);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            Gfx.line(c, cx + (float) Math.sin(a) * 104, cy - (float) Math.cos(a) * 104,
                    cx + (float) Math.sin(a) * 114, cy - (float) Math.cos(a) * 114, 3, 0xFFFFFFFF);
        }
        LocalTime t = LocalTime.now();
        float s = t.getSecond() + t.getNano() / 1e9f, mi = t.getMinute() + s / 60f, h = (t.getHour() % 12) + mi / 60f;
        hand(c, cx, cy, h / 12f * 6.2832f, 62, 5, 0xFFFFFFFF);
        hand(c, cx, cy, mi / 60f * 6.2832f, 92, 3, 0xFFFFFFFF);
        hand(c, cx, cy, s / 60f * 6.2832f, 104, 2, 0xFFFF9500);
        Gfx.circle(c, cx, cy, 5, 0xFFFF9500);
        Gfx.text(c, textRenderer, t.format(DateTimeFormatter.ofPattern("HH:mm:ss")), 160, 380, 3.2f, 0xFFFFFFFF, true, false);
        Gfx.text(c, textRenderer, LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", PT)),
                160, 425, 1f, 0xFF8E8E93, true, false);
    }

    // ------------------------------------------------------------ tempo (clima do mundo)

    private void renderWeather(DrawContext c, long ms) {
        boolean rain = false, thunder = false, night = false;
        long tod = 0;
        String biome = "?";
        int px = 0, py = 0, pz = 0;
        if (client != null && client.world != null && client.player != null) {
            rain = client.world.isRaining();
            thunder = client.world.isThundering();
            tod = client.world.getTimeOfDay();
            long dt = tod % 24000;
            night = dt >= 13000 && dt < 23000;
            px = client.player.getBlockX(); py = client.player.getBlockY(); pz = client.player.getBlockZ();
            try {
                biome = client.world.getBiome(client.player.getBlockPos()).getKey().map(kk -> kk.getValue().getPath()).orElse("?").replace('_', ' ');
            } catch (Exception ignored) {}
        }
        int top, bot;
        if (rain || thunder) { top = 0xFF6C7A89; bot = 0xFF3A4654; }
        else if (night) { top = 0xFF0B1030; bot = 0xFF2A2F6B; }
        else { top = 0xFF4FB3FF; bot = 0xFF1D6FE0; }
        Gfx.gradient(c, 0, 0, 320, 568, top, bot);
        statusBar(c, false);
        Gfx.text(c, textRenderer, "§l" + biome, 160, 50, 1.6f, 0xFFFFFFFF, true, false);
        if (rain || thunder) {
            Gfx.circle(c, 125, 200, 38, 0xFFE9EDF2);
            Gfx.circle(c, 170, 185, 50, 0xFFF4F6F9);
            Gfx.circle(c, 215, 205, 36, 0xFFE9EDF2);
            Gfx.rect(c, 125, 200, 215, 241, 0xFFE9EDF2);
            for (int i = 0; i < 24; i++) {
                int rx = (int) ((i * 37 + ms / 5) % 280) + 20, ry = 250 + (int) ((i * 53 + ms / 2) % 250);
                Gfx.line(c, rx, ry, rx - 3, ry + 9, 2, 0xFFB5D4FF);
            }
        } else if (night) {
            Gfx.circle(c, 160, 190, 52, 0xFFF3F1D6);
            Gfx.circle(c, 140, 175, 9, 0xFFDAD7B8);
            Gfx.circle(c, 178, 205, 12, 0xFFDAD7B8);
        } else {
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6;
                Gfx.line(c, 160 + (float) Math.cos(a) * 66, 190 + (float) Math.sin(a) * 66,
                        160 + (float) Math.cos(a) * 84, 190 + (float) Math.sin(a) * 84, 4, 0xFFFFE27A);
            }
            Gfx.circle(c, 160, 190, 52, 0xFFFFD84D);
        }
        String cond = thunder ? "Tempestade" : rain ? "Chuva" : night ? "Noite limpa" : "Céu limpo";
        Gfx.text(c, textRenderer, "§l" + cond, 160, 300, 2f, 0xFFFFFFFF, true, false);
        long dtt = tod % 24000;
        int hour = (int) ((dtt / 1000 + 6) % 24), min = (int) ((dtt % 1000) * 60 / 1000);
        Gfx.text(c, textRenderer, String.format("Hora no jogo: %02d:%02d", hour, min), 160, 345, 1.2f, 0xFFFFFFFF, true, false);
        Gfx.text(c, textRenderer, "Dia " + (tod / 24000 + 1), 160, 368, 1.2f, 0xFFFFFFFF, true, false);
        Gfx.text(c, textRenderer, "X " + px + "   Y " + py + "   Z " + pz, 160, 395, 1f, 0xCCFFFFFF, true, false);
    }
}
