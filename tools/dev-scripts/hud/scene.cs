// Cenário do painel: terra com grama, plantinhas, cipós, pétalas, os três personagens, picareta e barra de XP.
// Texturas em hud\art (vanilla + personagens do usuário). Sem a pasta, o painel desenha só um fundo marrom.
// C# 5 (o compilador do Windows PowerShell 5.1): nada de $"", ?. ou membros com =>.
using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using System.Drawing.Text;
using System.IO;

namespace WWHud
{
    public static class Scene
    {
        /** Pasta das texturas (quem lança o processo preenche). */
        public static string ArtDir = "";

        /** Folga em volta do painel, em pixels lógicos: é onde ficam os personagens e os cipós. */
        public const int ML = 16, MT = 64, MR = 16, MB = 8, MTSmall = 34;

        static readonly Color Grass = Color.FromArgb(145, 189, 89);
        static readonly Color Foliage = Color.FromArgb(119, 171, 47);
        static readonly Dictionary<string, Bitmap> cache = new Dictionary<string, Bitmap>();

        // ---------------------------------------------------------------- texturas

        static Bitmap Img(string name) { return Img(name, Color.White); }

        static Bitmap Img(string name, Color tint)
        {
            string key = name + tint.ToArgb();
            Bitmap b;
            if (cache.TryGetValue(key, out b)) return b;
            try
            {
                using (var src = new Bitmap(Path.Combine(ArtDir, name + ".png")))
                {
                    b = new Bitmap(src.Width, src.Height, PixelFormat.Format32bppArgb);
                    for (int y = 0; y < src.Height; y++)
                        for (int x = 0; x < src.Width; x++)
                        {
                            Color c = src.GetPixel(x, y);
                            b.SetPixel(x, y, Color.FromArgb(c.A, c.R * tint.R / 255, c.G * tint.G / 255, c.B * tint.B / 255));
                        }
                }
            }
            catch (Exception ex) { App.Log("art " + name, ex); b = null; }
            cache[key] = b;
            return b;
        }

        /** Personagem já reduzido para a altura em pixels da tela (suave, uma vez só). */
        static Bitmap Sized(string name, int hPx)
        {
            string key = name + "@" + hPx;
            Bitmap b;
            if (cache.TryGetValue(key, out b)) return b;
            Bitmap src = Img(name);
            if (src != null)
            {
                int w = Math.Max(1, (int)Math.Round(src.Width * (double)hPx / src.Height));
                b = new Bitmap(w, hPx, PixelFormat.Format32bppPArgb);
                using (var g = Graphics.FromImage(b))
                using (var ia = new ImageAttributes())
                {
                    ia.SetWrapMode(WrapMode.TileFlipXY);
                    g.InterpolationMode = InterpolationMode.HighQualityBicubic;
                    g.PixelOffsetMode = PixelOffsetMode.HighQuality;
                    g.DrawImage(src, new Rectangle(0, 0, w, hPx), 0, 0, src.Width, src.Height, GraphicsUnit.Pixel, ia);
                }
            }
            cache[key] = b;
            return b;
        }

        /** A silhueta do personagem em creme translúcido. */
        static Bitmap Halo(Bitmap src)
        {
            string key = "halo" + src.GetHashCode();
            Bitmap b;
            if (cache.TryGetValue(key, out b)) return b;
            b = new Bitmap(src.Width, src.Height, PixelFormat.Format32bppArgb);
            for (int y = 0; y < src.Height; y++)
                for (int x = 0; x < src.Width; x++)
                    b.SetPixel(x, y, Color.FromArgb(src.GetPixel(x, y).A * 130 / 255, 255, 244, 214));
            cache[key] = b;
            return b;
        }

        /** Desenha com pixels duros (textura do Minecraft ampliada). */
        static void Px(Graphics g, Bitmap b, RectangleF dst, RectangleF src)
        {
            if (b == null) return;
            var im = g.InterpolationMode;
            var po = g.PixelOffsetMode;
            g.InterpolationMode = InterpolationMode.NearestNeighbor;
            g.PixelOffsetMode = PixelOffsetMode.Half;
            g.DrawImage(b, dst, src, GraphicsUnit.Pixel);
            g.InterpolationMode = im;
            g.PixelOffsetMode = po;
        }

        static void Px(Graphics g, Bitmap b, RectangleF dst)
        {
            if (b != null) Px(g, b, dst, new RectangleF(0, 0, b.Width, b.Height));
        }

        static void Fill(Graphics g, Color c, float x, float y, float w, float h)
        {
            using (var b = new SolidBrush(c)) g.FillRectangle(b, x, y, w, h);
        }

