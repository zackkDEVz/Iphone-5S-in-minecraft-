package com.example.iphone5s.client;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Mini jogo original inspirado em jogos de "cubo que pula espinhos". Coordenadas da tela do celular (320x568). */
final class CubeDash {
    static final int GROUND = 430;
    static final float CUBE_X = 70f;

    private static final class Obs {
        final float x, w, h;
        final boolean spike;
        Obs(float x, float w, float h, boolean spike) { this.x = x; this.w = w; this.h = h; this.spike = spike; }
    }

    private final List<Obs> obs = new ArrayList<>();
    private final Random rnd = new Random();
    private float scroll, speed = 250f, y, vy, rot, nextX, deadTimer;
    private boolean started, dead, held, grounded = true;
    private int best = -1;

    void reset() {
        obs.clear();
        scroll = 0; speed = 250f; y = 0; vy = 0; rot = 0; nextX = 520f; deadTimer = 0;
        started = false; dead = false; grounded = true;
        if (best < 0) best = PhotoStore.best();
    }

    int score() { return (int) (scroll / 32f); }

    void press() {
        held = true;
        if (dead) {
            if (deadTimer > 0.45f) { reset(); started = true; held = true; }
        } else started = true;
    }

    void release() { held = false; }

    private void die() {
        dead = true; deadTimer = 0;
        if (score() > best) { best = score(); PhotoStore.setBest(best); }
    }

    private void spawn() {
        float x = nextX, w;
        switch (rnd.nextInt(6)) {
            case 0: obs.add(new Obs(x, 32, 32, true)); w = 32; break;
            case 1: obs.add(new Obs(x, 32, 32, true)); obs.add(new Obs(x + 32, 32, 32, true)); w = 64; break;
            case 2: obs.add(new Obs(x, 64, 32, false)); w = 64; break;
            case 3: obs.add(new Obs(x, 64, 64, false)); w = 64; break;
            case 4: obs.add(new Obs(x, 32, 32, true)); obs.add(new Obs(x + 142, 32, 32, true)); w = 174; break;
            default: obs.add(new Obs(x, 32, 32, false)); obs.add(new Obs(x + 32, 32, 64, false)); w = 64; break;
        }
        nextX = x + w + speed * 0.55f + 60 + rnd.nextInt(110);
    }

    void update(float dt) {
        if (dead) { deadTimer += dt; return; }
        if (!started) return;
        speed = Math.min(380f, 250f + scroll / 40f);
        if (held && grounded) { vy = 640f; grounded = false; }
        float prevBottom = y;
        scroll += speed * dt;
        vy -= 2400f * dt;
        y += vy * dt;
        while (nextX < scroll + 420f) spawn();
        obs.removeIf(o -> o.x + o.w < scroll - 60f);

        float cx1 = scroll + CUBE_X + 3, cx2 = scroll + CUBE_X + 29;
        float floor = 0;
        for (Obs o : obs)
            if (!o.spike && cx2 > o.x && cx1 < o.x + o.w && prevBottom >= o.h - 2) floor = Math.max(floor, o.h);
        grounded = false;
        if (y <= floor) { y = floor; vy = 0; grounded = true; }
        if (grounded) rot = Math.round(rot / 90f) * 90f; else rot += 675f * dt;

        for (Obs o : obs) {
            if (cx2 <= o.x || cx1 >= o.x + o.w) continue;
            if (o.spike) {
                if (cx2 > o.x + 9 && cx1 < o.x + o.w - 9 && y < 18) die();
            } else if (y < o.h - 3) die();
        }
    }

