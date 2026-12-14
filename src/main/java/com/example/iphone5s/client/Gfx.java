package com.example.iphone5s.client;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** Funções de desenho 2D (tudo feito com retângulos, sem texturas). */
public final class Gfx {
    private Gfx() {}

    public static int lerp(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = 0;
        for (int s = 24; s >= 0; s -= 8) {
            int ca = (a >>> s) & 255, cb = (b >>> s) & 255;
            r |= (((int) (ca + (cb - ca) * t)) & 255) << s;
        }
        return r;
    }

    public static int lerp3(int a, int b, int c, float t) {
        return t < .5f ? lerp(a, b, t * 2f) : lerp(b, c, (t - .5f) * 2f);
    }

    public static void rect(DrawContext c, int x1, int y1, int x2, int y2, int col) {
        if (x2 > x1 && y2 > y1) c.fill(x1, y1, x2, y2, col);
    }

    /** Retângulo com recorte à área da tela (0..320 x 0..568). */
    public static void fillClip(DrawContext c, float x1, float y1, float x2, float y2, int col) {
        rect(c, Math.round(Math.max(0, x1)), Math.round(Math.max(0, y1)),
                Math.round(Math.min(320, x2)), Math.round(Math.min(568, y2)), col);
    }

    public static void gradient(DrawContext c, int x1, int y1, int x2, int y2, int top, int bot) {
        int h = y2 - y1;
        for (int i = 0; i < h; i++) rect(c, x1, y1 + i, x2, y1 + i + 1, lerp(top, bot, h <= 1 ? 0 : (float) i / (h - 1)));
    }

    public static void roundRect(DrawContext c, int x, int y, int w, int h, int r, int top, int bot) {
        roundRectEx(c, x, y, w, h, r, top, bot, true, true, 0, 0, 0, 0);
    }

    public static void roundRectHole(DrawContext c, int x, int y, int w, int h, int r, int top, int bot,
                                     int hx1, int hy1, int hx2, int hy2) {
        roundRectEx(c, x, y, w, h, r, top, bot, true, true, hx1, hy1, hx2, hy2);
    }

    public static void roundRectEx(DrawContext c, int x, int y, int w, int h, int r, int top, int bot,
                                   boolean roundTop, boolean roundBottom, int hx1, int hy1, int hx2, int hy2) {
        boolean hole = hx2 > hx1 && hy2 > hy1;
        for (int i = 0; i < h; i++) {
            float dy = 0f;
            if (roundTop && i < r) dy = r - i - 0.5f;
            else if (roundBottom && i >= h - r) dy = i - (h - r) + 0.5f;
            int inset = dy <= 0 ? 0 : Math.round(r - (float) Math.sqrt(Math.max(0, r * r - dy * dy)));
            int x1 = x + inset, x2 = x + w - inset, yy = y + i;
            int col = lerp(top, bot, h <= 1 ? 0 : (float) i / (h - 1));
            if (hole && yy >= hy1 && yy < hy2) {
                rect(c, x1, yy, Math.min(x2, hx1), yy + 1, col);
                rect(c, Math.max(x1, hx2), yy, x2, yy + 1, col);
            } else rect(c, x1, yy, x2, yy + 1, col);
        }
    }

    public static void circle(DrawContext c, float cx, float cy, float r, int col) {
        int ri = (int) Math.ceil(r);
        int icy = Math.round(cy);
        for (int dy = -ri; dy < ri; dy++) {
            float yy = dy + 0.5f;
            if (Math.abs(yy) > r) continue;
            float half = (float) Math.sqrt(r * r - yy * yy);
            rect(c, Math.round(cx - half), icy + dy, Math.round(cx + half), icy + dy + 1, col);
        }
    }