        // ---------------------------------------------------------------- texto e botões

        /** Texto com a sombra escura deslocada, como no Minecraft. */
        public static void Text(Graphics g, string s, Font f, Color c, RectangleF r, StringFormat fmt)
        {
            using (var sh = new SolidBrush(Color.FromArgb(230, 24, 16, 8)))
                g.DrawString(s, f, sh, new RectangleF(r.X + 1.3f, r.Y + 1.3f, r.Width, r.Height), fmt);
            using (var b = new SolidBrush(c)) g.DrawString(s, f, b, r, fmt);
        }

        /** Botão de pedra do Minecraft (9 fatias, borda de 3). */
        public static void McButton(Graphics g, RectangleF r, bool hover)
        {
            Bitmap b = Img(hover ? "button_highlighted" : "button");
            if (b == null) { Fill(g, hover ? Color.Gray : Color.DimGray, r.X, r.Y, r.Width, r.Height); return; }
            float[] dx = { r.X, r.X + 3, r.Right - 3, r.Right }, dy = { r.Y, r.Y + 3, r.Bottom - 3, r.Bottom };
            int[] sx = { 0, 3, b.Width - 3, b.Width }, sy = { 0, 3, b.Height - 3, b.Height };
            for (int i = 0; i < 3; i++)
                for (int j = 0; j < 3; j++)
                    Px(g, b, new RectangleF(dx[i], dy[j], dx[i + 1] - dx[i], dy[j + 1] - dy[j]),
                       new RectangleF(sx[i], sy[j], sx[i + 1] - sx[i], sy[j + 1] - sy[j]));
        }

        // ---------------------------------------------------------------- fundo

        /** Bloco de grama na linha de cima, terra embaixo, um véu escuro para o texto ler e a borda preta. */
        public static void Ground(Graphics g, float w, float h, float s)
        {
            var st = g.Save();
            g.ResetTransform();
            int tile = Math.Max(16, (int)Math.Round(32 * s)), pw = (int)Math.Round(w * s), ph = (int)Math.Round(h * s);
            Fill(g, Color.FromArgb(121, 85, 58), 0, 0, pw, ph);
            g.SetClip(new Rectangle(0, 0, pw, ph));
            for (int y = 0; y < ph; y += tile)
                for (int x = 0; x < pw; x += tile)
                    Px(g, Img(y == 0 ? "grass_block_side" : "dirt"), new RectangleF(x, y, tile, tile));
            g.Restore(st);
            using (var br = new LinearGradientBrush(new RectangleF(0, 8, w, h - 7), Color.FromArgb(105, 20, 12, 4), Color.FromArgb(160, 12, 7, 2), 90f))
                g.FillRectangle(br, 0, 9, w, h - 9);
            Fill(g, Color.FromArgb(70, 255, 255, 255), 2, 2, w - 4, 1.5f);
            Fill(g, Color.FromArgb(45, 255, 255, 255), 2, 2, 1.5f, h - 4);
            Fill(g, Color.FromArgb(120, 0, 0, 0), 2, h - 4, w - 4, 2);
            Fill(g, Color.FromArgb(120, 0, 0, 0), w - 4, 2, 2, h - 4);
            using (var p = new Pen(Color.FromArgb(255, 20, 14, 8), 2)) g.DrawRectangle(p, 1, 1, w - 2, h - 2);
        }

        // ---------------------------------------------------------------- decorações (origem = canto do painel)

        static void Plant(Graphics g, string name, Color tint, float x, float size, float t, float seed)
        {
            Bitmap b = Img(name, tint);
            if (b == null) return;
            var st = g.Save();
            g.TranslateTransform(x, 3);
            // balança pela base: inclina o topo para os lados (vento)
            float k = (float)(Math.Sin(t * 1.7 + seed) * 0.11 + Math.Sin(t * 3.1 + seed * 2) * 0.03);
            using (var m = new Matrix(1, 0, k, 1, 0, 0)) g.MultiplyTransform(m);
            Px(g, b, new RectangleF(-size / 2, -size, size, size));
            g.Restore(st);
        }

        static void Vine(Graphics g, float x, float y, float t, float seed, int blocks, bool mirror)
        {
            Bitmap b = Img("vine", Foliage);
            if (b == null) return;
            var st = g.Save();
            g.TranslateTransform(x, y);
            g.RotateTransform((float)Math.Sin(t * 1.2 + seed) * 2.5f);
            if (mirror) g.ScaleTransform(-1, 1);
            for (int i = 0; i < blocks; i++) Px(g, b, new RectangleF(-12, i * 24, 24, 24));
            g.Restore(st);
        }

