package io.lungevisuals.lvvpn;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;
import java.io.*;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

final class Updates {
    static final String APP="io.lungevisuals.lvvpn";
    private static final String REPO="Zerg20212/LV-VPN";
    private final MainActivity activity;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private boolean working,waitingPermission;
    private File ready;
    Updates(MainActivity activity){this.activity=activity;}
    void close(){io.shutdownNow();}
    boolean installer(){return !APP.equals(activity.getPackageName());}
    private boolean alive(){return !activity.isFinishing()&&!activity.isDestroyed();}
    private HttpsURLConnection open(String address)throws IOException{
        HttpsURLConnection c=(HttpsURLConnection)new URL(address).openConnection();
        c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setRequestProperty("User-Agent","LV-VPN-Android");
        return c;
    }
    static String hex(byte[] bytes){
        StringBuilder h=new StringBuilder();
        for(byte b:bytes)h.append(Character.forDigit((b>>>4)&15,16)).append(Character.forDigit(b&15,16));
        return h.toString();
    }
    private static void copy(InputStream in,OutputStream out,long limit,MessageDigest hash)throws IOException{
        byte[] buf=new byte[16384];long total=0;int n;
        while((n=in.read(buf))!=-1){
            total+=n;if(total>limit||Thread.currentThread().isInterrupted())throw new IOException();
            out.write(buf,0,n);if(hash!=null)hash.update(buf,0,n);
        }
    }
    private static int compare(String a,String b){
        String[] x=a.split("[.]"),y=b.split("[.]");
        for(int i=0;i<3;i++){int c=Integer.compare(Integer.parseInt(x[i]),Integer.parseInt(y[i]));if(c!=0)return c;}
        return 0;
    }
    void check(boolean manual){
        if(working)return;working=true;
        if(manual)activity.updateStatus("Проверяем GitHub…");
        io.execute(()->{
            try{
                String current="0.0.0";
                try{current=activity.getPackageManager().getPackageInfo(APP,0).versionName;}catch(PackageManager.NameNotFoundException ignored){}
                String best=current;JSONObject asset=null;
                HttpsURLConnection c=open("https://api.github.com/repos/"+REPO+"/releases?per_page=100");
                try(InputStream in=c.getInputStream();ByteArrayOutputStream buf=new ByteArrayOutputStream()){
                    copy(in,buf,4*1024*1024,null);
                    JSONArray releases=new JSONArray(buf.toString("UTF-8"));
                    for(int i=0;i<releases.length();i++){
                        JSONObject r=releases.getJSONObject(i);String tag=r.optString("tag_name");
                        if(r.optBoolean("draft")||!tag.matches("android-v[0-9]{1,6}[.][0-9]{1,6}[.][0-9]{1,6}"))continue;
                        String v=tag.substring(9);if(compare(v,best)<=0)continue;
                        String name="LV-VPN-Android-"+v+".apk";
                        JSONArray list=r.getJSONArray("assets");
                        for(int j=0;j<list.length();j++){
                            JSONObject a=list.getJSONObject(j);
                            if(name.equals(a.optString("name"))&&("https://github.com/"+REPO+"/releases/download/"+tag+"/"+name).equals(a.optString("browser_download_url"))
                                &&a.optString("digest").matches("sha256:[0-9a-f]{64}")){best=v;asset=a;break;}
                        }
                    }
                }finally{c.disconnect();}
                final String version=best;final JSONObject found=asset;
                activity.runOnUiThread(()->{
                    working=false;if(!alive())return;
                    if(found==null){if(manual)activity.updateStatus("Установлена актуальная версия");return;}
                    if(!manual&&!activity.getPreferences(0).getBoolean("updates",true))return;
                    activity.updateStatus("Доступна версия "+version);
                    if(!manual){download(found,version);return;}
                    new AlertDialog.Builder(activity).setTitle("LV VPN "+version)
                        .setMessage("Скачать APK из GitHub и открыть установку?")
                        .setNegativeButton("Позже",null).setPositiveButton("Установить",(d,w)->download(found,version)).show();
                });
            }catch(Exception e){failed(manual);}
        });
    }
    private void failed(boolean show){
        activity.runOnUiThread(()->{working=false;if(alive()&&show)activity.updateStatus("Не удалось проверить или установить обновление. Повторите попытку.");});
    }
    private void download(JSONObject asset,String version){
        if(working)return;working=true;activity.updateStatus("Скачиваем и проверяем APK…");
        io.execute(()->{
            File file=null;
            try{
                file=File.createTempFile("lv-update-",".apk",activity.getCacheDir());
                MessageDigest hash=MessageDigest.getInstance("SHA-256");
                HttpsURLConnection c=open(asset.getString("browser_download_url"));
                try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(file)){
                    copy(in,out,Math.min(asset.getLong("size"),128L*1024*1024),hash);
                }finally{c.disconnect();}
                if(file.length()!=asset.getLong("size")||!asset.getString("digest").equals("sha256:"+hex(hash.digest())))throw new IOException();
                PackageManager pm=activity.getPackageManager();
                PackageInfo apk=pm.getPackageArchiveInfo(file.getPath(),PackageManager.GET_SIGNATURES);
                PackageInfo self=pm.getPackageInfo(activity.getPackageName(),PackageManager.GET_SIGNATURES);
                if(apk==null||!APP.equals(apk.packageName)||!version.equals(apk.versionName)||apk.signatures==null||!Arrays.equals(apk.signatures,self.signatures))throw new IOException();
                final File verified=file;
                activity.runOnUiThread(()->{working=false;if(!alive()){verified.delete();return;}ready=verified;install();});
            }catch(Exception e){if(file!=null)file.delete();failed(true);}
        });
    }
    void permissionResult(){
        if(waitingPermission){waitingPermission=false;if(Build.VERSION.SDK_INT<26||activity.getPackageManager().canRequestPackageInstalls())install();
            else activity.updateStatus("Установка отменена");}
    }
    private void install(){
        if(ready==null)return;
        if(Build.VERSION.SDK_INT>=26&&!activity.getPackageManager().canRequestPackageInstalls()){
            waitingPermission=true;
            activity.startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.getPackageName())),41);return;
        }
        File file=ready;ready=null;working=true;
        io.execute(()->{
            PackageInstaller pi=activity.getPackageManager().getPackageInstaller();int id=-1;
            try{
                PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                params.setAppPackageName(APP);id=pi.createSession(params);
                try(PackageInstaller.Session session=pi.openSession(id)){
                    try(InputStream in=new FileInputStream(file);OutputStream out=session.openWrite("base.apk",0,file.length())){
                        copy(in,out,file.length(),null);session.fsync(out);
                    }
                    Intent intent=new Intent(activity,Approval.class);
                    int flags=PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0);
                    session.commit(PendingIntent.getActivity(activity,id,intent,flags).getIntentSender());
                }
                activity.runOnUiThread(()->{working=false;if(alive())activity.updateStatus("Подтвердите установку в Android");});
            }catch(Exception e){if(id>=0)pi.abandonSession(id);failed(true);}
            finally{file.delete();}
        });
    }
}
