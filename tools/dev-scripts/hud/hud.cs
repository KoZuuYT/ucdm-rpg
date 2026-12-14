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
        public static readonly Color Bg2 = Color.FromArgb(58, 40, 27);
        public static readonly Color Leaf = Color.FromArgb(128, 255, 32);
        public static readonly Color LeafDark = Color.FromArgb(62, 140, 58);
        public static readonly Color Gold = Color.FromArgb(255, 255, 85);
        public static readonly Color Text = Color.White;
        public static readonly Color Sub = Color.FromArgb(226, 216, 204);
        public static readonly Color Track = Color.FromArgb(30, 20, 12);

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
        [DllImport("user32.dll")] public static extern bool ReleaseCapture();
        [DllImport("user32.dll")] public static extern IntPtr SendMessage(IntPtr h, int msg, IntPtr w, IntPtr l);
        [DllImport("user32.dll")] public static extern bool SetProcessDPIAware();

        [StructLayout(LayoutKind.Sequential)] public struct XY { public int X, Y; }
        [StructLayout(LayoutKind.Sequential, Pack = 1)] public struct Blend { public byte Op, Flags, Alpha, Format; }
        [DllImport("user32.dll")] public static extern IntPtr GetDC(IntPtr h);
        [DllImport("user32.dll")] public static extern int ReleaseDC(IntPtr h, IntPtr dc);
        [DllImport("gdi32.dll")] public static extern IntPtr CreateCompatibleDC(IntPtr dc);
        [DllImport("gdi32.dll")] public static extern bool DeleteDC(IntPtr dc);
        [DllImport("gdi32.dll")] public static extern IntPtr SelectObject(IntPtr dc, IntPtr obj);
        [DllImport("gdi32.dll")] public static extern bool DeleteObject(IntPtr obj);
        [DllImport("user32.dll")] public static extern bool UpdateLayeredWindow(IntPtr h, IntPtr dst, IntPtr pos, ref XY size,
                                                                              IntPtr src, ref XY srcPos, int key, ref Blend blend, int flags);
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

    class BaseForm : Form
    {
        protected float S = 1f;

        public BaseForm()
        {
            FormBorderStyle = FormBorderStyle.None;
            StartPosition = FormStartPosition.Manual;
            ShowInTaskbar = false;
            TopMost = true;
            using (var g = Graphics.FromHwnd(IntPtr.Zero)) S = g.DpiX / 96f;
        }

        protected override bool ShowWithoutActivation { get { return true; } }

        protected override CreateParams CreateParams
        {
            get
            {
                var cp = base.CreateParams;
                // TOOLWINDOW (fora do Alt+Tab), NOACTIVATE (não rouba o foco), TOPMOST, LAYERED (transparência por pixel)
                cp.ExStyle |= 0x80 | 0x08000000 | 0x8 | 0x80000;
                return cp;
            }
        }

        /** Opacidade da janela inteira (o Opacity do WinForms não funciona junto com UpdateLayeredWindow). */
        public float Fade = 0;

        public virtual void Compose(Graphics g) { }

        /** Desenha um quadro num bitmap; um erro vai para o log e o próximo quadro tenta de novo. */
        public Bitmap Frame()
        {
            var bmp = new Bitmap(Math.Max(1, Width), Math.Max(1, Height), System.Drawing.Imaging.PixelFormat.Format32bppPArgb);
            try
            {
                using (var g = Graphics.FromImage(bmp))
                {
                    g.SmoothingMode = SmoothingMode.AntiAlias;
                    g.TextRenderingHint = TextRenderingHint.AntiAlias;
                    Compose(g);
                }
            }
            catch (Exception ex) { App.Log(GetType().Name, ex); }
            return bmp;
        }

        public void Render()
        {
            if (!IsHandleCreated || !Visible) return;
            using (var bmp = Frame())
            {
                IntPtr screen = Native.GetDC(IntPtr.Zero), mem = Native.CreateCompatibleDC(screen);
                IntPtr hbmp = bmp.GetHbitmap(Color.FromArgb(0)), old = Native.SelectObject(mem, hbmp);
                var size = new Native.XY { X = bmp.Width, Y = bmp.Height };
                var src = new Native.XY();
                var blend = new Native.Blend { Alpha = (byte)(255 * Theme.Clamp01(Fade)), Format = 1 };
                Native.UpdateLayeredWindow(Handle, screen, IntPtr.Zero, ref size, mem, ref src, 0, ref blend, 2);
                Native.SelectObject(mem, old);
                Native.DeleteObject(hbmp);
                Native.DeleteDC(mem);
                Native.ReleaseDC(IntPtr.Zero, screen);
            }
        }

        protected override void OnShown(EventArgs e)
        {
            base.OnShown(e);
            Render();
        }

        protected void BeginDrag()
        {
            Native.ReleaseCapture();
            Native.SendMessage(Handle, 0xA1, (IntPtr)2, IntPtr.Zero); // arrasta como se fosse a barra de título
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
            if (want && !Visible) { alpha = 0; Fade = 0; ApplyBounds(); Show(); }
            float alphaTarget = want ? 1f : 0f;
            if (Math.Abs(alpha - alphaTarget) > 0.001f)
            {
                alpha = Theme.Clamp01(alpha + Math.Sign(alphaTarget - alpha) * dt / 0.25f);
                Fade = Theme.OutCubic(alpha);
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
            if (tgt >= 0 && Math.Abs(shown - tgt) > 0.05f) shown += (tgt - shown) * Math.Min(1, dt * 5);
            if (Done) doneAnim += dt;
            // o cenário se mexe o tempo todo enquanto o painel está na tela
            timer.Interval = 33;
            Render();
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
            return (collapsed ? "c" : "e") + "|" + Store.Brand() + "|" + task + "|" + detail + "|" + state + "|" + hover + "|" + Elapsed() + "|" + Remaining() + "|" + muted + "|" + Width;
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

        /** Posiciona pelo canto superior direito do painel (a janela tem a folga dos personagens em volta). */
        void Place(int right, int top)
        {
            int w = (int)Math.Round((Scene.ML + (collapsed ? CW : EW) + Scene.MR) * S);
            int h = (int)Math.Round((Top0 + (collapsed ? CH : EH) + Scene.MB) * S);
            var area = WorkArea(new Point(right - 1, top));
            int x = Math.Max(area.Left, Math.Min(area.Right - w, right + (int)(Scene.MR * S) - w));
            int y = Math.Max(area.Top, Math.Min(area.Bottom - h, top - (int)(Top0 * S)));
            Bounds = new Rectangle(x, y, w, h);
            layerKey = null;
        }

        int Top0 { get { return collapsed ? Scene.MTSmall : Scene.MT; } }
        int PanelRight { get { return Right - (int)(Scene.MR * S); } }
        int PanelTop { get { return Top + (int)(Top0 * S); } }

        void SetCollapsed(bool c)
        {
            int right = PanelRight, top = PanelTop;
            collapsed = c;
            hover = -1;
            Cursor = Cursors.Default;
            Store.SetPref("collapsed", c ? "1" : "0");
            Sfx.Play(c ? "close" : "open");
            Place(right, top);
            Render();
        }

        RectangleF Btn(int i) { return new RectangleF(EW - 78 + i * 24, 7, 22, 22); }

        int HitButton(Point pt)
        {
            if (collapsed) return -1;
            var p = new PointF(pt.X / S - Scene.ML, pt.Y / S - Top0);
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
                Render();
            }
        }

        protected override void OnMouseLeave(EventArgs e)
        {
            base.OnMouseLeave(e);
            if (hover != -1) { hover = -1; Cursor = Cursors.Default; Render(); }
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
                Render();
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
                Store.SetPref("ax", PanelRight.ToString(CultureInfo.InvariantCulture));
                Store.SetPref("ay", PanelTop.ToString(CultureInfo.InvariantCulture));
            }
        }

        void BuildLayer(string key)
        {
            if (layer != null) layer.Dispose();
            float w = collapsed ? CW : EW, h = collapsed ? CH : EH;
            layer = new Bitmap((int)Math.Round(w * S), (int)Math.Round(h * S), System.Drawing.Imaging.PixelFormat.Format32bppPArgb);
            using (var g = Graphics.FromImage(layer))
            {
                g.SmoothingMode = SmoothingMode.AntiAlias;
                g.TextRenderingHint = TextRenderingHint.AntiAlias;
                g.ScaleTransform(S, S);
                Scene.Ground(g, w, h, S);
                var right = new StringFormat { Alignment = StringAlignment.Far, Trimming = StringTrimming.None, FormatFlags = StringFormatFlags.NoWrap };
                var ell = new StringFormat { Trimming = StringTrimming.EllipsisCharacter, FormatFlags = StringFormatFlags.NoWrap };
                Color accent = Done ? Theme.Gold : Theme.Leaf;
                if (collapsed)
                {
                    Scene.Text(g, Elapsed(), fSmall, Theme.Sub, new RectangleF(40, 9, w - 48, 16), right);
                }
                else
                {
                    string brand = Store.Brand();
                    Scene.Text(g, brand, fHead, accent, new RectangleF(70, 12, w - 70 - 84, 16), ell);
                    float bw = g.MeasureString(brand, fHead).Width;
                    Scene.Text(g, "·  " + (Done ? "CONCLUÍDO" : "TRABALHANDO") + "  ·  " + Elapsed(), fSmall, Theme.Sub,
                               new RectangleF(70 + bw, 11, w - 70 - bw - 84, 16), ell);
                    Scene.Text(g, task, fTask, Theme.Text, new RectangleF(70, 30, w - 70 - 14, 22), ell);
                    // quanto falta, no fim da linha do detalhe (em verde); o detalhe encolhe para caber
                    string rem = Remaining();
                    float rw = rem.Length > 0 ? g.MeasureString(rem, fSmall).Width + 8 : 0;
                    if (rem.Length > 0) Scene.Text(g, rem, fSmall, accent, new RectangleF(70, 53, w - 70 - 14, 18), right);
                    Scene.Text(g, detail, fDetail, Theme.Sub, new RectangleF(70, 52, w - 70 - 14 - rw, 18), ell);
                    for (int i = 0; i < 3; i++) DrawButton(g, i);
                }
            }
            layerKey = key;
        }

        void DrawButton(Graphics g, int i)
        {
            var r = Btn(i);
            bool hv = hover == i;
            Scene.McButton(g, r, hv);
            float cx = r.X + r.Width / 2, cy = r.Y + r.Height / 2;
            using (var p = new Pen(Theme.Text, 1.6f))
            {
                if (i == 0)
                {
                    var spk = new[] { new PointF(cx - 6, cy - 2.2f), new PointF(cx - 3.5f, cy - 2.2f), new PointF(cx, cy - 5.5f),
                                      new PointF(cx, cy + 5.5f), new PointF(cx - 3.5f, cy + 2.2f), new PointF(cx - 6, cy + 2.2f) };
                    g.DrawPolygon(p, spk);
                    if (muted)
                    {
                        g.DrawLine(p, cx + 2, cy - 3, cx + 6, cy + 3);
                        g.DrawLine(p, cx + 6, cy - 3, cx + 2, cy + 3);
                    }
                    else
                    {
                        g.DrawArc(p, cx - 2, cy - 3.5f, 6, 7, -55, 110);
                        g.DrawArc(p, cx - 3, cy - 6.5f, 10, 13, -50, 100);
                    }
                }
                else if (i == 1)
                {
                    g.DrawLine(p, cx - 5, cy + 3, cx + 5, cy + 3);
                }
                else
                {
                    g.DrawLine(p, cx - 4.5f, cy - 4.5f, cx + 4.5f, cy + 4.5f);
                    g.DrawLine(p, cx + 4.5f, cy - 4.5f, cx - 4.5f, cy + 4.5f);
                }
            }
        }

        public override void Compose(Graphics g)
        {
            string key = Key();
            if (layer == null || layerKey != key) BuildLayer(key);
            float ox = (float)Math.Round(Scene.ML * S), oy = (float)Math.Round(Top0 * S);
            g.DrawImageUnscaled(layer, (int)ox, (int)oy);
            g.TranslateTransform(ox, oy);
            g.ScaleTransform(S, S);
            float w = collapsed ? CW : EW;
            string pct = Done ? "100%" : (target < 0 ? "···" : ((int)Math.Round(shown)) + "%");
            Color pc = Done ? Theme.Gold : Theme.Leaf;
            var far = new StringFormat { Alignment = StringAlignment.Far, FormatFlags = StringFormatFlags.NoWrap };
            if (collapsed)
            {
                var icon = new RectangleF(9, 10, 24, 24);
                if (Done) Scene.DoneBadge(g, icon, doneAnim, false); else Scene.Mining(g, icon, phase);
                Scene.Text(g, pct, fPct, pc, new RectangleF(40, 9, 60, 18), StringFormat.GenericDefault);
                Scene.Bar(g, new RectangleF(41, 27, CW - 49, 8), target < 0 ? target : shown, Done, phase);
                Scene.DecorSmall(g, w, phase, S, Done);
            }
            else
            {
                var icon = new RectangleF(16, 28, 42, 42);
                if (Done) Scene.DoneBadge(g, icon, doneAnim, true); else Scene.Mining(g, icon, phase);
                Scene.Bar(g, new RectangleF(70, 75, EW - 70 - 62, 10), target < 0 ? target : shown, Done, phase);
                Scene.Text(g, pct, fPct, pc, new RectangleF(EW - 58, 71, 48, 18), far);
                if (Done) Scene.Party(g, w, phase);
                Scene.Decor(g, w, phase, S, Done);
                Scene.Petals(g, w, phase);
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
            final = new Point(area.Right - (int)((W + Scene.MR + 8) * S) - (int)(Scene.ML * S), area.Bottom - (int)((Scene.MT + H + Scene.MB + 8) * S));
            Bounds = new Rectangle(final.X + (int)(60 * S), final.Y, (int)Math.Round((Scene.ML + W + Scene.MR) * S), (int)Math.Round((Scene.MT + H + Scene.MB) * S));
            Fade = 0;
            timer.Interval = 15;
            timer.Tick += OnTick;
            Shown += delegate { t0 = lastFrame = DateTime.UtcNow; timer.Start(); Sfx.Play("done"); };
            MouseDown += delegate(object s, MouseEventArgs e)
            {
                if (closing || pressT >= 0) return;
                if (this.launch != null && Btn().Contains(new PointF(e.X / S - Scene.ML, e.Y / S - Scene.MT))) Launch();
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
                Fade = 1 - Theme.Clamp01(closeT);
                Render();
                if (closeT >= 1) { timer.Stop(); Close(); }
                return;
            }
            bool hov = Bounds.Contains(Cursor.Position);
            if (hov != hovering) hovering = hov;
            Point cp = PointToClient(Cursor.Position);
            bool bh = launch != null && hov && pressT < 0 && Btn().Contains(new PointF(cp.X / S - Scene.ML, cp.Y / S - Scene.MT));
            if (bh != btnHover) { btnHover = bh; Cursor = bh ? Cursors.Hand : Cursors.Default; }
            if (pressT >= 0)
            {
                pressT += dt / 0.45f;
                timer.Interval = 15;
                Render();
                if (pressT >= 1) closing = true;
                return;
            }
            if (!hovering) lived += dt;
            if (lived >= Life) closing = true;
            if (el < 0.5f)
            {
                Left = final.X + (int)((1 - Theme.OutBack(el / 0.5f)) * 60 * S);
                Fade = Theme.Clamp01(el / 0.2f);
            }
            else if (Left != final.X || Fade < 1)
            {
                Left = final.X;
                Fade = 1;
            }
            timer.Interval = el < 1.4f ? 15 : 33;
            Render();
        }

        void BuildLayer()
        {
            if (layer != null) layer.Dispose();
            layer = new Bitmap((int)Math.Round(W * S), (int)Math.Round(H * S), System.Drawing.Imaging.PixelFormat.Format32bppPArgb);
            using (var g = Graphics.FromImage(layer))
            {
                g.SmoothingMode = SmoothingMode.AntiAlias;
                g.TextRenderingHint = TextRenderingHint.AntiAlias;
                g.ScaleTransform(S, S);
                Scene.Ground(g, W, H, S);
                var ell = new StringFormat { Trimming = StringTrimming.EllipsisCharacter, FormatFlags = StringFormatFlags.NoWrap };
                Scene.Text(g, "PEDIDO CONCLUÍDO" + took, fHead, Theme.Leaf, new RectangleF(76, 14, W - 76 - 34, 16), ell);
                Scene.Text(g, title, fTitle, Theme.Gold, new RectangleF(76, 29, W - 76 - 34, 24), ell);
                Scene.Text(g, text, fText, Theme.Text, new RectangleF(76, 55, W - 76 - 20, textH),
                           new StringFormat { Trimming = StringTrimming.EllipsisWord });
                if (launch != null) DrawLaunch(g);
                if (hovering)
                {
                    Scene.McButton(g, new RectangleF(W - 30, 9, 20, 20), true);
                    using (var p = new Pen(Theme.Text, 1.6f))
                    {
                        g.DrawLine(p, W - 24, 15, W - 16, 23);
                        g.DrawLine(p, W - 16, 15, W - 24, 23);
                    }
                }
            }
            layerHover = hovering;
            layerBtn = btnHover;
        }

        /** Botão de jogar no estilo do menu do Minecraft. */
        void DrawLaunch(Graphics g)
        {
            var r = Btn();
            Scene.McButton(g, r, btnHover);
            string label = "Jogar no perfil de testes";
            float tw = g.MeasureString(label, fBtn).Width;
            float x0 = r.X + (r.Width - tw - 16) / 2, cy = r.Y + r.Height / 2;
            using (var b = new SolidBrush(Theme.Leaf))
                g.FillPolygon(b, new[] { new PointF(x0, cy - 5.5f), new PointF(x0 + 9, cy), new PointF(x0, cy + 5.5f) });
            Scene.Text(g, label, fBtn, Theme.Text, new RectangleF(x0 + 14, cy - fBtn.GetHeight() / 2 - 0.5f, tw + 8, 20), StringFormat.GenericDefault);
        }

        public override void Compose(Graphics g)
        {
            if (layer == null || layerHover != hovering || layerBtn != btnHover) BuildLayer();
            float ox = (float)Math.Round(Scene.ML * S), oy = (float)Math.Round(Scene.MT * S);
            g.DrawImageUnscaled(layer, (int)ox, (int)oy);
            g.TranslateTransform(ox, oy);
            g.ScaleTransform(S, S);
            Scene.DoneBadge(g, new RectangleF(18, 30, 42, 42), el - 0.12f, true);
            if (pressT >= 0)
            {
                // clique: anel de luz que se abre a partir do botão
                var r = Btn();
                float t = Theme.OutCubic(pressT), grow = t * 10;
                using (var p = new Pen(Theme.A((int)(200 * (1 - t)), Theme.Leaf), 2f))
                    g.DrawRectangle(p, r.X - grow, r.Y - grow, r.Width + grow * 2, r.Height + grow * 2);
            }
            float left = 1 - Theme.Clamp01(lived / Life);
            if (left > 0) Scene.Bar(g, new RectangleF(76, H - 14, W - 76 - 20, 8), left * 100, false, el);
            Scene.Party(g, W, el);
            Scene.Decor(g, W, el, S, el < 6 || hovering);
            Scene.Petals(g, W, el);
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
