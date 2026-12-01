// DECK — criado por Dhionathan Ribeiro. © 2026 Dhionathan Ribeiro. Gratuito e de código aberto; PROIBIDA A VENDA (veja LICENSE).
// Feito para ajudar as pessoas a ter uma internet e um computador melhores. O autor não autoriza a venda em nenhum momento.
// Ajudante nativo do DECK. Fica aberto e recebe comandos pela entrada padrão (uma linha, campos separados por TAB):
//   <id> TAB <comando> TAB <arg1> TAB <arg2>...
// Responde uma linha: <id> TAB ok [TAB valor]  ou  <id> TAB err TAB mensagem
//
//   keys <combo>             ex.: ctrl+shift+s, alt+tab, win+d, f5, playpause
//   text <base64> type|paste digita (ou cola) texto Unicode
//   vol get | set <0..1> | step <±d> | mute 1|0|toggle
//   appvol <exe> set <0..1> | step <±d> | mute 1|0|toggle
//   mmove <dx> <dy>          move o mouse (relativo, em pixels)
//   mbtn left|right|middle click|down|up|dbl
//   mwheel <dy> [dx]         rola (120 = um "dente" da rodinha)
//   perf                     JSON com uso da GPU (%) e do disco do Windows (% usado, GB livres)
//   mixer                    JSON com volume geral e apps com som (id, name, path, vol, mute, active)
//   bright set <0..100> | step <±d>
//   lock | sleep | minall
//   focus <exe ou caminho>   traz a janela do app para frente (err notfound se não estiver aberto)
//   fg                       exe do app em foco
//   shot <pasta>             salva print de todas as telas em PNG, devolve o caminho
// Compilar: npm run native (csc do .NET Framework, C# 5)
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Imaging;
using System.Globalization;
using System.IO;
using System.Management;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;
using System.Windows.Forms;

namespace DeckNative
{
    [ComImport, Guid("BCDE0395-E52F-467C-8E3D-C4579291692E")] class MMDeviceEnumeratorCom { }

