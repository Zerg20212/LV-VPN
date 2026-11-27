using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Net;
using System.Security.Cryptography;
using System.Text.RegularExpressions;
using System.Threading.Tasks;
using System.Web.Script.Serialization;
using System.Windows.Forms;

class Setup : Form {
    const string Api = "https://api.github.com/repos/Zerg20212/LV-VPN/releases/latest";
    public class Asset { public string name, digest, browser_download_url; public long size; }
    public class Release { public string tag_name; public Asset[] assets; }
    readonly Label state = new Label();
    readonly Button action = new Button();
    readonly ProgressBar progress = new ProgressBar();
    bool working;
    readonly bool resumeClient;
    string installed;
    static readonly Color Purple = Color.FromArgb(119,78,236);

    Setup(bool update) {
        resumeClient=update;
        Text="Установка LV VPN"; ClientSize=new Size(464,240); FormBorderStyle=FormBorderStyle.FixedDialog;
        MaximizeBox=false; StartPosition=FormStartPosition.CenterScreen;
        Icon=Icon.ExtractAssociatedIcon(Application.ExecutablePath);
        BackColor=Color.FromArgb(24,21,37); ForeColor=Color.White; Font=new Font("Segoe UI",10);
        Controls.Add(new Label { Text="LV VPN", Font=new Font("Segoe UI",24), Bounds=new Rectangle(24,16,408,54) });
        state.SetBounds(27,80,408,53); state.Text="Установить последнюю версию для Windows из GitHub Releases."; Controls.Add(state);
        progress.SetBounds(28,143,408,8); Controls.Add(progress);
        action.SetBounds(28,174,408,42); action.Text="Установить"; action.BackColor=Purple;
        action.ForeColor=Color.White; action.FlatStyle=FlatStyle.Flat; action.FlatAppearance.BorderSize=0;
        Controls.Add(action); action.Click+=async(s,e)=>{if(installed!=null){Process.Start(installed);Close();}else await Install();};
        FormClosing+=(s,e)=>{if(working)e.Cancel=true;};
        if(update)Shown+=async(s,e)=>await Install();
    }
    static string Hash(Stream f){
        using(var sha=SHA256.Create())
            return "sha256:"+BitConverter.ToString(sha.ComputeHash(f)).Replace("-","").ToLowerInvariant();
    }
    static string InstallFiles(string archive,string baseDir,string version,string digest,long size){
        string target=Path.Combine(baseDir,version);
        Directory.CreateDirectory(baseDir);
        string stage=Path.Combine(baseDir,"stage-"+Guid.NewGuid().ToString("N"));
        Directory.CreateDirectory(stage);
        try{
            using(var source=new FileStream(archive,FileMode.Open,FileAccess.Read,FileShare.Read)){
                if(source.Length!=size||Hash(source)!=digest)throw new InvalidDataException("Файл не прошёл проверку SHA-256.");
                source.Position=0;
                using(var zip=new ZipArchive(source,ZipArchiveMode.Read)){
                foreach(var item in zip.Entries){
                    if(!item.FullName.StartsWith("LV-VPN/",StringComparison.Ordinal))throw new InvalidDataException();
                    string name=item.FullName.Substring(7);
                    if(name.Length==0)continue;
                    if(name.IndexOfAny(new char[]{':','\\'})>=0 || name.Split('/').Any(p=>p==".."||p=="."))throw new InvalidDataException();
                    string file=Path.GetFullPath(Path.Combine(stage,name));
                    if(!file.StartsWith(stage+Path.DirectorySeparatorChar,StringComparison.OrdinalIgnoreCase))throw new InvalidDataException();
                    if(item.Name.Length==0){Directory.CreateDirectory(file);continue;}
                    Directory.CreateDirectory(Path.GetDirectoryName(file));item.ExtractToFile(file);
                }
                }
            }
            foreach(var f in new[]{"LV-VPN.exe","core/xray.exe","core/wintun.dll"})
                if(!File.Exists(Path.Combine(stage,f)))throw new InvalidDataException();
            if(!Directory.Exists(target))Directory.Move(stage,target);
            return Path.Combine(target,"LV-VPN.exe");
        }finally{if(Directory.Exists(stage))Directory.Delete(stage,true);}
    }
    async Task Install(){
        if(working)return;
        working=true;action.Enabled=false;state.Text="Проверяем релиз на GitHub…";
        string tmp=Path.GetTempFileName();
        try{
            ServicePointManager.SecurityProtocol=SecurityProtocolType.Tls12;
            using(var web=new WebClient()){
                web.Headers["User-Agent"]="LV-VPN-Setup";
                var rel=new JavaScriptSerializer().Deserialize<Release>(await web.DownloadStringTaskAsync(new Uri(Api)));
                var m=Regex.Match(rel.tag_name,@"^windows-v(\d+\.\d+\.\d+)$");
                if(!m.Success)throw new InvalidDataException("Релиз Windows не найден.");
                string v=m.Groups[1].Value, name="LV-VPN-Windows-x64-"+v+".zip";
                var a=rel.assets.Single(x=>x.name==name);
                if(a.browser_download_url!="https://github.com/Zerg20212/LV-VPN/releases/download/"+rel.tag_name+"/"+name
                    || a.digest==null || !Regex.IsMatch(a.digest,"^sha256:[a-f0-9]{64}$"))throw new InvalidDataException();
                state.Text="Загружаем LV VPN "+v+"…";
                web.DownloadProgressChanged+=(s,e)=>progress.Value=Math.Min(100,Math.Max(0,e.ProgressPercentage));
                await web.DownloadFileTaskAsync(new Uri(a.browser_download_url),tmp);
                state.Text="Проверяем и устанавливаем…";
                string path=await Task.Run(()=>{
                    return InstallFiles(tmp,Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles),"LV VPN"),v,a.digest,a.size);
                });
                dynamic shell=Activator.CreateInstance(Type.GetTypeFromProgID("WScript.Shell"));
                dynamic link=shell.CreateShortcut(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.CommonPrograms),"LV VPN.lnk"));
                link.TargetPath=path;link.WorkingDirectory=Path.GetDirectoryName(path);link.Save();
                installed=path;state.Text="LV VPN "+v+" установлен. Ярлык добавлен в меню Пуск.";action.Text="Открыть LV VPN";
                if(resumeClient){Process.Start(installed);BeginInvoke((Action)Close);}
            }
        }catch(Exception e){state.Text="Установка не завершена. "+e.Message;action.Text="Попробовать снова";}
        finally{File.Delete(tmp);working=false;action.Enabled=true;}
    }
    [STAThread] static void Main(string[] args){
        Application.EnableVisualStyles();Application.SetCompatibleTextRenderingDefault(false);
        Application.Run(new Setup(args.Contains("--update")));
    }
}