        /** Personagem com os pés em (x, y); sx/sy amassam e esticam, ang inclina, flip vira para o outro lado. */
        static void Char(Graphics g, string name, float x, float y, float height, float s, float sx, float sy, float ang, bool flip)
        {
            Bitmap b = Sized(name, (int)Math.Round(height * s));
            if (b == null) return;
            float w = b.Width / s, h = b.Height / s;
            using (var sh = new SolidBrush(Color.FromArgb(70, 0, 0, 0)))
                g.FillEllipse(sh, x - w * 0.34f, 0, w * 0.68f, 4);
            Bitmap glow = Halo(b);
            var st = g.Save();
            g.TranslateTransform(x, y);
            g.RotateTransform(ang);
            g.ScaleTransform(flip ? -sx : sx, sy);
            g.InterpolationMode = InterpolationMode.HighQualityBilinear;
            // contorno claro fino: os escuros não somem num papel de parede escuro
            float o = 1.2f;
            g.DrawImage(glow, new RectangleF(-w / 2 - o, -h, w, h));
            g.DrawImage(glow, new RectangleF(-w / 2 + o, -h, w, h));
            g.DrawImage(glow, new RectangleF(-w / 2, -h - o, w, h));
            g.DrawImage(b, new RectangleF(-w / 2, -h, w, h));
            g.Restore(st);
        }

        static float Smooth(float v) { v = Theme.Clamp01(v); return v * v * (3 - 2 * v); }

        static void Sprout(Graphics g, float x, float height, float s, float t, bool party)
        {
            float period = party ? 0.75f : 2.6f, jump = party ? 0.5f : 0.55f;
            float u = (t % period) / jump, y = 3, sx = 1, sy = 1;
            if (u < 1)
            {
                float a = (float)Math.Sin(Math.PI * u);
                y -= a * (party ? height * 0.24f : height * 0.17f);
                sy = 1 + 0.07f * a; sx = 1 - 0.04f * a;
            }
            else if (u < 1.45f)
            {
                float a = (float)Math.Sin(Math.PI * (u - 1) / 0.45f);
                sy = 1 - 0.13f * a; sx = 1 + 0.10f * a;
            }
            else sy = 1 + 0.015f * (float)Math.Sin(t * 3);
            Char(g, "char_broto", x, y, height, s, sx, sy, party ? (float)Math.Sin(t * 8) * 5 : 0, false);
        }

        static void Brown(Graphics g, float x, float s, float t, bool party)
        {
            float br = (float)Math.Sin(t * 2.4);
            float wig = (t % 7f) < 0.9f ? (float)Math.Sin(t * 18) * 6 : 0;
            float y = 3;
            if (party) { wig = (float)Math.Sin(t * 9) * 11; y -= Math.Abs((float)Math.Sin(t * 9)) * 6; }
            Char(g, "char_marrom", x, y, 48, s, 1 - 0.035f * br, 1 + 0.055f * br, wig, false);
        }

        /** A fera passeia pela grama, para, olha e volta (a figura original olha para a esquerda). */
        static void Beast(Graphics g, float from, float to, float s, float t, bool party)
        {
            float p = (t % 14f) / 14f, k;
            bool walking = false, right;
            if (p < 0.36f) { k = Smooth(p / 0.36f); walking = true; right = true; }
            else if (p < 0.5f) { k = 1; right = p < 0.43f; }
            else if (p < 0.86f) { k = 1 - Smooth((p - 0.5f) / 0.36f); walking = true; right = false; }
            else { k = 0; right = p >= 0.93f; }
            float y = 3, ang = 0, sy = 1 + 0.025f * (float)Math.Sin(t * 2.2);
            if (walking) { y -= Math.Abs((float)Math.Sin(t * 8)) * 2.5f; ang = (float)Math.Sin(t * 8) * 2.2f; }
            if (party) { y = 3 - Math.Abs((float)Math.Sin(t * 6.5 + 1)) * 12; ang = (float)Math.Sin(t * 6.5) * 6; }
            Char(g, "char_fera", from + (to - from) * k, y, 50, s, 1, sy, ang, right);
        }