    [ComImport, Guid("A95664D2-9614-4F35-A746-DE8DB63617E6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IMMDeviceEnumerator
    {
        [PreserveSig] int EnumAudioEndpoints(int dataFlow, int stateMask, out IntPtr devices);
        [PreserveSig] int GetDefaultAudioEndpoint(int dataFlow, int role, out IMMDevice device);
    }

    [ComImport, Guid("D666063F-1587-4E43-81F1-B948E807363F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IMMDevice
    {
        [PreserveSig] int Activate(ref Guid iid, int clsCtx, IntPtr p, [MarshalAs(UnmanagedType.IUnknown)] out object iface);
    }

    [ComImport, Guid("5CDF2C82-841E-4546-9722-0CF74078229A"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioEndpointVolume
    {
        [PreserveSig] int RegisterControlChangeNotify(IntPtr n);
        [PreserveSig] int UnregisterControlChangeNotify(IntPtr n);
        [PreserveSig] int GetChannelCount(out int c);
        [PreserveSig] int SetMasterVolumeLevel(float db, ref Guid ctx);
        [PreserveSig] int SetMasterVolumeLevelScalar(float level, ref Guid ctx);
        [PreserveSig] int GetMasterVolumeLevel(out float db);
        [PreserveSig] int GetMasterVolumeLevelScalar(out float level);
        [PreserveSig] int SetChannelVolumeLevel(int ch, float db, ref Guid ctx);
        [PreserveSig] int SetChannelVolumeLevelScalar(int ch, float level, ref Guid ctx);
        [PreserveSig] int GetChannelVolumeLevel(int ch, out float db);
        [PreserveSig] int GetChannelVolumeLevelScalar(int ch, out float level);
        [PreserveSig] int SetMute([MarshalAs(UnmanagedType.Bool)] bool mute, ref Guid ctx);
        [PreserveSig] int GetMute([MarshalAs(UnmanagedType.Bool)] out bool mute);
    }

    [ComImport, Guid("77AA99A0-1BD6-484F-8BC7-2C654C9A9B6F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioSessionManager2
    {
        [PreserveSig] int GetAudioSessionControl(IntPtr g, int f, out IntPtr c);
        [PreserveSig] int GetSimpleAudioVolume(IntPtr g, int f, out IntPtr v);
        [PreserveSig] int GetSessionEnumerator(out IAudioSessionEnumerator e);
    }

    [ComImport, Guid("E2F5BB11-0570-40CA-ACDD-3AA01277DEE8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioSessionEnumerator
    {
        [PreserveSig] int GetCount(out int count);
        [PreserveSig] int GetSession(int i, out IAudioSessionControl2 s);
    }

    [ComImport, Guid("bfb7ff88-7239-4fc9-8fa2-07c950be9c6d"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioSessionControl2
    {
        [PreserveSig] int GetState(out int state);
        [PreserveSig] int GetDisplayName([MarshalAs(UnmanagedType.LPWStr)] out string n);
        [PreserveSig] int SetDisplayName([MarshalAs(UnmanagedType.LPWStr)] string n, ref Guid ctx);
        [PreserveSig] int GetIconPath([MarshalAs(UnmanagedType.LPWStr)] out string p);
        [PreserveSig] int SetIconPath([MarshalAs(UnmanagedType.LPWStr)] string p, ref Guid ctx);
        [PreserveSig] int GetGroupingParam(out Guid g);
        [PreserveSig] int SetGroupingParam(ref Guid g, ref Guid ctx);
        [PreserveSig] int RegisterAudioSessionNotification(IntPtr n);
        [PreserveSig] int UnregisterAudioSessionNotification(IntPtr n);
        [PreserveSig] int GetSessionIdentifier([MarshalAs(UnmanagedType.LPWStr)] out string id);
        [PreserveSig] int GetSessionInstanceIdentifier([MarshalAs(UnmanagedType.LPWStr)] out string id);
        [PreserveSig] int GetProcessId(out int pid);
        [PreserveSig] int IsSystemSoundsSession();
    }

    [ComImport, Guid("C02216F6-8C67-4B5B-9D00-D008E73E0064"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioMeterInformation
    {
        [PreserveSig] int GetPeakValue(out float peak);
    }

    [ComImport, Guid("87CE5498-68D6-44E5-9215-6DA47EF883D8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface ISimpleAudioVolume
    {
        [PreserveSig] int SetMasterVolume(float level, ref Guid ctx);
        [PreserveSig] int GetMasterVolume(out float level);
        [PreserveSig] int SetMute([MarshalAs(UnmanagedType.Bool)] bool mute, ref Guid ctx);
        [PreserveSig] int GetMute([MarshalAs(UnmanagedType.Bool)] out bool mute);
    }

    static class Win
    {
        [StructLayout(LayoutKind.Sequential)]
        public struct INPUT { public int type; public INPUTUNION u; }
        [StructLayout(LayoutKind.Explicit)]
        public struct INPUTUNION { [FieldOffset(0)] public KEYBDINPUT ki; [FieldOffset(0)] public MOUSEINPUT mi; }
        [StructLayout(LayoutKind.Sequential)]
        public struct KEYBDINPUT { public ushort wVk; public ushort wScan; public uint dwFlags; public uint time; public IntPtr dwExtraInfo; }
        [StructLayout(LayoutKind.Sequential)]
        public struct MOUSEINPUT { public int dx, dy; public uint mouseData, dwFlags, time; public IntPtr dwExtraInfo; }

        [DllImport("user32.dll", SetLastError = true)] public static extern uint SendInput(uint n, INPUT[] inputs, int size);
        [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
        [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr h);
        [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr h, int cmd);
        [DllImport("user32.dll")] public static extern bool IsIconic(IntPtr h);
        [DllImport("user32.dll")] public static extern bool IsWindowVisible(IntPtr h);
        [DllImport("user32.dll")] public static extern bool BringWindowToTop(IntPtr h);
        [DllImport("user32.dll")] public static extern uint GetWindowThreadProcessId(IntPtr h, out uint pid);
        [DllImport("user32.dll")] public static extern bool AttachThreadInput(uint a, uint b, bool attach);
        [DllImport("kernel32.dll")] public static extern uint GetCurrentThreadId();
        [DllImport("user32.dll")] public static extern bool LockWorkStation();
        [DllImport("user32.dll")] public static extern IntPtr GetWindow(IntPtr h, uint cmd);
        [DllImport("user32.dll")] public static extern int GetWindowTextLength(IntPtr h);
        public delegate bool EnumProc(IntPtr h, IntPtr l);
        [DllImport("user32.dll")] public static extern bool EnumWindows(EnumProc cb, IntPtr l);
        [DllImport("powrprof.dll")] public static extern bool SetSuspendState(bool hibernate, bool force, bool disableWake);
        [DllImport("kernel32.dll", SetLastError = true)] public static extern IntPtr OpenProcess(uint access, bool inherit, int pid);
        [DllImport("kernel32.dll")] public static extern bool CloseHandle(IntPtr h);
        [DllImport("kernel32.dll", CharSet = CharSet.Unicode)] public static extern bool QueryFullProcessImageName(IntPtr h, int flags, StringBuilder sb, ref int size);

        // Brilho de monitores externos (DDC/CI)
        public delegate bool MonitorEnumProc(IntPtr hMon, IntPtr hdc, IntPtr rect, IntPtr data);
        [DllImport("user32.dll")] public static extern bool EnumDisplayMonitors(IntPtr hdc, IntPtr clip, MonitorEnumProc cb, IntPtr data);
        [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
        public struct PHYSICAL_MONITOR { public IntPtr h; [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 128)] public string desc; }
        [DllImport("dxva2.dll")] public static extern bool GetNumberOfPhysicalMonitorsFromHMONITOR(IntPtr hMon, out uint n);
        [DllImport("dxva2.dll")] public static extern bool GetPhysicalMonitorsFromHMONITOR(IntPtr hMon, uint n, [Out] PHYSICAL_MONITOR[] arr);
        [DllImport("dxva2.dll")] public static extern bool DestroyPhysicalMonitors(uint n, PHYSICAL_MONITOR[] arr);
        [DllImport("dxva2.dll")] public static extern bool GetMonitorBrightness(IntPtr h, out uint min, out uint cur, out uint max);
        [DllImport("dxva2.dll")] public static extern bool SetMonitorBrightness(IntPtr h, uint value);
    }

    static class Program
    {
        static Guid Ctx = Guid.Empty;
        static readonly object Out = new object();

        [STAThread]
        static void Main()
        {
            var input = new StreamReader(Console.OpenStandardInput(), new UTF8Encoding(false));
            Writer = new StreamWriter(Console.OpenStandardOutput(), new UTF8Encoding(false));
            string line;
            while ((line = input.ReadLine()) != null)
            {
                var a = line.Split('\t');
                if (a.Length < 2) continue;
                string id = a[0];
                try
                {
                    string r = Run(a);
                    Reply(id + "\tok" + (r != null ? "\t" + Clean(r) : ""));
                }
                catch (Exception e) { Reply(id + "\terr\t" + Clean(e.Message)); }
            }
        }

        static string Clean(string s) { return s.Replace('\t', ' ').Replace('\r', ' ').Replace('\n', ' '); }
        static StreamWriter Writer;
        static void Reply(string s) { lock (Out) { Writer.WriteLine(s); Writer.Flush(); } }
        static string Arg(string[] a, int i) { return a.Length > i ? a[i] : ""; }
        static float F(string s) { return float.Parse(s, CultureInfo.InvariantCulture); }
        static string Fs(float f) { return f.ToString("0.###", CultureInfo.InvariantCulture); }

        static string Run(string[] a)
        {
            switch (a[1])
            {
                case "ping": return "pong";
                case "keys": SendCombo(Arg(a, 2)); return null;
                case "text": TypeText(Encoding.UTF8.GetString(Convert.FromBase64String(Arg(a, 2))), Arg(a, 3) == "paste"); return null;
                case "vol": return MasterVolume(Arg(a, 2), Arg(a, 3));
                case "appvol": return AppVolume(Arg(a, 2), Arg(a, 3), Arg(a, 4));
                case "mixer": return Mixer();
                case "perf": return Perf();
                case "mmove": MouseInput(0x0001, int.Parse(Arg(a, 2)), int.Parse(Arg(a, 3)), 0); return null;
                case "mbtn": MouseButton(Arg(a, 2), Arg(a, 3)); return null;
                case "mwheel":
                    {
                        int y = int.Parse(Arg(a, 2)), x = Arg(a, 3) == "" ? 0 : int.Parse(Arg(a, 3));
                        if (y != 0) MouseInput(0x0800, 0, 0, y);
                        if (x != 0) MouseInput(0x1000, 0, 0, x);
                        return null;
                    }
                case "bright": return Brightness(Arg(a, 2), Arg(a, 3));
                case "lock": if (!Win.LockWorkStation()) throw new Exception("não bloqueou"); return null;
                case "sleep": Win.SetSuspendState(false, false, false); return null;
                case "minall":
                    {
                        var t = Type.GetTypeFromProgID("Shell.Application");
                        var shell = Activator.CreateInstance(t);
                        t.InvokeMember("MinimizeAll", System.Reflection.BindingFlags.InvokeMethod, null, shell, null);
                        Marshal.ReleaseComObject(shell);
                        return null;
                    }
                case "focus": return Focus(Arg(a, 2));
                case "fg": return ForegroundExe();
                case "shot": return Screenshot(Arg(a, 2));
                case "icon": return FileIcon(Arg(a, 2), Arg(a, 3));
                default: throw new Exception("comando desconhecido: " + a[1]);
            }
        }

        // ---------- Teclado ----------
        static readonly Dictionary<string, ushort> Keys = new Dictionary<string, ushort>(StringComparer.OrdinalIgnoreCase)
        {
            {"ctrl",0x11},{"control",0x11},{"shift",0x10},{"alt",0x12},{"win",0x5B},{"meta",0x5B},{"cmd",0x5B},
            {"enter",0x0D},{"return",0x0D},{"tab",0x09},{"esc",0x1B},{"escape",0x1B},{"space",0x20},{"backspace",0x08},
            {"delete",0x2E},{"del",0x2E},{"insert",0x2D},{"home",0x24},{"end",0x23},{"pageup",0x21},{"pagedown",0x22},
            {"up",0x26},{"down",0x28},{"left",0x25},{"right",0x27},{"printscreen",0x2C},{"prtsc",0x2C},{"pause",0x13},
            {"capslock",0x14},{"numlock",0x90},{"scrolllock",0x91},{"menu",0x5D},
            {"playpause",0xB3},{"next",0xB0},{"prev",0xB1},{"previous",0xB1},{"stop",0xB2},
            {"mute",0xAD},{"volumemute",0xAD},{"volumeup",0xAF},{"volumedown",0xAE},
            {"plus",0xBB},{"=",0xBB},{"minus",0xBD},{"-",0xBD},{",",0xBC},{".",0xBE},{"/",0xBF},{";",0xBA},
            {"'",0xDE},{"[",0xDB},{"]",0xDD},{"\\",0xDC},{"`",0xC0},
            {"num0",0x60},{"num1",0x61},{"num2",0x62},{"num3",0x63},{"num4",0x64},{"num5",0x65},{"num6",0x66},
            {"num7",0x67},{"num8",0x68},{"num9",0x69},{"nummul",0x6A},{"numadd",0x6B},{"numsub",0x6D},{"numdec",0x6E},{"numdiv",0x6F},
        };

        static ushort Vk(string k)
        {
            ushort v;
            if (Keys.TryGetValue(k, out v)) return v;
            if (k.Length == 1)
            {
                char c = char.ToUpperInvariant(k[0]);
                if ((c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')) return c;
            }
            if (k.Length >= 2 && (k[0] == 'f' || k[0] == 'F'))
            {
                int n;
                if (int.TryParse(k.Substring(1), out n) && n >= 1 && n <= 24) return (ushort)(0x6F + n);
            }
            throw new Exception("tecla desconhecida: " + k);
        }

        static bool Extended(ushort vk)
        {
            return (vk >= 0x21 && vk <= 0x2E) || vk == 0x5B || vk == 0x5D || vk == 0x6F || vk == 0x90 || (vk >= 0xA6 && vk <= 0xB7);
        }

        static Win.INPUT Key(ushort vk, bool up)
        {
            var i = new Win.INPUT { type = 1 };
            i.u.ki.wVk = vk;
            i.u.ki.dwFlags = (uint)((up ? 2 : 0) | (Extended(vk) ? 1 : 0));
            return i;
        }

        static void Send(List<Win.INPUT> list)
        {
            if (list.Count == 0) return;
            uint n = Win.SendInput((uint)list.Count, list.ToArray(), Marshal.SizeOf(typeof(Win.INPUT)));
            if (n != list.Count) throw new Exception("o Windows bloqueou o teclado (app aberto como administrador?)");
        }

        // ---------- Mouse ----------
        static void MouseInput(uint flags, int dx, int dy, int data)
        {
            var i = new Win.INPUT { type = 0 };
            i.u.mi.dx = dx; i.u.mi.dy = dy; i.u.mi.dwFlags = flags; i.u.mi.mouseData = unchecked((uint)data);
            Send(new List<Win.INPUT> { i });
        }

        static void MouseButton(string b, string act)
        {
            uint down = b == "right" ? 0x0008u : b == "middle" ? 0x0020u : 0x0002u;
            uint up = down << 1;
            if (act == "down") { MouseInput(down, 0, 0, 0); return; }
            if (act == "up") { MouseInput(up, 0, 0, 0); return; }
            int n = act == "dbl" ? 2 : 1;
            for (int k = 0; k < n; k++) { MouseInput(down, 0, 0, 0); MouseInput(up, 0, 0, 0); if (n > 1) Thread.Sleep(30); }
        }

        // "ctrl+shift+s" ou sequência separada por espaço: "ctrl+c ctrl+v"
        static void SendCombo(string combo)
        {
            foreach (var chord in combo.Trim().Split(new[] { ' ' }, StringSplitOptions.RemoveEmptyEntries))
            {
                var parts = chord.Split('+');
                var vks = new List<ushort>();
                for (int i = 0; i < parts.Length; i++)
                {
                    string p = parts[i];
                    if (p == "" && i == parts.Length - 1) p = "plus"; // "ctrl++"
                    if (p == "") continue;
                    vks.Add(Vk(p));
                }
                var list = new List<Win.INPUT>();
                foreach (var v in vks) list.Add(Key(v, false));
                for (int i = vks.Count - 1; i >= 0; i--) list.Add(Key(vks[i], true));
                Send(list);
                Thread.Sleep(15);
            }
        }

        static void TypeText(string text, bool paste)
        {
            if (paste)
            {
                IDataObject old = null;
                try { old = Clipboard.GetDataObject(); } catch { }
                Clipboard.SetText(text);
                SendCombo("ctrl+v");
                Thread.Sleep(150);
                try { if (old != null) Clipboard.SetDataObject(old, true); } catch { }
                return;
            }
            var list = new List<Win.INPUT>();
            foreach (char c in text.Replace("\r\n", "\n"))
            {
                if (c == '\n') { list.Add(Key(0x0D, false)); list.Add(Key(0x0D, true)); continue; }
                if (c == '\t') { list.Add(Key(0x09, false)); list.Add(Key(0x09, true)); continue; }
                var d = new Win.INPUT { type = 1 }; d.u.ki.wScan = c; d.u.ki.dwFlags = 4;        // KEYEVENTF_UNICODE
                var u = new Win.INPUT { type = 1 }; u.u.ki.wScan = c; u.u.ki.dwFlags = 4 | 2;
                list.Add(d); list.Add(u);
            }
            for (int i = 0; i < list.Count; i += 200) Send(list.GetRange(i, Math.Min(200, list.Count - i)));
        }

        // ---------- Áudio ----------
        static IMMDevice DefaultDevice()
        {
            var en = (IMMDeviceEnumerator)new MMDeviceEnumeratorCom();
            IMMDevice dev;
            Marshal.ThrowExceptionForHR(en.GetDefaultAudioEndpoint(0, 1, out dev));
            return dev;
        }

        static T Activate<T>(IMMDevice dev, string iid)
        {
            var g = new Guid(iid);
            object o;
            Marshal.ThrowExceptionForHR(dev.Activate(ref g, 23, IntPtr.Zero, out o));
            return (T)o;
        }

        static string MasterVolume(string op, string val)
        {
            var v = Activate<IAudioEndpointVolume>(DefaultDevice(), "5CDF2C82-841E-4546-9722-0CF74078229A");
            float cur; v.GetMasterVolumeLevelScalar(out cur);
            bool mute; v.GetMute(out mute);
            if (op == "set") { cur = Clamp(F(val)); v.SetMasterVolumeLevelScalar(cur, ref Ctx); if (mute) v.SetMute(false, ref Ctx); mute = false; }
            else if (op == "step") { cur = Clamp(cur + F(val)); v.SetMasterVolumeLevelScalar(cur, ref Ctx); if (mute) v.SetMute(false, ref Ctx); mute = false; }
            else if (op == "mute") { mute = val == "toggle" ? !mute : val == "1"; v.SetMute(mute, ref Ctx); }
            return Fs(cur) + (mute ? " mute" : "");
        }

        static float Clamp(float f) { return Math.Max(0f, Math.Min(1f, f)); }

        static string AppVolume(string app, string op, string val)
        {
            string want = Path.GetFileNameWithoutExtension(app).ToLowerInvariant();
            var en = (IMMDeviceEnumerator)new MMDeviceEnumeratorCom();
            IMMDevice dev;
            Marshal.ThrowExceptionForHR(en.GetDefaultAudioEndpoint(0, 1, out dev));
            var mgr = Activate<IAudioSessionManager2>(dev, "77AA99A0-1BD6-484F-8BC7-2C654C9A9B6F");
            IAudioSessionEnumerator se; mgr.GetSessionEnumerator(out se);
            int count; se.GetCount(out count);
            float result = -1; bool anyMute = false; bool found = false;
            bool? targetMute = null;
            for (int i = 0; i < count; i++)
            {
                IAudioSessionControl2 s; se.GetSession(i, out s);
                int pid; s.GetProcessId(out pid);
                if (pid == 0) continue;
                string name;
                try { name = Process.GetProcessById(pid).ProcessName.ToLowerInvariant(); } catch { continue; }
                if (name != want) continue;
                found = true;
                var vol = (ISimpleAudioVolume)s;
                float cur; vol.GetMasterVolume(out cur);
                bool m; vol.GetMute(out m);
                if (op == "set") { cur = Clamp(F(val)); vol.SetMasterVolume(cur, ref Ctx); }
                else if (op == "step") { cur = Clamp(cur + F(val)); vol.SetMasterVolume(cur, ref Ctx); }
                else if (op == "mute")
                {
                    if (targetMute == null) targetMute = val == "toggle" ? !m : val == "1";
                    vol.SetMute(targetMute.Value, ref Ctx); m = targetMute.Value;
                }
                result = cur; anyMute |= m;
            }
            if (!found) throw new Exception(app + " não está tocando som agora");
            return Fs(result) + (anyMute ? " mute" : "");
        }

        // ---------- Desempenho: GPU (soma dos motores 3D, como o Gerenciador de Tarefas) e disco ----------
        // Lê a categoria inteira de uma vez (rápido) e calcula a taxa com a leitura anterior.
        static Dictionary<string, CounterSample> GpuPrev = new Dictionary<string, CounterSample>();
        static string Perf()
        {
            float g = 0;
            try
            {
                var data = new PerformanceCounterCategory("GPU Engine").ReadCategory();
                var util = data["utilization percentage"];
                var cur = new Dictionary<string, CounterSample>();
                if (util != null)
                    foreach (InstanceData i in util.Values)
                    {
                        if (!i.InstanceName.EndsWith("engtype_3D")) continue;
                        cur[i.InstanceName] = i.Sample;
                        CounterSample old;
                        if (GpuPrev.TryGetValue(i.InstanceName, out old)) g += CounterSample.Calculate(old, i.Sample);
                    }
                GpuPrev = cur;
            }
            catch { g = -1; }
            var d = new DriveInfo(Path.GetPathRoot(Environment.SystemDirectory));
            double used = d.TotalSize > 0 ? 100.0 * (d.TotalSize - d.TotalFreeSpace) / d.TotalSize : 0;
            return "{\"gpu\":" + (g < 0 ? "null" : Math.Min(100, Math.Round(g)).ToString(CultureInfo.InvariantCulture))
                + ",\"disk\":" + Math.Round(used).ToString(CultureInfo.InvariantCulture)
                + ",\"diskFree\":" + Math.Round(d.TotalFreeSpace / 1073741824.0).ToString(CultureInfo.InvariantCulture)
                + ",\"diskTotal\":" + Math.Round(d.TotalSize / 1073741824.0).ToString(CultureInfo.InvariantCulture) + "}";
        }

        // Lista o volume geral e os apps com som (agrupados pelo nome do processo), em JSON
        static string Mixer()
        {
            var v = Activate<IAudioEndpointVolume>(DefaultDevice(), "5CDF2C82-841E-4546-9722-0CF74078229A");
            float master; v.GetMasterVolumeLevelScalar(out master);
            bool mmute; v.GetMute(out mmute);
            var mgr = Activate<IAudioSessionManager2>(DefaultDevice(), "77AA99A0-1BD6-484F-8BC7-2C654C9A9B6F");
            IAudioSessionEnumerator se; mgr.GetSessionEnumerator(out se);
            int count; se.GetCount(out count);
            var order = new List<string>();
            var info = new Dictionary<string, string[]>(); // nome -> [titulo, caminho, volume, mute, ativo, pico]
            for (int i = 0; i < count; i++)
            {
                IAudioSessionControl2 s; se.GetSession(i, out s);
                int state; s.GetState(out state);
                if (state == 2) continue;                     // expirada
                int pid; s.GetProcessId(out pid);
                if (pid == 0) continue;
                string name, path = ExeOf(pid);
                try { name = Process.GetProcessById(pid).ProcessName.ToLowerInvariant(); } catch { continue; }
                var vol = (ISimpleAudioVolume)s;
                float cur; vol.GetMasterVolume(out cur);
                bool m; vol.GetMute(out m);
                string[] e;
                if (!info.TryGetValue(name, out e))
                {
                    string title = name;
                    try { if (path != "") { var d = FileVersionInfo.GetVersionInfo(path).FileDescription; if (!string.IsNullOrWhiteSpace(d)) title = d.Trim(); } } catch { }
                    e = new[] { title, path, Fs(cur), m ? "1" : "0", "0", "0" };
                    info[name] = e; order.Add(name);
                }
                if (state == 1) { e[4] = "1"; e[2] = Fs(cur); e[3] = m ? "1" : "0"; }
                float peak = 0;
                try { ((IAudioMeterInformation)s).GetPeakValue(out peak); } catch { }
                if (peak > F(e[5])) e[5] = Fs(peak);
            }
            var sb = new StringBuilder();
            sb.Append("{\"master\":").Append(Fs(master)).Append(",\"mute\":").Append(mmute ? "true" : "false").Append(",\"apps\":[");
            for (int i = 0; i < order.Count; i++)
            {
                var e = info[order[i]];
                if (i > 0) sb.Append(',');
                sb.Append("{\"id\":").Append(Js(order[i])).Append(",\"name\":").Append(Js(e[0])).Append(",\"path\":").Append(Js(e[1]))
                  .Append(",\"vol\":").Append(e[2]).Append(",\"mute\":").Append(e[3] == "1" ? "true" : "false")
                  .Append(",\"active\":").Append(e[4] == "1" ? "true" : "false").Append(",\"peak\":").Append(e[5]).Append('}');
            }
            return sb.Append("]}").ToString();
        }

        static string Js(string s)
        {
            var sb = new StringBuilder("\"");
            foreach (char c in s)
            {
                if (c == '"' || c == '\\') sb.Append('\\').Append(c);
                else if (c < 0x20) sb.Append("\\u").Append(((int)c).ToString("x4"));
                else sb.Append(c);
            }
            return sb.Append('"').ToString();
        }

        // ---------- Brilho ----------
        static string Brightness(string op, string val)
        {
            int done = 0; int last = -1;
            // Notebook: WMI
            try
            {
                var scope = new ManagementScope("root\\WMI");
                int cur = -1;
                using (var q = new ManagementObjectSearcher(scope, new SelectQuery("WmiMonitorBrightness")))
                    foreach (ManagementObject o in q.Get()) { cur = Convert.ToInt32(o["CurrentBrightness"]); break; }
                if (cur >= 0)
                {
                    int target = op == "set" ? (int)F(val) : cur + (int)F(val);
                    target = Math.Max(0, Math.Min(100, target));
                    using (var q = new ManagementObjectSearcher(scope, new SelectQuery("WmiMonitorBrightnessMethods")))
                        foreach (ManagementObject o in q.Get()) { o.InvokeMethod("WmiSetBrightness", new object[] { 1u, (byte)target }); done++; }
                    last = target;
                }
            }
            catch { }
            // Monitores externos: DDC/CI
            Win.EnumDisplayMonitors(IntPtr.Zero, IntPtr.Zero, delegate (IntPtr hMon, IntPtr hdc, IntPtr r, IntPtr d)
            {
                uint n;
                if (!Win.GetNumberOfPhysicalMonitorsFromHMONITOR(hMon, out n) || n == 0) return true;
                var arr = new Win.PHYSICAL_MONITOR[n];
                if (!Win.GetPhysicalMonitorsFromHMONITOR(hMon, n, arr)) return true;
                foreach (var pm in arr)
                {
                    uint min, cur, max;
                    if (!Win.GetMonitorBrightness(pm.h, out min, out cur, out max) || max <= min) continue;
                    double pct = (cur - min) * 100.0 / (max - min);
                    double target = op == "set" ? F(val) : pct + F(val);
                    target = Math.Max(0, Math.Min(100, target));
                    if (Win.SetMonitorBrightness(pm.h, (uint)Math.Round(min + (max - min) * target / 100.0))) { done++; last = (int)target; }
                }
                Win.DestroyPhysicalMonitors(n, arr);
                return true;
            }, IntPtr.Zero);
            if (done == 0) throw new Exception("nenhum monitor aceitou controle de brilho (ative DDC/CI no menu do monitor)");
            return last.ToString();
        }

        // ---------- Janelas ----------
        static string ExeOf(int pid)
        {
            IntPtr h = Win.OpenProcess(0x1000, false, pid); // QUERY_LIMITED_INFORMATION
            if (h == IntPtr.Zero) return "";
            try { var sb = new StringBuilder(1024); int size = sb.Capacity; return Win.QueryFullProcessImageName(h, 0, sb, ref size) ? sb.ToString() : ""; }
            finally { Win.CloseHandle(h); }
        }

        static string ForegroundExe()
        {
            uint pid; Win.GetWindowThreadProcessId(Win.GetForegroundWindow(), out pid);
            return ExeOf((int)pid);
        }

        static string Focus(string target)
        {
            string want = Path.GetFileNameWithoutExtension(target).ToLowerInvariant();
            bool full = target.Contains("\\");
            IntPtr best = IntPtr.Zero;
            Win.EnumWindows(delegate (IntPtr h, IntPtr l)
            {
                if (!Win.IsWindowVisible(h) || Win.GetWindow(h, 4) != IntPtr.Zero || Win.GetWindowTextLength(h) == 0) return true; // 4 = GW_OWNER
                uint pid; Win.GetWindowThreadProcessId(h, out pid);
                string exe = ExeOf((int)pid);
                if (exe == "") return true;
                bool match = full ? string.Equals(exe, target, StringComparison.OrdinalIgnoreCase)
                                  : Path.GetFileNameWithoutExtension(exe).ToLowerInvariant() == want;
                if (match) { best = h; return false; }   // EnumWindows vai do topo para baixo: a primeira é a mais recente
                return true;
            }, IntPtr.Zero);
            if (best == IntPtr.Zero) throw new Exception("notfound");
            if (Win.IsIconic(best)) Win.ShowWindow(best, 9); // SW_RESTORE
            uint fgPid;
            uint fgThread = Win.GetWindowThreadProcessId(Win.GetForegroundWindow(), out fgPid);
            uint me = Win.GetCurrentThreadId();
            Win.AttachThreadInput(me, fgThread, true);
            // Um toque de Alt libera o SetForegroundWindow para processos em segundo plano
            Send(new List<Win.INPUT> { Key(0x12, false), Key(0x12, true) });
            Win.BringWindowToTop(best);
            Win.SetForegroundWindow(best);
            Win.AttachThreadInput(me, fgThread, false);
            return "ok";
        }

        // ---------- Ícone de arquivo (256 px do sistema, recortado e reduzido para 128) ----------
        [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
        struct SHFILEINFO { public IntPtr hIcon; public int iIcon; public uint attr; [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 260)] public string name; [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 80)] public string type; }
        [DllImport("shell32.dll", CharSet = CharSet.Unicode)] static extern IntPtr SHGetFileInfo(string path, uint attr, ref SHFILEINFO info, uint size, uint flags);
        [DllImport("shell32.dll", EntryPoint = "#727")] static extern int SHGetImageList(int list, ref Guid iid, out IImageList ppv);
        [DllImport("user32.dll")] static extern bool DestroyIcon(IntPtr h);

        [ComImport, Guid("46EB5926-582E-4017-9FDF-E8998DAA0950"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
        interface IImageList
        {
            [PreserveSig] int Add(IntPtr a, IntPtr b, ref int i);
            [PreserveSig] int ReplaceIcon(int i, IntPtr h, ref int r);
            [PreserveSig] int SetOverlayImage(int a, int b);
            [PreserveSig] int Replace(int i, IntPtr a, IntPtr b);
            [PreserveSig] int AddMasked(IntPtr a, int c, ref int i);
            [PreserveSig] int Draw(IntPtr p);
            [PreserveSig] int Remove(int i);
            [PreserveSig] int GetIcon(int i, int flags, ref IntPtr icon);
        }

        static Bitmap SysIcon(string path, int list)
        {
            var info = new SHFILEINFO();
            if (SHGetFileInfo(path, 0, ref info, (uint)Marshal.SizeOf(info), 0x4000) == IntPtr.Zero) return null; // SHGFI_SYSICONINDEX
            var iid = new Guid("46EB5926-582E-4017-9FDF-E8998DAA0950");
            IImageList il;
            if (SHGetImageList(list, ref iid, out il) != 0) return null;
            IntPtr h = IntPtr.Zero;
            il.GetIcon(info.iIcon, 1, ref h); // ILD_TRANSPARENT
            if (h == IntPtr.Zero) return null;
            try { using (var ic = Icon.FromHandle(h)) return ic.ToBitmap(); } finally { DestroyIcon(h); }
        }

        static Rectangle Opaque(Bitmap b)
        {
            int minX = b.Width, minY = b.Height, maxX = -1, maxY = -1;
            for (int y = 0; y < b.Height; y++) for (int x = 0; x < b.Width; x++)
                if (b.GetPixel(x, y).A > 8) { if (x < minX) minX = x; if (y < minY) minY = y; if (x > maxX) maxX = x; if (y > maxY) maxY = y; }
            return maxX < 0 ? Rectangle.Empty : Rectangle.FromLTRB(minX, minY, maxX + 1, maxY + 1);
        }

        static string FileIcon(string path, string outFile)
        {
            Bitmap src = SysIcon(path, 4);                 // SHIL_JUMBO 256
            Rectangle r = src != null ? Opaque(src) : Rectangle.Empty;
            if (src == null || r.Width <= 48)              // ícone pequeno no meio do 256: usa o de 48
            {
                if (src != null) src.Dispose();
                src = SysIcon(path, 2);                    // SHIL_EXTRALARGE 48
                if (src == null) throw new Exception("sem ícone");
                r = Opaque(src);
            }
            if (r.IsEmpty) r = new Rectangle(0, 0, src.Width, src.Height);
            int side = Math.Max(r.Width, r.Height);
            using (var outBmp = new Bitmap(128, 128, PixelFormat.Format32bppArgb))
            {
                using (var g = Graphics.FromImage(outBmp))
                {
                    g.InterpolationMode = System.Drawing.Drawing2D.InterpolationMode.HighQualityBicubic;
                    g.PixelOffsetMode = System.Drawing.Drawing2D.PixelOffsetMode.HighQuality;
                    float s = 128f / side;
                    float w = r.Width * s, hgt = r.Height * s;
                    g.DrawImage(src, new RectangleF((128 - w) / 2, (128 - hgt) / 2, w, hgt), r, GraphicsUnit.Pixel);
                }
                outBmp.Save(outFile, ImageFormat.Png);
            }
            src.Dispose();
            return outFile;
        }

        // ---------- Print ----------
        static string Screenshot(string dir)
        {
            if (dir == "") dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.MyPictures), "Screenshots");
            Directory.CreateDirectory(dir);
            Rectangle all = SystemInformation.VirtualScreen;
            using (var bmp = new Bitmap(all.Width, all.Height, PixelFormat.Format32bppArgb))
            {
                using (var g = Graphics.FromImage(bmp)) g.CopyFromScreen(all.Left, all.Top, 0, 0, all.Size);
                string file = Path.Combine(dir, "DECK " + DateTime.Now.ToString("yyyy-MM-dd HH-mm-ss") + ".png");
                bmp.Save(file, ImageFormat.Png);
                return file;
            }
        }
    }
}
