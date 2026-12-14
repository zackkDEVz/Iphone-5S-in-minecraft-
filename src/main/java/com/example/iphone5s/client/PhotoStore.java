package com.example.iphone5s.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.*;
import java.nio.file.Path;
import java.util.*;

/** Pastas, cache de texturas e configuração do celular (.minecraft/iphone5s/). */
public final class PhotoStore {
    public static final class Tex {
        public final Identifier id;
        public final int w, h;
        Tex(Identifier id, int w, int h) { this.id = id; this.w = w; this.h = h; }
    }

    private static final Map<String, Tex> CACHE = new HashMap<>();
    private static final Set<String> FAILED = new HashSet<>();
    private static int budget = 3;
    private static final Properties PROPS = new Properties();
    private static boolean loaded;

    private PhotoStore() {}

    public static void resetBudget() { budget = 3; }

    public static Path root() { return FabricLoader.getInstance().getGameDir().resolve("iphone5s"); }

    public static File photosDir() { File d = root().resolve("photos").toFile(); d.mkdirs(); return d; }

    public static File wallpapersDir() { File d = root().resolve("wallpapers").toFile(); d.mkdirs(); return d; }

    private static List<File> pngs(File dir) {
        File[] fs = dir.listFiles((d, n) -> n.toLowerCase(Locale.ROOT).endsWith(".png"));
        List<File> l = new ArrayList<>();
        if (fs != null) Collections.addAll(l, fs);
        l.sort(Comparator.comparing(File::getName));
        return l;
    }

    /** Fotos, da mais nova para a mais antiga. */
    public static List<File> photos() {
        List<File> l = pngs(photosDir());
        Collections.reverse(l);
        return l;
    }

    public static List<File> customWallpapers() {
        List<File> l = pngs(wallpapersDir());
        return l.size() > 12 ? new ArrayList<>(l.subList(0, 12)) : l;
    }

    /** Carrega (no máximo 3 por quadro) uma imagem como textura. Retorna null se ainda não carregou. */
    public static Tex get(File f, int maxW) {
        String key = f.getAbsolutePath() + "@" + maxW;
        Tex t = CACHE.get(key);
        if (t != null) return t;
        if (FAILED.contains(key) || budget <= 0) return null;
        budget--;
        try (InputStream in = new FileInputStream(f)) {
            NativeImage img = NativeImage.read(in);
            if (img.getWidth() > maxW) {
                int nh = Math.max(1, img.getHeight() * maxW / img.getWidth());
                NativeImage s = new NativeImage(maxW, nh, false);
                img.resizeSubRectTo(0, 0, img.getWidth(), img.getHeight(), s);
                img.close();
                img = s;
            }
            int w = img.getWidth(), h = img.getHeight();
            NativeImageBackedTexture tex = new NativeImageBackedTexture(img);
            Identifier id = MinecraftClient.getInstance().getTextureManager().registerDynamicTexture("iphone5s", tex);
            tex.setFilter(true, false);
            t = new Tex(id, w, h);
            CACHE.put(key, t);
            return t;
        } catch (Exception e) {
            FAILED.add(key);
            return null;
        }
    }

    public static void forget(File f) {
        String p = f.getAbsolutePath() + "@";
        Iterator<Map.Entry<String, Tex>> it = CACHE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Tex> e = it.next();
            if (e.getKey().startsWith(p)) {
                MinecraftClient.getInstance().getTextureManager().destroyTexture(e.getValue().id);
                it.remove();
            }
        }
    }

    public static void clear() {
        for (Tex t : CACHE.values()) MinecraftClient.getInstance().getTextureManager().destroyTexture(t.id);
        CACHE.clear();
        FAILED.clear();
    }

    // ---- configuração ----
    private static File cfg() { return root().resolve("config.properties").toFile(); }

    private static void load() {
        if (loaded) return;
        loaded = true;
        try (InputStream in = new FileInputStream(cfg())) { PROPS.load(in); } catch (IOException ignored) {}
    }

    private static void save() {
        try {
            root().toFile().mkdirs();
            try (OutputStream o = new FileOutputStream(cfg())) { PROPS.store(o, "iPhone 5S"); }
        } catch (IOException ignored) {}
    }

    /** "b:N" = papel de parede embutido, "w:arquivo" = pasta wallpapers, "p:arquivo" = pasta photos. */
    public static String wallpaper() { load(); return PROPS.getProperty("wallpaper", "b:0"); }

    public static void setWallpaper(String k) { load(); PROPS.setProperty("wallpaper", k); save(); }

    public static int best() {
        load();
        try { return Integer.parseInt(PROPS.getProperty("best", "0")); } catch (Exception e) { return 0; }
    }

    public static void setBest(int b) { load(); PROPS.setProperty("best", String.valueOf(b)); save(); }
}