    public static void ring(DrawContext c, float cx, float cy, float outer, float inner, int col) {
        int ri = (int) Math.ceil(outer);
        int icy = Math.round(cy);
        for (int dy = -ri; dy < ri; dy++) {
            float yy = dy + 0.5f;
            if (Math.abs(yy) > outer) continue;
            float oh = (float) Math.sqrt(outer * outer - yy * yy);
            if (Math.abs(yy) < inner) {
                float ih = (float) Math.sqrt(inner * inner - yy * yy);
                rect(c, Math.round(cx - oh), icy + dy, Math.round(cx - ih), icy + dy + 1, col);
                rect(c, Math.round(cx + ih), icy + dy, Math.round(cx + oh), icy + dy + 1, col);
            } else rect(c, Math.round(cx - oh), icy + dy, Math.round(cx + oh), icy + dy + 1, col);
        }
    }

    /** Linha grossa (use cores opacas). */
    public static void line(DrawContext c, float x0, float y0, float x1, float y1, float th, int col) {
        float dx = x1 - x0, dy = y1 - y0;
        int n = Math.max(1, (int) Math.ceil(Math.sqrt(dx * dx + dy * dy)));
        int s = Math.max(1, Math.round(th));
        for (int i = 0; i <= n; i++) {
            float t = (float) i / n;
            int px = Math.round(x0 + dx * t - s / 2f), py = Math.round(y0 + dy * t - s / 2f);
            c.fill(px, py, px + s, py + s, col);
        }
    }

    public static void triangle(DrawContext c, float x, float y, int w, int h, boolean up, int col, int clipX1, int clipX2) {
        for (int i = 0; i < h; i++) {
            float f = (i + 0.5f) / h;
            if (!up) f = 1 - f;
            float half = f * w / 2f;
            int x1 = Math.max(Math.round(x + w / 2f - half), clipX1);
            int x2 = Math.min(Math.round(x + w / 2f + half), clipX2);
            rect(c, x1, Math.round(y) + i, x2, Math.round(y) + i + 1, col);
        }
    }

    public static void text(DrawContext c, TextRenderer tr, String s, float x, float y, float sc, int col,
                            boolean center, boolean shadow) {
        MatrixStack m = c.getMatrices();
        m.push();
        m.translate(x, y, 0);
        m.scale(sc, sc, 1f);
        int dx = center ? -tr.getWidth(s) / 2 : 0;
        c.drawText(tr, s, dx, 0, col, shadow);
        m.pop();
    }

    public static void blit(DrawContext c, Identifier id, int tw, int th, int x, int y, int w, int h,
                            float u, float v, float rw, float rh, int cx1, int cy1, int cx2, int cy2) {
        int nx1 = Math.max(x, cx1), ny1 = Math.max(y, cy1), nx2 = Math.min(x + w, cx2), ny2 = Math.min(y + h, cy2);
        if (nx2 <= nx1 || ny2 <= ny1) return;
        float su = rw / w, sv = rh / h;
        float nu = u + (nx1 - x) * su, nv = v + (ny1 - y) * sv;
        float nrw = (nx2 - nx1) * su, nrh = (ny2 - ny1) * sv;
        c.drawTexture(id, nx1, ny1, nx2 - nx1, ny2 - ny1, nu, nv,
                Math.max(1, Math.round(nrw)), Math.max(1, Math.round(nrh)), tw, th);
    }

    /** Preenche a caixa recortando a imagem (como "object-fit: cover"). */
    public static void cover(DrawContext c, PhotoStore.Tex t, int x, int y, int w, int h, int clipY1, int clipY2) {
        float sa = (float) t.w / t.h, da = (float) w / h;
        float rw, rh, u, v;
        if (sa > da) { rh = t.h; rw = t.h * da; u = (t.w - rw) / 2f; v = 0; }
        else { rw = t.w; rh = t.w / da; u = 0; v = (t.h - rh) / 2f; }
        blit(c, t.id, t.w, t.h, x, y, w, h, u, v, rw, rh, 0, clipY1, 320, clipY2);
    }

    /** Mostra a imagem inteira dentro da caixa. */
    public static void contain(DrawContext c, PhotoStore.Tex t, int x, int y, int w, int h) {
        float s = Math.min((float) w / t.w, (float) h / t.h);
        int dw = Math.round(t.w * s), dh = Math.round(t.h * s);
        blit(c, t.id, t.w, t.h, x + (w - dw) / 2, y + (h - dh) / 2, dw, dh, 0, 0, t.w, t.h, 0, 0, 320, 568);
    }
}