    void render(DrawContext c, TextRenderer tr) {
        MatrixStack m = c.getMatrices();
        Gfx.gradient(c, 0, 0, 320, GROUND, 0xFF16205B, 0xFF6A2BA8);
        for (int i = 0; i < 8; i++) {
            float bx = ((i * 90 - scroll * 0.25f) % 720 + 720) % 720 - 100;
            int bw = 40 + (i * 13 % 30), bh = 60 + (i * 37 % 90);
            Gfx.fillClip(c, bx, GROUND - bh, bx + bw, GROUND, 0x22FFFFFF);
        }
        Gfx.rect(c, 0, GROUND, 320, 568, 0xFF0B0B22);
        for (float gx = -(scroll % 64f); gx < 320; gx += 64) Gfx.fillClip(c, gx, GROUND + 3, gx + 2, 568, 0xFF1B1B4A);
        Gfx.rect(c, 0, GROUND + 44, 320, GROUND + 46, 0xFF1B1B4A);
        Gfx.rect(c, 0, GROUND, 320, GROUND + 3, 0xFF37E6FF);

        for (Obs o : obs) {
            float sx = o.x - scroll;
            if (sx > 330 || sx + o.w < -10) continue;
            if (o.spike) {
                Gfx.triangle(c, sx, GROUND - 32, 32, 32, true, 0xFF37E6FF, 0, 320);
                Gfx.triangle(c, sx + 5, GROUND - 24, 22, 22, true, 0xFF05051A, 0, 320);
            } else {
                for (int tx = 0; tx < (int) o.w; tx += 32)
                    for (int ty = 0; ty < (int) o.h; ty += 32) {
                        float x0 = sx + tx, y0 = GROUND - ty - 32;
                        Gfx.fillClip(c, x0, y0, x0 + 32, y0 + 32, 0xFF37E6FF);
                        Gfx.fillClip(c, x0 + 2, y0 + 2, x0 + 30, y0 + 30, 0xFF05051A);
                    }
            }
        }

        if (!dead) {
            m.push();
            m.translate(CUBE_X + 16, GROUND - y - 16, 0);
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rot));
            c.fill(-16, -16, 16, 16, 0xFF000000);
            c.fill(-14, -14, 14, 14, 0xFF37E6FF);
            c.fill(-9, -7, -3, -1, 0xFF000000);
            c.fill(3, -7, 9, -1, 0xFF000000);
            c.fill(-9, 5, 9, 8, 0xFF000000);
            m.pop();
        } else if (deadTimer < 1f) {
            for (int i = 0; i < 10; i++) {
                double a = i * 0.628;
                float d = deadTimer * 240f;
                float px = CUBE_X + 16 + (float) Math.cos(a) * d, py = GROUND - y - 16 + (float) Math.sin(a) * d;
                Gfx.fillClip(c, px - 4, py - 4, px + 4, py + 4, 0xFF37E6FF);
            }
            int a = (int) (Math.max(0, 0.5f - deadTimer) * 2 * 0x80);
            Gfx.rect(c, 0, 0, 320, 568, (a << 24) | 0xFF2020);
        }

        Gfx.text(c, tr, "§l" + score(), 160, 34, 2f, 0xFFFFFFFF, true, true);
        if (!started && !dead) {
            Gfx.text(c, tr, "§lCUBE DASH", 160, 150, 2.6f, 0xFF37E6FF, true, true);
            Gfx.text(c, tr, "Toque ou aperte ESPAÇO para pular", 160, 200, 0.95f, 0xFFFFFFFF, true, true);
            Gfx.text(c, tr, "Melhor: " + best, 160, 216, 0.95f, 0xFFFFE23A, true, true);
        }
        if (dead) {
            Gfx.text(c, tr, "§lFim de jogo", 160, 150, 2.4f, 0xFFFFFFFF, true, true);
            Gfx.text(c, tr, "Pontos: " + score() + "   Melhor: " + best, 160, 195, 1.1f, 0xFFFFE23A, true, true);
            if (deadTimer > 0.45f && (int) (deadTimer * 2) % 2 == 0)
                Gfx.text(c, tr, "Toque para tentar de novo", 160, 222, 1f, 0xFFFFFFFF, true, true);
        }
    }
}