        /** Cipós, plantas na grama e os três personagens em cima do painel de largura w. */
        public static void Decor(Graphics g, float w, float t, float s, bool party)
        {
            Vine(g, 0, 12, t, 0.3f, 3, false);
            Vine(g, w, 26, t, 2.1f, 2, true);
            Plant(g, "short_grass", Grass, 12, 24, t, 0);
            Plant(g, "poppy", Color.White, 74, 24, t, 1.4f);
            Plant(g, "short_grass", Grass, 92, 20, t, 2.2f);
            Plant(g, "dandelion", Color.White, 126, 20, t, 3.1f);
            Plant(g, "short_grass", Grass, 252, 26, t, 4.0f);
            Plant(g, "cornflower", Color.White, 286, 24, t, 5.2f);
            Plant(g, "oxeye_daisy", Color.White, 306, 20, t, 0.8f);
            Plant(g, "short_grass", Grass, w - 14, 22, t, 2.9f);
            Sprout(g, 40, 56, s, t, party);
            Beast(g, 164, 226, s, t, party);
            Brown(g, w - 40, s, t, party);
        }

        /** Versão da pílula recolhida: o broto e uma flor. */
        public static void DecorSmall(Graphics g, float w, float t, float s, bool party)
        {
            Plant(g, "short_grass", Grass, 16, 18, t, 0);
            Plant(g, "poppy", Color.White, 34, 16, t, 1.4f);
            Sprout(g, w - 28, 28, s, t, party);
        }

        /** Pétalas de cerejeira caindo (acima e nas beiradas do painel, para não atrapalhar o texto). */
        public static void Petals(Graphics g, float w, float t)
        {
            string[] names = { "cherry_0", "cherry_3", "cherry_6", "cherry_9" };
            for (int i = 0; i < 5; i++)
            {
                float life = 4.5f + (i % 3) * 1.3f, u = ((t + i * 1.37f) % life) / life;
                float x = (i * 67 + 23) % w + (float)Math.Sin(u * 7 + i) * 9 + u * 18;
                float y = -MT + 4 + u * (MT + 2);
                Bitmap b = Img(names[i % 4]);
                if (b == null) return;
                using (var ia = new ImageAttributes())
                {
                    var cm = new ColorMatrix();
                    cm.Matrix33 = Theme.Clamp01(Math.Min(u * 5, (1 - u) * 4));
                    ia.SetColorMatrix(cm);
                    var im = g.InterpolationMode;
                    g.InterpolationMode = InterpolationMode.NearestNeighbor;
                    g.DrawImage(b, new[] { new PointF(x, y), new PointF(x + 9, y), new PointF(x, y + 9) },
                                new RectangleF(0, 0, b.Width, b.Height), GraphicsUnit.Pixel, ia);
                    g.InterpolationMode = im;
                }
            }
        }

        /** Festa do "pronto": esmeraldas e corações subindo atrás dos personagens. */
        public static void Party(Graphics g, float w, float t)
        {
            string[] names = { "emerald", "heart", "glint" };
            for (int i = 0; i < 12; i++)
            {
                float u = ((t * 0.55f + i * 0.219f) % 1f);
                float x = (i * 83 + 31) % w + (float)Math.Sin(u * 9 + i) * 6;
                float size = (i % 3 == 2 ? 9 : 12) * Theme.Clamp01((1 - u) * 2.5f) * Theme.Clamp01(u * 6);
                if (size < 1) continue;
                Px(g, Img(names[i % 3]), new RectangleF(x - size / 2, 2 - u * (MT - 10), size, size));
            }
        }

        // ---------------------------------------------------------------- ícones e barra

        /** Trabalhando: a picareta batendo num bloco de grama que vai rachando, com farelos a cada batida. */
        public static void Mining(Graphics g, RectangleF r, float t)
        {
            float cycle = (t % 2.4f) / 2.4f, hit = (t % 0.6f) / 0.6f;
            float side = r.Width * 0.72f;
            var block = new RectangleF(r.X, r.Bottom - side, side, side);
            float bump = hit < 0.12f ? 1.2f : 0;
            var br = new RectangleF(block.X - bump / 2, block.Y + bump, block.Width + bump, block.Height - bump);
            Px(g, Img("grass_block_side"), br);
            Px(g, Img("destroy_stage_" + Math.Min(9, (int)(cycle * 10))), br);
            using (var p = new Pen(Color.FromArgb(200, 0, 0, 0), 1)) g.DrawRectangle(p, br.X, br.Y, br.Width, br.Height);
            if (hit < 0.6f)
            {
                float e = hit / 0.6f;
                for (int i = 0; i < 5; i++)
                {
                    float dx = (i - 2) * 9 * e, dy = -(float)Math.Sin(Math.PI * e) * (7 + i % 3 * 3) + e * e * 8;
                    Fill(g, i % 2 == 0 ? Color.FromArgb(151, 108, 74) : Color.FromArgb(124, 196, 80),
                         block.X + block.Width / 2 + dx, block.Y + 2 + dy, 3 * (1 - e) + 1, 3 * (1 - e) + 1);
                }
            }
            // ergue devagar e desce de uma vez
            float ang = hit < 0.75f ? 55 * Theme.OutCubic(hit / 0.75f) : 55 * (1 - Theme.InCubic((hit - 0.75f) / 0.25f));
            var st = g.Save();
            g.TranslateTransform(r.Right - 1, r.Y + r.Height * 0.52f);
            g.RotateTransform(ang - 28);
            float ps = r.Width * 0.74f;
            g.ScaleTransform(-1, 1); // a cabeça aponta para o bloco
            Px(g, Img("diamond_pickaxe"), new RectangleF(0, -ps * 0.85f, ps, ps));
            g.Restore(st);
        }

