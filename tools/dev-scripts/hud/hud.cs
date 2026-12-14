// Painel "no que o Claude está trabalhando" (sempre por cima, recolhível) e aviso de fim de pedido, com animações leves e
// sons sintetizados na hora (sem arquivos). Compilado uma vez pelo hud-load.ps1 e guardado em %LOCALAPPDATA%\WildWonderHud.
// C# 5 (o compilador do Windows PowerShell 5.1): nada de $"", ?. ou membros com =>.
//
// Leveza: tudo que é estático (fundo, textos, botões) é desenhado num bitmap em cache; a cada quadro só entram o ícone
// animado e a barra. O relógio roda a 30 fps só enquanto algo se mexe; parado ou escondido cai para 4 verificações/s.
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Text;
using System.Globalization;
using System.IO;
using System.Media;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;
using System.Windows.Forms;

namespace WWHud
{
    static class Theme
    {
        public static readonly Color Bg1 = Color.FromArgb(27, 37, 30);
        public static readonly Color Bg2 = Color.FromArgb(15, 21, 17);
        public static readonly Color Leaf = Color.FromArgb(124, 212, 92);
        public static readonly Color LeafDark = Color.FromArgb(62, 140, 58);
        public static readonly Color LeafDim = Color.FromArgb(52, 84, 48);
        public static readonly Color Gold = Color.FromArgb(242, 182, 64);
        public static readonly Color GoldDark = Color.FromArgb(196, 128, 36);
        public static readonly Color Text = Color.FromArgb(238, 243, 236);
        public static readonly Color Sub = Color.FromArgb(150, 170, 154);
        public static readonly Color Track = Color.FromArgb(38, 52, 42);

        static string family;

        /** Fonte em pixels lógicos (o desenho inteiro é escalado pelo DPI). */
        public static Font F(float px, FontStyle style)
        {
            if (family == null)
            {
                family = "Segoe UI";
                foreach (FontFamily f in FontFamily.Families)
                {
                    if (f.Name == "Segoe UI Variable Text") { family = f.Name; break; }
                }
            }
            return new Font(family, px, style, GraphicsUnit.Pixel);
        }

        public static GraphicsPath Round(RectangleF r, float rad)
        {
            var p = new GraphicsPath();
            float d = Math.Min(rad * 2, Math.Min(r.Width, r.Height));
            if (d <= 0.5f) { p.AddRectangle(r); return p; }
            p.AddArc(r.X, r.Y, d, d, 180, 90);
            p.AddArc(r.Right - d, r.Y, d, d, 270, 90);
            p.AddArc(r.Right - d, r.Bottom - d, d, d, 0, 90);
            p.AddArc(r.X, r.Bottom - d, d, d, 90, 90);
            p.CloseFigure();
            return p;
        }

        public static float Clamp01(float v) { return v < 0 ? 0 : (v > 1 ? 1 : v); }
        public static float OutCubic(float t) { t = Clamp01(t) - 1; return t * t * t + 1; }
        public static float InCubic(float t) { t = Clamp01(t); return t * t * t; }
        public static float OutBack(float t)
        {
            t = Clamp01(t);
            const float c1 = 1.70158f, c3 = c1 + 1;
            return 1 + c3 * (float)Math.Pow(t - 1, 3) + c1 * (float)Math.Pow(t - 1, 2);
        }
        public static Color A(int alpha, Color c) { return Color.FromArgb(Math.Max(0, Math.Min(255, alpha)), c); }
    }

    static class Native
    {
        [DllImport("dwmapi.dll")] static extern int DwmSetWindowAttribute(IntPtr h, int attr, ref int val, int size);
        [DllImport("user32.dll")] public static extern bool ReleaseCapture();
        [DllImport("user32.dll")] public static extern IntPtr SendMessage(IntPtr h, int msg, IntPtr w, IntPtr l);
        [DllImport("user32.dll")] public static extern bool SetProcessDPIAware();

        /** Cantos arredondados e borda fina do próprio Windows 11 (no 10 só é ignorado). */
        public static void Round(IntPtr h, Color border)
        {
            try
            {
                int pref = 2;
                DwmSetWindowAttribute(h, 33, ref pref, 4);
                int col = border.R | (border.G << 8) | (border.B << 16);
                DwmSetWindowAttribute(h, 34, ref col, 4);
            }
            catch { }
        }
    }

    /** Estado compartilhado entre os scripts e o painel: arquivos chave=valor em %LOCALAPPDATA%\WildWonderHud. */
    public static class Store
    {
        public static readonly string Dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "WildWonderHud");
        public static string StatePath { get { return Path.Combine(Dir, "state.txt"); } }
        public static string PrefsPath { get { return Path.Combine(Dir, "prefs.txt"); } }

        static string brandCache;
        static DateTime brandAt;

        /** Nome do mod no topo do painel: brand.txt, gravado pelo status.ps1 a partir do project.json. */
        public static string Brand()
        {
            if (brandCache == null || (DateTime.UtcNow - brandAt).TotalSeconds > 2)
            {
                brandAt = DateTime.UtcNow;
                string b = "MOD DEV";
                try
                {
                    string p = Path.Combine(Dir, "brand.txt");
                    if (File.Exists(p))
                    {
                        string t = File.ReadAllText(p, Encoding.UTF8).Trim();
                        if (t.Length > 0) b = t.ToUpperInvariant();
                    }
                }
                catch { }
                brandCache = b;
            }
            return brandCache;
        }

        public static Dictionary<string, string> Read(string path)
        {
            var d = new Dictionary<string, string>();
            try
            {
                using (var fs = new FileStream(path, FileMode.Open, FileAccess.Read, FileShare.ReadWrite | FileShare.Delete))
                using (var sr = new StreamReader(fs, Encoding.UTF8))
                {
                    string line;
                    while ((line = sr.ReadLine()) != null)
                    {
                        int i = line.IndexOf('=');
                        if (i > 0) d[line.Substring(0, i)] = line.Substring(i + 1);
                    }
                }
            }
            catch { }
            return d;
        }

        public static void Write(string path, Dictionary<string, string> d)
        {
            try
            {
                Directory.CreateDirectory(Dir);
                var sb = new StringBuilder();
                foreach (var kv in d)
                {
                    sb.Append(kv.Key).Append('=').Append((kv.Value ?? "").Replace("\r", " ").Replace("\n", " ")).Append('\n');
                }
                string tmp = path + "." + Environment.TickCount + ".tmp";
                File.WriteAllText(tmp, sb.ToString(), new UTF8Encoding(false));
                if (File.Exists(path)) File.Replace(tmp, path, null);
                else File.Move(tmp, path);
            }
            catch { }
        }