        /** Pronto: a esmeralda pula para fora, anel e faíscas quadradas. t em segundos. */
        public static void DoneBadge(Graphics g, RectangleF r, float t, bool burst)
        {
            float cx = r.X + r.Width / 2, cy = r.Y + r.Height / 2, R = r.Width / 2;
            float ring = Theme.Clamp01((t - 0.12f) / 0.7f);
            if (ring > 0 && ring < 1)
            {
                float rr = R * (1 + 0.75f * Theme.OutCubic(ring));
                using (var p = new Pen(Theme.A((int)((1 - ring) * 200), Theme.Leaf), 2.5f))
                    g.DrawRectangle(p, cx - rr, cy - rr, rr * 2, rr * 2);
            }
            if (burst)
            {
                float e = Theme.Clamp01((t - 0.2f) / 0.75f);
                if (e > 0 && e < 1)
                    for (int i = 0; i < 10; i++)
                    {
                        double a = (i * 36 + 18) * Math.PI / 180;
                        float dist = R + R * 1.2f * Theme.OutCubic(e), sz = 1.5f + 3.5f * (1 - e);
                        Fill(g, Theme.A((int)((1 - e) * 240), i % 2 == 0 ? Theme.Leaf : Theme.Gold),
                             cx + (float)Math.Cos(a) * dist - sz / 2, cy + (float)Math.Sin(a) * dist - sz / 2, sz, sz);
                    }
            }
            float sc = Theme.OutBack(t / 0.4f);
            if (sc <= 0.01f) return;
            float half = R * 1.05f * sc, lift = t > 0.6f ? (float)Math.Sin(t * 3) * 1.5f : 0;
            Px(g, Img("emerald"), new RectangleF(cx - half, cy - half + lift, half * 2, half * 2));
            float tw = (t % 1.4f) / 0.5f;
            if (tw < 1)
            {
                float z = 10 * (float)Math.Sin(Math.PI * tw);
                Px(g, Img("glint"), new RectangleF(cx + R * 0.35f - z / 2, cy - R * 0.5f - z / 2, z, z));
            }
        }

        /** Três fatias na horizontal da barra de XP, ampliada 2x. */
        static void XpStrip(Graphics g, Bitmap b, RectangleF r)
        {
            if (b == null) { Fill(g, Theme.Track, r.X, r.Y, r.Width, r.Height); return; }
            Px(g, b, new RectangleF(r.X, r.Y, 4, r.Height), new RectangleF(0, 0, 2, b.Height));
            Px(g, b, new RectangleF(r.X + 4, r.Y, r.Width - 8, r.Height), new RectangleF(2, 0, b.Width - 4, b.Height));
            Px(g, b, new RectangleF(r.Right - 4, r.Y, 4, r.Height), new RectangleF(b.Width - 2, 0, 2, b.Height));
        }

        /** Barra de experiência; -1 = indeterminada (um trecho indo e voltando). */
        public static void Bar(Graphics g, RectangleF r, float pct, bool done, float phase)
        {
            XpStrip(g, Img("experience_bar_background"), r);
            RectangleF fr;
            if (pct < 0 && !done)
            {
                float seg = r.Width * 0.28f;
                fr = new RectangleF(r.X + (float)((Math.Sin(phase * 2.1) + 1) / 2) * (r.Width - seg), r.Y, seg, r.Height);
            }
            else fr = new RectangleF(r.X, r.Y, r.Width * Theme.Clamp01((done ? 100 : pct) / 100f), r.Height);
            if (fr.Width < 0.5f) return;
            var st = g.Save();
            g.SetClip(fr, CombineMode.Intersect);
            XpStrip(g, Img("experience_bar_progress"), r);
            float sx = r.X - 30 + (phase * 90f) % (r.Width + 60);
            for (int i = 0; i < 3; i++) Fill(g, Color.FromArgb(60 + i * 30, 255, 255, 255), sx + i * 4, r.Y + 2, 4, r.Height - 4);
            g.Restore(st);
        }
    }
}