        public static string Get(Dictionary<string, string> d, string k, string def)
        {
            string v;
            return d.TryGetValue(k, out v) ? v : def;
        }

        public static string Pref(string k, string def) { return Get(Read(PrefsPath), k, def); }

        public static void SetPref(string k, string v)
        {
            var d = Read(PrefsPath);
            d[k] = v;
            Write(PrefsPath, d);
        }

        public static bool Muted
        {
            get { return Pref("muted", "0") == "1"; }
            set { SetPref("muted", value ? "1" : "0"); }
        }

        /**
         * Atualiza a tarefa. Um texto de tarefa diferente (ou qualquer chamada depois de concluída) começa uma tarefa
         * nova, com o relógio zerado. detail "<keep>" mantém o detalhe; progress -2 mantém, -1 é indeterminado.
         */
        public static void SetStatus(string task, string detail, int progress, bool done) { SetStatus(task, detail, progress, done, 0); }

        /** Estimativa máxima aceita em minutos; acima disso é quase certo que veio em segundos. */
        public const int MaxEtaMin = 240;

        /** Minutos; um valor acima de {@link #MaxEtaMin} é lido como segundos (600 = 10 min, não 10 h). */
        public static int SaneEta(int eta)
        {
            if (eta > MaxEtaMin) eta = (int)Math.Ceiling(eta / 60.0);
            return Math.Max(1, Math.Min(eta, MaxEtaMin));
        }

        /** {@code eta}: estimativa em minutos para o pedido todo (0 = mantém a que já tinha). */
        public static void SetStatus(string task, string detail, int progress, bool done, int eta)
        {
            var d = Read(StatePath);
            string cur = Get(d, "task", "");
            string st = Get(d, "state", "off");
            bool fresh = d.Count == 0 || st == "off" || (!string.IsNullOrEmpty(task) && (task != cur || st == "done"))
                         || (st == "done" && !done);
            if (fresh)
            {
                string now = DateTime.UtcNow.Ticks.ToString(CultureInfo.InvariantCulture);
                d = new Dictionary<string, string>();
                d["id"] = now;
                d["start"] = now;
                d["task"] = !string.IsNullOrEmpty(task) ? task : (cur.Length > 0 ? cur : "Trabalhando");
                d["detail"] = "";
                d["progress"] = "-1";
            }
            if (detail != null && detail != "<keep>") d["detail"] = detail;
            if (eta > 0) d["eta"] = SaneEta(eta).ToString(CultureInfo.InvariantCulture);
            if (progress >= -1) d["progress"] = Math.Min(100, progress).ToString(CultureInfo.InvariantCulture);
            d["state"] = done ? "done" : "work";
            if (done)
            {
                d["progress"] = "100";
                d["end"] = DateTime.UtcNow.Ticks.ToString(CultureInfo.InvariantCulture);
            }
            Write(StatePath, d);
        }

        public static void SetOff()
        {
            var d = Read(StatePath);
            d["state"] = "off";
            Write(StatePath, d);
        }

        /** Desfaz o "esconder" (×) da tarefa atual. */
        public static void Unhide() { SetPref("hidden", ""); }
    }

    /** Sons curtos sintetizados (seno com harmônicos e envelope de sino), guardados em memória. */
    public static class Sfx
    {
        const int Rate = 44100;
        static readonly Dictionary<string, byte[]> cache = new Dictionary<string, byte[]>();
        static SoundPlayer player;

        static void Note(float[] buf, double start, double freq, double dur, double vol, double decay, double attack)
        {
            int i0 = (int)(start * Rate), n = (int)(dur * Rate);
            for (int i = 0; i < n && i0 + i < buf.Length; i++)
            {
                double t = (double)i / Rate;
                double env = Math.Min(1.0, t / attack) * Math.Exp(-t * decay);
                double v = Math.Sin(2 * Math.PI * freq * t)
                           + 0.32 * Math.Sin(2 * Math.PI * freq * 2 * t) * Math.Exp(-t * decay * 0.8)
                           + 0.10 * Math.Sin(2 * Math.PI * freq * 3.01 * t) * Math.Exp(-t * decay * 2.0);
                buf[i0 + i] += (float)(v * env * vol);
            }
        }

        static byte[] Build(string name)
        {
            float[] b;
            switch (name)
            {
                case "done": // arpejo de sino subindo (Dó-Mi-Sol-Dó)
                    b = new float[(int)(Rate * 1.9)];
                    Note(b, 0.00, 1046.5, 1.8, 0.20, 3.0, 0.004);
                    Note(b, 0.09, 1318.5, 1.7, 0.18, 3.2, 0.004);
                    Note(b, 0.18, 1568.0, 1.6, 0.18, 3.4, 0.004);
                    Note(b, 0.30, 2093.0, 1.5, 0.15, 3.0, 0.004);
                    Note(b, 0.30, 523.25, 1.5, 0.10, 2.5, 0.010);
                    break;
                case "start": // duas notas suaves: "comecei"
                    b = new float[(int)(Rate * 0.7)];
                    Note(b, 0.00, 784.0, 0.6, 0.15, 6.5, 0.006);
                    Note(b, 0.08, 1174.7, 0.6, 0.15, 6.5, 0.006);
                    break;
                case "tick": // gota curtinha quando a barra avança
                    b = new float[(int)(Rate * 0.16)];
                    Note(b, 0.00, 1396.9, 0.15, 0.08, 28, 0.002);
                    Note(b, 0.03, 2093.0, 0.12, 0.05, 34, 0.002);
                    break;
                case "open":
                    b = new float[(int)(Rate * 0.2)];
                    Note(b, 0.00, 880, 0.1, 0.09, 30, 0.002);
                    Note(b, 0.045, 1318.5, 0.15, 0.09, 28, 0.002);
                    break;
                case "close":
                    b = new float[(int)(Rate * 0.2)];
                    Note(b, 0.00, 1318.5, 0.1, 0.09, 30, 0.002);
                    Note(b, 0.045, 880, 0.15, 0.09, 28, 0.002);
                    break;
                default:
                    return null;
            }
            return Wav(b);
        }

        static byte[] Wav(float[] s)
        {
            var ms = new MemoryStream();
            var w = new BinaryWriter(ms);
            int bytes = s.Length * 2;
            w.Write(Encoding.ASCII.GetBytes("RIFF")); w.Write(36 + bytes); w.Write(Encoding.ASCII.GetBytes("WAVE"));
            w.Write(Encoding.ASCII.GetBytes("fmt ")); w.Write(16); w.Write((short)1); w.Write((short)1);
            w.Write(Rate); w.Write(Rate * 2); w.Write((short)2); w.Write((short)16);
            w.Write(Encoding.ASCII.GetBytes("data")); w.Write(bytes);
            int fade = Math.Min(s.Length, Rate / 50);
            for (int i = 0; i < s.Length; i++)
            {
                double v = Math.Tanh(s[i] * 1.2); // limitador suave, nunca estoura
                if (i > s.Length - fade) v *= (double)(s.Length - i) / fade;
                w.Write((short)(v * 30000));
            }
            w.Flush();
            return ms.ToArray();
        }

        public static void Play(string name)
        {
            if (Store.Muted) return;
            try
            {
                byte[] wav;
                lock (cache)
                {
                    if (!cache.TryGetValue(name, out wav)) { wav = Build(name); cache[name] = wav; }
                }
                if (wav == null) return;
                var p = new SoundPlayer(new MemoryStream(wav));
                p.Play();
                player = p;
            }
            catch { }
        }
    }

    static class Draw
    {
        /** Selo de "pronto": círculo verde-dourado que pula, anel que se abre, faíscas e o visto desenhado. t em segundos. */
        public static void DoneBadge(Graphics g, RectangleF r, float t, float stroke, bool burst)
        {
            float cx = r.X + r.Width / 2, cy = r.Y + r.Height / 2, R = r.Width / 2;
            float ring = Theme.Clamp01((t - 0.12f) / 0.7f);
            if (ring > 0 && ring < 1)
            {
                float rr = R * (1 + 0.75f * Theme.OutCubic(ring));
                using (var p = new Pen(Theme.A((int)((1 - ring) * 170), Theme.Leaf), stroke * 0.8f))
                    g.DrawEllipse(p, cx - rr, cy - rr, rr * 2, rr * 2);
            }
            if (burst)
            {
                float e = Theme.Clamp01((t - 0.2f) / 0.75f);
                if (e > 0 && e < 1)
                {
                    for (int i = 0; i < 10; i++)
                    {
                        double a = (i * 36 + 18) * Math.PI / 180;
                        float dist = R + R * 1.25f * Theme.OutCubic(e);
                        float sz = 1.2f + 3.2f * (1 - e);
                        using (var b = new SolidBrush(Theme.A((int)((1 - e) * 230), i % 2 == 0 ? Theme.Leaf : Theme.Gold)))
                            g.FillEllipse(b, cx + (float)Math.Cos(a) * dist - sz / 2, cy + (float)Math.Sin(a) * dist - sz / 2, sz, sz);
                    }
                }
            }
            float sc = Theme.OutBack((t - 0.0f) / 0.38f);
            if (sc > 0.01f)
            {
                float rad = R * sc;
                var cr = new RectangleF(cx - rad, cy - rad, rad * 2, rad * 2);
                using (var b = new LinearGradientBrush(new RectangleF(r.X - 1, r.Y - 1, r.Width + 2, r.Height + 2), Theme.Leaf, Theme.Gold, 45f))
                    g.FillEllipse(b, cr);
                if (rad > 4)
                    using (var p = new Pen(Theme.A(70, Color.White), 1f))
                        g.DrawArc(p, cx - rad + 2, cy - rad + 2, rad * 2 - 4, rad * 2 - 4, 200, 100);
            }
            float c = Theme.OutCubic((t - 0.22f) / 0.4f);
            if (c > 0)
            {
                var pts = new[] {
                    new PointF(r.X + r.Width * 0.29f, r.Y + r.Height * 0.53f),
                    new PointF(r.X + r.Width * 0.44f, r.Y + r.Height * 0.68f),
                    new PointF(r.X + r.Width * 0.72f, r.Y + r.Height * 0.36f) };
                using (var p = new Pen(Color.FromArgb(22, 34, 24), stroke * 1.05f))
                {
                    p.StartCap = LineCap.Round; p.EndCap = LineCap.Round; p.LineJoin = LineJoin.Round;
                    Partial(g, p, pts, c);
                }
            }
        }

        static void Partial(Graphics g, Pen p, PointF[] pts, float frac)
        {
            float total = 0;
            for (int i = 1; i < pts.Length; i++) total += Dist(pts[i - 1], pts[i]);
            float left = total * frac;
            var list = new List<PointF> { pts[0] };
            for (int i = 1; i < pts.Length && left > 0; i++)
            {
                float seg = Dist(pts[i - 1], pts[i]);
                float k = Math.Min(1, left / seg);
                list.Add(new PointF(pts[i - 1].X + (pts[i].X - pts[i - 1].X) * k, pts[i - 1].Y + (pts[i].Y - pts[i - 1].Y) * k));
                left -= seg;
            }
            if (list.Count >= 2) g.DrawLines(p, list.ToArray());
        }

        static float Dist(PointF a, PointF b) { return (float)Math.Sqrt((a.X - b.X) * (a.X - b.X) + (a.Y - b.Y) * (a.Y - b.Y)); }

        /** Anel girando de "trabalhando": arco que estica e encolhe, rastro e um ponto que respira no meio. */
        public static void Spinner(Graphics g, RectangleF r, float phase, float stroke)
        {
            using (var p = new Pen(Theme.Track, stroke)) g.DrawEllipse(p, r);
            float a = phase * 290f;
            float sweep = 75 + 55 * (float)Math.Sin(phase * 2.3);
            using (var p = new Pen(Theme.A(80, Theme.Leaf), stroke))
            {
                p.StartCap = LineCap.Round; p.EndCap = LineCap.Round;
                g.DrawArc(p, r, a - 45, 45);
            }
            using (var p = new Pen(Theme.Leaf, stroke))
            {
                p.StartCap = LineCap.Round; p.EndCap = LineCap.Round;
                g.DrawArc(p, r, a, sweep);
            }
            float cx = r.X + r.Width / 2, cy = r.Y + r.Height / 2;
            float pr = r.Width * 0.13f * (1 + 0.28f * (float)Math.Sin(phase * 3.4));
            using (var b = new SolidBrush(Theme.A(70, Theme.Leaf))) g.FillEllipse(b, cx - pr * 1.9f, cy - pr * 1.9f, pr * 3.8f, pr * 3.8f);
            using (var b = new SolidBrush(Theme.Leaf)) g.FillEllipse(b, cx - pr, cy - pr, pr * 2, pr * 2);
        }

        /** Barra de progresso arredondada com brilho correndo; -1 = indeterminada (um trecho indo e voltando). */
        public static void Bar(Graphics g, RectangleF r, float pct, bool done, float phase)
        {
            using (var path = Theme.Round(r, r.Height / 2))
            using (var b = new SolidBrush(Theme.Track))
                g.FillPath(b, path);
            RectangleF fr;
            if (pct < 0 && !done)
            {
                float seg = r.Width * 0.28f;
                float x = r.X + (float)((Math.Sin(phase * 2.1) + 1) / 2) * (r.Width - seg);
                fr = new RectangleF(x, r.Y, seg, r.Height);
            }
            else
            {
                float fw = r.Width * Theme.Clamp01(pct / 100f);
                if (fw < 0.5f) return;
                fr = new RectangleF(r.X, r.Y, Math.Max(fw, r.Height), r.Height);
            }
            using (var path = Theme.Round(fr, r.Height / 2))
            {
                Color c1 = done ? Theme.GoldDark : Theme.LeafDark, c2 = done ? Theme.Gold : Theme.Leaf;
                using (var b = new LinearGradientBrush(new RectangleF(fr.X - 1, fr.Y, fr.Width + 2, fr.Height), c1, c2, 0f))
                    g.FillPath(b, path);
                if (!done && fr.Width > 6)
                {
                    float span = fr.Width + 60;
                    float sx = fr.X - 30 + (phase * 85f) % span;
                    var clip = g.Clip;
                    g.SetClip(path, CombineMode.Intersect);
                    using (var sb = new LinearGradientBrush(new RectangleF(sx - 22, r.Y, 44, r.Height), Color.Transparent, Color.Transparent, 0f))
                    {
                        var blend = new ColorBlend(3);
                        blend.Colors = new[] { Color.FromArgb(0, 255, 255, 255), Color.FromArgb(120, 255, 255, 255), Color.FromArgb(0, 255, 255, 255) };
                        blend.Positions = new[] { 0f, 0.5f, 1f };
                        sb.InterpolationColors = blend;
                        g.FillRectangle(sb, sx - 22, r.Y, 44, r.Height);
                    }
                    g.Clip = clip;
                }
            }
        }
    }

    class BaseForm : Form
    {
        protected float S = 1f;

        public BaseForm()
        {
            FormBorderStyle = FormBorderStyle.None;
            StartPosition = FormStartPosition.Manual;
            ShowInTaskbar = false;
            TopMost = true;
            BackColor = Theme.Bg2;
            SetStyle(ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.UserPaint, true);
            using (var g = Graphics.FromHwnd(IntPtr.Zero)) S = g.DpiX / 96f;
        }

        protected override bool ShowWithoutActivation { get { return true; } }

        protected override CreateParams CreateParams
        {
            get
            {
                var cp = base.CreateParams;
                cp.ExStyle |= 0x80 | 0x08000000 | 0x8; // TOOLWINDOW (fora do Alt+Tab), NOACTIVATE (não rouba o foco), TOPMOST
                cp.ClassStyle |= 0x20000;              // sombra
                return cp;
            }
        }

        protected override void OnHandleCreated(EventArgs e)
        {
            base.OnHandleCreated(e);
            Native.Round(Handle, Theme.LeafDim);
        }

        protected virtual void PaintFrame(PaintEventArgs e) { }

        /** Um quadro com erro nunca vira o "X vermelho" do WinForms: o erro vai para o log e o próximo quadro tenta de novo. */
        protected override void OnPaint(PaintEventArgs e)
        {
            try { PaintFrame(e); }
            catch (Exception ex)
            {
                App.Log(GetType().Name, ex);
            }
        }

        protected void BeginDrag()
        {
            Native.ReleaseCapture();
            Native.SendMessage(Handle, 0xA1, (IntPtr)2, IntPtr.Zero); // arrasta como se fosse a barra de título
        }

        protected void PaintBackground(Graphics g, float w, float h, int glow)
        {
            using (var br = new LinearGradientBrush(new RectangleF(0, -1, w, h + 2), Theme.Bg1, Theme.Bg2, 90f))
                g.FillRectangle(br, -1, -1, w + 2, h + 2);
            using (var path = new GraphicsPath())
            {
                path.AddEllipse(-50, -40, 160, h + 80);
                using (var pg = new PathGradientBrush(path))
                {
                    pg.CenterColor = Theme.A(glow, Theme.Leaf);
                    pg.SurroundColors = new[] { Theme.A(0, Theme.Leaf) };
                    g.FillPath(pg, path);
                }
            }
            using (var p = new Pen(Theme.A(20, Color.White))) g.DrawLine(p, 10, 0.5f, w - 10, 0.5f);
        }

        protected static string Clock(TimeSpan t)
        {
            if (t.TotalSeconds < 0) t = TimeSpan.Zero;
            return t.TotalHours >= 1 ? string.Format("{0}:{1:00}:{2:00}", (int)t.TotalHours, t.Minutes, t.Seconds)
                                     : string.Format("{0}:{1:00}", (int)t.TotalMinutes, t.Seconds);
        }
    }

    /** O painel: tarefa atual, detalhe, tempo e barra. Recolhe numa pílula, esconde até a próxima tarefa, arrasta e lembra onde ficou. */
    class HudForm : BaseForm
    {
        const float EW = 384, EH = 96, CW = 150, CH = 40;
        readonly System.Windows.Forms.Timer timer = new System.Windows.Forms.Timer();
        DateTime lastFrame = DateTime.UtcNow, lastPoll = DateTime.MinValue, fileTime = DateTime.MinValue;
        DateTime start = DateTime.UtcNow, end = DateTime.MinValue, doneAt = DateTime.MinValue, lastTick = DateTime.MinValue, lastUpdate = DateTime.UtcNow;
        string task = "", detail = "", state = "", id = "";
        /** Estimativa inicial do pedido inteiro em minutos (status.ps1 -Eta); 0 = sem. */
        int etaMin;
        float target = -1, shown = 0, phase = 0, alpha = 0, doneAnim = 0;
        bool collapsed, started, muted;
        string hiddenId = "";
        int hover = -1;
        Bitmap layer;
        string layerKey;
        readonly Font fHead, fTask, fDetail, fPct, fSmall;

        public HudForm()
        {
            fHead = Theme.F(10.5f, FontStyle.Bold);
            fTask = Theme.F(14.5f, FontStyle.Bold);
            fDetail = Theme.F(12f, FontStyle.Regular);
            fPct = Theme.F(12.5f, FontStyle.Bold);
            fSmall = Theme.F(11.5f, FontStyle.Regular);
            collapsed = Store.Pref("collapsed", "0") == "1";
            Opacity = 0;
            timer.Interval = 33;
            timer.Tick += OnTick;
            timer.Start();
        }

        bool Done { get { return state == "done"; } }

        void Poll()
        {
            DateTime t;
            try { t = File.GetLastWriteTimeUtc(Store.StatePath); } catch { return; }
            if (t == fileTime) return;
            var d = Store.Read(Store.StatePath);
            if (d.Count == 0) return;
            fileTime = t;
            string nid = Store.Get(d, "id", ""), nstate = Store.Get(d, "state", "work");
            float np;
            float.TryParse(Store.Get(d, "progress", "-1"), NumberStyles.Float, CultureInfo.InvariantCulture, out np);
            long st, en;
            long.TryParse(Store.Get(d, "start", "0"), out st);
            long.TryParse(Store.Get(d, "end", "0"), out en);
            if (nid != id)
            {
                shown = Math.Max(0, np);
                doneAnim = 0;
                if (nstate == "work") Sfx.Play("start");
            }
            else if (nstate == "work" && np > target + 0.5f && (DateTime.UtcNow - lastTick).TotalSeconds > 2)
            {
                Sfx.Play("tick");
                lastTick = DateTime.UtcNow;
            }
            if (nstate == "done" && state != "done") { doneAt = DateTime.UtcNow; doneAnim = 0; }
            id = nid;
            state = nstate;
            target = np;
            task = Store.Get(d, "task", "");
            detail = Store.Get(d, "detail", "");
            int.TryParse(Store.Get(d, "eta", "0"), out etaMin);
            start = new DateTime(Math.Max(0, st), DateTimeKind.Utc);
            end = en > 0 ? new DateTime(en, DateTimeKind.Utc) : DateTime.MinValue;
            lastUpdate = DateTime.UtcNow;
            started = true;
            layerKey = null;
        }

        bool Wanted()
        {
            if (!started || state == "off") return false;
            if (hiddenId == id) return false;
            if (Done && (DateTime.UtcNow - doneAt).TotalSeconds > 25) return false;
            return true;
        }

        void OnTick(object sender, EventArgs e)
        {
            var now = DateTime.UtcNow;
            float dt = (float)Math.Min(0.1, (now - lastFrame).TotalSeconds);
            lastFrame = now;
            if ((now - lastPoll).TotalMilliseconds >= 250)
            {
                lastPoll = now;
                Poll();
                var prefs = Store.Read(Store.PrefsPath);
                hiddenId = Store.Get(prefs, "hidden", "");
                muted = Store.Get(prefs, "muted", "0") == "1";
            }
            bool want = Wanted();
            if (want && !Visible) { alpha = 0; Opacity = 0; ApplyBounds(); Show(); }
            bool animating = false;
            float alphaTarget = want ? 1f : 0f;
            if (Math.Abs(alpha - alphaTarget) > 0.001f)
            {
                alpha = Theme.Clamp01(alpha + Math.Sign(alphaTarget - alpha) * dt / 0.25f);
                Opacity = 0.97 * Theme.OutCubic(alpha);
                animating = true;
            }
            if (Visible && !want && alpha <= 0) Hide();
            if (!want && !Visible && (state == "off" || (Done && (now - doneAt).TotalSeconds > 26) || (now - lastUpdate).TotalHours > 3))
            {
                timer.Stop();
                Application.ExitThread();
                return;
            }
            if (!Visible) { timer.Interval = 250; return; }
            phase += dt;
            float tgt = Done ? 100 : target;
            if (tgt >= 0 && Math.Abs(shown - tgt) > 0.05f)
            {
                shown += (tgt - shown) * Math.Min(1, dt * 5);
                animating = true;
            }
            if (Done) { if (doneAnim < 1.3f) { doneAnim += dt; animating = true; } }
            else animating = true;
            timer.Interval = animating ? 33 : 250;
            if (animating || layerKey != Key()) Invalidate();
        }

        string Elapsed()
        {
            DateTime to = Done ? (end != DateTime.MinValue ? end : doneAt) : DateTime.UtcNow;
            return Clock(to - start);
        }

        /**
         * Quanto falta: mistura a estimativa dada no começo (-Eta) com a que sai do ritmo do progresso (tempo gasto ×
         * o que falta ÷ o que já foi). Quanto mais avançado, mais vale o ritmo. Vazio sem nenhuma das duas.
         */
        string Remaining()
        {
            if (Done) return "";
            double spent = (DateTime.UtcNow - start).TotalMinutes;
            double byEta = etaMin > 0 ? Store.SaneEta(etaMin) - spent : double.NaN;
            // o ritmo só vale depois de uns minutos e uns passos (no começo, 1 min em 5% vira "faltam 19 min" do nada)
            double byPace = target >= 15 && target < 100 && spent >= 3 ? spent * (100 - target) / target : double.NaN;
            double rem;
            if (!double.IsNaN(byPace) && !double.IsNaN(byEta) && byEta > 0) { double w = target / 100.0; rem = byEta * (1 - w) + byPace * w; }
            else if (!double.IsNaN(byPace)) rem = byPace;
            else if (!double.IsNaN(byEta)) rem = byEta;
            else return "";
            rem = Math.Min(rem, Store.MaxEtaMin);
            if (rem < 1) return "quase lá";
            return "faltam ~" + (rem < 90 ? Math.Ceiling(rem).ToString("0", CultureInfo.InvariantCulture) + " min"
                                           : (rem / 60).ToString("0.#", CultureInfo.InvariantCulture) + " h");
        }

        string Key()
        {
            return (collapsed ? "c" : "e") + "|" + task + "|" + detail + "|" + state + "|" + hover + "|" + Elapsed() + "|" + Remaining() + "|" + muted + "|" + Width;
        }

        Rectangle WorkArea(Point p) { return Screen.FromPoint(p).WorkingArea; }

        void ApplyBounds()
        {
            var prim = Screen.PrimaryScreen.WorkingArea;
            int ax, ay;
            if (!int.TryParse(Store.Pref("ax", ""), out ax)) ax = prim.Right - (int)(16 * S);
            if (!int.TryParse(Store.Pref("ay", ""), out ay)) ay = prim.Top + (int)(16 * S);
            Place(ax, ay);
        }

        /** Posiciona pelo canto superior direito (assim recolher/expandir não pula de lugar). */
        void Place(int right, int top)
        {
            int w = (int)((collapsed ? CW : EW) * S), h = (int)((collapsed ? CH : EH) * S);
            var area = WorkArea(new Point(right - 1, top));
            int x = Math.Max(area.Left, Math.Min(area.Right - w, right - w));
            int y = Math.Max(area.Top, Math.Min(area.Bottom - h, top));
            Bounds = new Rectangle(x, y, w, h);
            layerKey = null;
        }

        void SetCollapsed(bool c)
        {
            int right = Right, top = Top;
            collapsed = c;
            hover = -1;
            Cursor = Cursors.Default;
            Store.SetPref("collapsed", c ? "1" : "0");
            Sfx.Play(c ? "close" : "open");
            Place(right, top);
            Invalidate();
        }

        RectangleF Btn(int i) { return new RectangleF(EW - 78 + i * 24, 7, 22, 22); }

        int HitButton(Point pt)
        {
            if (collapsed) return -1;
            var p = new PointF(pt.X / S, pt.Y / S);
            for (int i = 0; i < 3; i++) if (Btn(i).Contains(p)) return i;
            return -1;
        }

        protected override void OnMouseMove(MouseEventArgs e)
        {
            base.OnMouseMove(e);
            int h = HitButton(e.Location);
            if (h != hover)
            {
                hover = h;
                Cursor = h >= 0 ? Cursors.Hand : Cursors.Default;
                Invalidate();
            }
        }

        protected override void OnMouseLeave(EventArgs e)
        {
            base.OnMouseLeave(e);
            if (hover != -1) { hover = -1; Cursor = Cursors.Default; Invalidate(); }
        }

        protected override void OnMouseDown(MouseEventArgs e)
        {
            base.OnMouseDown(e);
            if (e.Button != MouseButtons.Left) return;
            int h = HitButton(e.Location);
            if (h == 0)
            {
                muted = !muted;
                Store.Muted = muted;
                if (!muted) Sfx.Play("open");
                Invalidate();
                return;
            }
            if (h == 1) { SetCollapsed(true); return; }
            if (h == 2) { Sfx.Play("close"); hiddenId = id; Store.SetPref("hidden", id); return; }
            Point before = Location;
            BeginDrag();
            if (Location == before)
            {
                if (collapsed) SetCollapsed(false);
            }
            else
            {
                Store.SetPref("ax", Right.ToString(CultureInfo.InvariantCulture));
                Store.SetPref("ay", Top.ToString(CultureInfo.InvariantCulture));
            }
        }

        void BuildLayer(string key)
        {
            if (layer != null) layer.Dispose();
            layer = new Bitmap(Math.Max(1, Width), Math.Max(1, Height));
            using (var g = Graphics.FromImage(layer))
            {
                g.SmoothingMode = SmoothingMode.AntiAlias;
                g.TextRenderingHint = TextRenderingHint.AntiAlias;
                g.ScaleTransform(S, S);
                float w = collapsed ? CW : EW, h = collapsed ? CH : EH;
                PaintBackground(g, w, h, collapsed ? 22 : 34);
                var right = new StringFormat { Alignment = StringAlignment.Far, Trimming = StringTrimming.None, FormatFlags = StringFormatFlags.NoWrap };
                var ell = new StringFormat { Trimming = StringTrimming.EllipsisCharacter, FormatFlags = StringFormatFlags.NoWrap };
                using (var sub = new SolidBrush(Theme.Sub))
                using (var txt = new SolidBrush(Theme.Text))
                using (var leaf = new SolidBrush(Done ? Theme.Gold : Theme.Leaf))
                {
                    if (collapsed)
                    {
                        g.DrawString(Elapsed(), fSmall, sub, new RectangleF(40, 7, w - 50, 16), right);
                    }
                    else
                    {
                        string brand = Store.Brand();
                        g.DrawString(brand, fHead, leaf, 70, 11);
                        float bw = g.MeasureString(brand, fHead).Width;
                        g.DrawString("·  " + (Done ? "CONCLUÍDO" : "TRABALHANDO") + "  ·  " + Elapsed(), fSmall, sub,
                                     new RectangleF(70 + bw, 10, w - 70 - bw - 84, 16), ell);
                        g.DrawString(task, fTask, txt, new RectangleF(70, 28, w - 70 - 14, 22), ell);
                        // quanto falta, no fim da linha do detalhe (em verde); o detalhe encolhe para caber
                        string rem = Remaining();
                        float rw = rem.Length > 0 ? g.MeasureString(rem, fSmall).Width + 8 : 0;
                        if (rem.Length > 0) g.DrawString(rem, fSmall, leaf, new RectangleF(70, 51, w - 70 - 14, 18), right);
                        g.DrawString(detail, fDetail, sub, new RectangleF(70, 50, w - 70 - 14 - rw, 18), ell);
                        for (int i = 0; i < 3; i++) DrawButton(g, i);
                    }
                }
            }
            layerKey = key;
        }

        void DrawButton(Graphics g, int i)
        {
            var r = Btn(i);
            bool hv = hover == i;
            if (hv)
            {
                using (var path = Theme.Round(r, 6))
                using (var b = new SolidBrush(Theme.A(i == 2 ? 60 : 26, i == 2 ? Color.FromArgb(220, 80, 70) : Color.White)))
                    g.FillPath(b, path);
            }
            float cx = r.X + r.Width / 2, cy = r.Y + r.Height / 2;
            using (var p = new Pen(hv ? Theme.Text : Theme.Sub, 1.6f))
            {
                p.StartCap = LineCap.Round; p.EndCap = LineCap.Round; p.LineJoin = LineJoin.Round;
                if (i == 0)
                {
                    var spk = new[] { new PointF(cx - 6, cy - 2.2f), new PointF(cx - 3.5f, cy - 2.2f), new PointF(cx, cy - 5.5f),
                                      new PointF(cx, cy + 5.5f), new PointF(cx - 3.5f, cy + 2.2f), new PointF(cx - 6, cy + 2.2f) };
                    g.DrawPolygon(p, spk);
                    if (muted)
                    {
                        g.DrawLine(p, cx + 3, cy - 3, cx + 7, cy + 3);
                        g.DrawLine(p, cx + 7, cy - 3, cx + 3, cy + 3);
                    }
                    else
                    {
                        g.DrawArc(p, cx - 2, cy - 3.5f, 6, 7, -55, 110);
                        g.DrawArc(p, cx - 2, cy - 6.5f, 10, 13, -55, 110);
                    }
                }
                else if (i == 1)
                {
                    g.DrawLine(p, cx - 5, cy + 1, cx + 5, cy + 1);
                }
                else
                {
                    g.DrawLine(p, cx - 4.5f, cy - 4.5f, cx + 4.5f, cy + 4.5f);
                    g.DrawLine(p, cx + 4.5f, cy - 4.5f, cx - 4.5f, cy + 4.5f);
                }
            }
        }

        protected override void PaintFrame(PaintEventArgs e)
        {
            string key = Key();
            if (layer == null || layerKey != key || layer.Width != Width || layer.Height != Height) BuildLayer(key);
            var g = e.Graphics;
            g.DrawImageUnscaled(layer, 0, 0);
            g.SmoothingMode = SmoothingMode.AntiAlias;
            g.TextRenderingHint = TextRenderingHint.AntiAlias;
            g.ScaleTransform(S, S);
            string pct = Done ? "100%" : (target < 0 ? "···" : ((int)Math.Round(shown)) + "%");
            using (var b = new SolidBrush(Done ? Theme.Gold : Theme.Text))
            {
                if (collapsed)
                {
                    var icon = new RectangleF(10, 9, 22, 22);
                    if (Done) Draw.DoneBadge(g, icon, doneAnim, 2.4f, false); else Draw.Spinner(g, icon, phase, 2.6f);
                    g.DrawString(pct, fPct, b, 40, 5);
                    Draw.Bar(g, new RectangleF(41, 27, CW - 52, 4), target, Done, phase);
                }
                else
                {
                    var icon = new RectangleF(17, 26, 40, 40);
                    if (Done) Draw.DoneBadge(g, icon, doneAnim, 3.4f, true); else Draw.Spinner(g, icon, phase, 3.4f);
                    Draw.Bar(g, new RectangleF(71, 75, EW - 71 - 62, 7), target, Done, phase);
                    g.DrawString(pct, fPct, b, new RectangleF(EW - 58, 69, 46, 18), new StringFormat { Alignment = StringAlignment.Far });
                }
            }
        }
    }

    /**
     * O aviso de "pronto": entra deslizando com um pulinho, selo animado, some sozinho em 60 s (para com o mouse em cima).
     * Com {@code launch} (o link curseforge://launch da instância de testes) ganha o botão "Jogar no perfil de testes".
     */
    class ToastForm : BaseForm
    {
        const float W = 400;
        readonly float H, textH;
        readonly string title, text, launch;
        readonly System.Windows.Forms.Timer timer = new System.Windows.Forms.Timer();
        readonly Font fHead, fTitle, fText, fBtn;
        DateTime t0, lastFrame;
        const float Life = 60f;
        float lived, closeT, el;
        bool hovering, closing;
        Point final;
        Bitmap layer;
        bool layerHover, layerBtn, btnHover;
        float pressT = -1;
        /** "  ·  EM 12 MIN": quanto o pedido levou (do painel), ou vazio. */
        readonly string took = "";

        public ToastForm(string title, string text, string launch)
        {
            try
            {
                var d = Store.Read(Store.StatePath);
                long st, en;
                if (long.TryParse(Store.Get(d, "start", "0"), out st) && st > 0)
                {
                    long.TryParse(Store.Get(d, "end", "0"), out en);
                    // só se o painel acabou de concluir esta tarefa (senão é a de um pedido antigo)
                    if (en <= st || (DateTime.UtcNow - new DateTime(en, DateTimeKind.Utc)).TotalMinutes > 2) throw new InvalidOperationException();
                    var span = new DateTime(en, DateTimeKind.Utc) - new DateTime(st, DateTimeKind.Utc);
                    int eta;
                    int.TryParse(Store.Get(d, "eta", "0"), out eta);
                    if (span.TotalHours < 12)
                        took = "  ·  EM " + (span.TotalMinutes < 1 ? "<1 MIN" : Math.Round(span.TotalMinutes).ToString("0", CultureInfo.InvariantCulture) + " MIN")
                               + (eta > 0 ? " (ESTIMADO " + Store.SaneEta(eta).ToString(CultureInfo.InvariantCulture) + " MIN)" : "");
                }
            }
            catch (Exception) { }
            this.title = title;
            this.text = text;
            this.launch = string.IsNullOrEmpty(launch) ? null : launch;
            fBtn = Theme.F(12f, FontStyle.Bold);
            fHead = Theme.F(10.5f, FontStyle.Bold);
            fTitle = Theme.F(15.5f, FontStyle.Bold);
            fText = Theme.F(12.5f, FontStyle.Regular);
            using (var bmp = new Bitmap(1, 1))
            using (var g = Graphics.FromImage(bmp))
            {
                var sz = g.MeasureString(text, fText, (int)(W - 76 - 20));
                textH = Math.Min(sz.Height + 2, fText.GetHeight() * 4 + 2);
            }
            H = Math.Max(108, 54 + textH + 24 + (this.launch != null ? 40 : 0));
            var area = Screen.PrimaryScreen.WorkingArea;
            final = new Point(area.Right - (int)((W + 16) * S), area.Bottom - (int)((H + 16) * S));
            Bounds = new Rectangle(final.X + (int)(60 * S), final.Y, (int)(W * S), (int)(H * S));
            Opacity = 0;
            timer.Interval = 15;
            timer.Tick += OnTick;
            Shown += delegate { t0 = lastFrame = DateTime.UtcNow; timer.Start(); Sfx.Play("done"); };
            MouseDown += delegate(object s, MouseEventArgs e)
            {
                if (closing || pressT >= 0) return;
                if (this.launch != null && Btn().Contains(new PointF(e.X / S, e.Y / S))) Launch();
                else closing = true;
            };
        }

        RectangleF Btn() { return new RectangleF(76, 54 + textH + 8, W - 76 - 20, 30); }

        /** Abre o CurseForge direto na instância de testes; o botão "afunda" e o aviso sai logo depois. */
        void Launch()
        {
            pressT = 0;
            Sfx.Play("open");
            try { Process.Start(new ProcessStartInfo(launch) { UseShellExecute = true }); }
            catch (Exception ex) { App.Log("launch", ex); }
        }

        void OnTick(object sender, EventArgs e)
        {
            var now = DateTime.UtcNow;
            float dt = (float)Math.Min(0.1, (now - lastFrame).TotalSeconds);
            lastFrame = now;
            el = (float)(now - t0).TotalSeconds;
            if (closing)
            {
                timer.Interval = 15;
                closeT += dt / 0.24f;
                Left = final.X + (int)(Theme.InCubic(closeT) * 90 * S);
                Opacity = 0.97 * (1 - Theme.Clamp01(closeT));
                if (closeT >= 1) { timer.Stop(); Close(); }
                return;
            }
            bool hov = Bounds.Contains(Cursor.Position);
            if (hov != hovering) hovering = hov;
            Point cp = PointToClient(Cursor.Position);
            bool bh = launch != null && hov && pressT < 0 && Btn().Contains(new PointF(cp.X / S, cp.Y / S));
            if (bh != btnHover) { btnHover = bh; Cursor = bh ? Cursors.Hand : Cursors.Default; }
            if (pressT >= 0)
            {
                pressT += dt / 0.45f;
                timer.Interval = 15;
                Invalidate();
                if (pressT >= 1) closing = true;
                return;
            }
            if (!hovering) lived += dt;
            if (lived >= Life) closing = true;
            if (el < 0.5f)
            {
                Left = final.X + (int)((1 - Theme.OutBack(el / 0.5f)) * 60 * S);
                Opacity = 0.97 * Theme.Clamp01(el / 0.2f);
            }
            else if (Left != final.X || Opacity < 0.97)
            {
                Left = final.X;
                Opacity = 0.97;
            }
            timer.Interval = el < 1.4f ? 15 : 100;
            Invalidate();
        }

        void BuildLayer()
        {
            if (layer != null) layer.Dispose();
            layer = new Bitmap(Math.Max(1, Width), Math.Max(1, Height));
            using (var g = Graphics.FromImage(layer))
            {
                g.SmoothingMode = SmoothingMode.AntiAlias;
                g.TextRenderingHint = TextRenderingHint.AntiAlias;
                g.ScaleTransform(S, S);
                PaintBackground(g, W, H, 40);
                var ell = new StringFormat { Trimming = StringTrimming.EllipsisCharacter, FormatFlags = StringFormatFlags.NoWrap };
                using (var leaf = new SolidBrush(Theme.Leaf))
                using (var txt = new SolidBrush(Theme.Text))
                using (var sub = new SolidBrush(Theme.Sub))
                {
                    g.DrawString("PEDIDO CONCLUÍDO" + took, fHead, leaf, 76, 14);
                    g.DrawString(title, fTitle, txt, new RectangleF(76, 28, W - 76 - 34, 24), ell);
                    g.DrawString(text, fText, sub, new RectangleF(76, 54, W - 76 - 20, textH),
                                 new StringFormat { Trimming = StringTrimming.EllipsisWord });
                }
                if (launch != null) DrawLaunch(g);
                if (hovering)
                {
                    var r = new RectangleF(W - 30, 9, 20, 20);
                    using (var path = Theme.Round(r, 6))
                    using (var b = new SolidBrush(Theme.A(26, Color.White)))
                        g.FillPath(b, path);
                    using (var p = new Pen(Theme.Text, 1.6f))
                    {
                        p.StartCap = LineCap.Round; p.EndCap = LineCap.Round;
                        g.DrawLine(p, W - 24, 15, W - 16, 23);
                        g.DrawLine(p, W - 16, 15, W - 24, 23);
                    }
                }
            }
            layerHover = hovering;
            layerBtn = btnHover;
        }

        /** Botão verde de jogar: triângulo de play, texto e um brilho leve no hover. */
        void DrawLaunch(Graphics g)
        {
            var r = Btn();
            using (var path = Theme.Round(r, 8))
            {
                using (var b = new LinearGradientBrush(new RectangleF(r.X, r.Y - 1, r.Width, r.Height + 2),
                                                       btnHover ? Theme.Leaf : Theme.LeafDark, btnHover ? Theme.LeafDark : Theme.A(255, Color.FromArgb(40, 98, 42)), 90f))
                    g.FillPath(b, path);
                using (var p = new Pen(Theme.A(btnHover ? 120 : 60, Color.White), 1f)) g.DrawPath(p, path);
            }
            string label = "Jogar no perfil de testes";
            float tw = g.MeasureString(label, fBtn).Width;
            float x0 = r.X + (r.Width - tw - 16) / 2, cy = r.Y + r.Height / 2;
            using (var b = new SolidBrush(Theme.Text))
            {
                g.FillPolygon(b, new[] { new PointF(x0, cy - 5.5f), new PointF(x0 + 9, cy), new PointF(x0, cy + 5.5f) });
                g.DrawString(label, fBtn, b, x0 + 14, cy - fBtn.GetHeight() / 2 - 0.5f);
            }
        }

        protected override void PaintFrame(PaintEventArgs e)
        {
            if (layer == null || layerHover != hovering || layerBtn != btnHover || layer.Width != Width) BuildLayer();
            var g = e.Graphics;
            g.DrawImageUnscaled(layer, 0, 0);
            g.SmoothingMode = SmoothingMode.AntiAlias;
            g.ScaleTransform(S, S);
            Draw.DoneBadge(g, new RectangleF(18, 22, 42, 42), el - 0.12f, 3.6f, true);
            if (pressT >= 0)
            {
                // clique: anel de luz que se abre a partir do botão
                var r = Btn();
                float t = Theme.OutCubic(pressT), grow = t * 10;
                using (var path = Theme.Round(new RectangleF(r.X - grow, r.Y - grow, r.Width + grow * 2, r.Height + grow * 2), 8 + grow))
                using (var p = new Pen(Theme.A((int)(200 * (1 - t)), Theme.Leaf), 2f))
                    g.DrawPath(p, path);
            }
            float left = 1 - Theme.Clamp01(lived / Life);
            if (left > 0)
            {
                var track = new RectangleF(76, H - 12, W - 76 - 20, 3);
                using (var path = Theme.Round(track, 1.5f))
                using (var b = new SolidBrush(Theme.Track))
                    g.FillPath(b, path);
                var r = new RectangleF(track.X, track.Y, Math.Max(3, track.Width * left), 3);
                using (var path = Theme.Round(r, 1.5f))
                using (var b = new LinearGradientBrush(new RectangleF(track.X - 1, r.Y, track.Width + 2, 3), Theme.LeafDark, Theme.Gold, 0f))
                    g.FillPath(b, path);
            }
        }
    }

    public static class App
    {
        const string MutexName = "Local\\WildWonderHud";

        public static void Log(string what, Exception ex)
        {
            try
            {
                Directory.CreateDirectory(Store.Dir);
                File.AppendAllText(Path.Combine(Store.Dir, "errors.log"), DateTime.Now + " " + what + ": " + ex + Environment.NewLine);
            }
            catch { }
        }

        static void Guard()
        {
            try { Native.SetProcessDPIAware(); } catch { }
            Application.SetUnhandledExceptionMode(UnhandledExceptionMode.CatchException);
            Application.ThreadException += delegate(object s, ThreadExceptionEventArgs e) { Log("thread", e.Exception); };
            AppDomain.CurrentDomain.UnhandledException += delegate(object s, UnhandledExceptionEventArgs e) { Log("domain", e.ExceptionObject as Exception); };
        }

        public static bool IsRunning()
        {
            Mutex m;
            if (Mutex.TryOpenExisting(MutexName, out m)) { m.Dispose(); return true; }
            return false;
        }

        public static void RunHud()
        {
            Guard();
            bool created;
            var m = new Mutex(true, MutexName, out created);
            if (!created) { m.Dispose(); return; }
            try
            {
                Application.EnableVisualStyles();
                var f = new HudForm();
                Application.Run(new ApplicationContext());
                GC.KeepAlive(f);
            }
            finally
            {
                m.ReleaseMutex();
                m.Dispose();
            }
        }

        public static void RunToast(string title, string text, string launch)
        {
            Guard();
            Application.EnableVisualStyles();
            Application.Run(new ToastForm(title, text, launch));
        }
    }
}
