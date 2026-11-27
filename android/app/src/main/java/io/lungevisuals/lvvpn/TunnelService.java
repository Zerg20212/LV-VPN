package io.lungevisuals.lvvpn;

import android.app.*;
import android.content.Intent;
import android.net.Uri;
import android.net.VpnService;
import android.os.*;
import java.util.concurrent.*;
import libv2ray.*;

public final class TunnelService extends VpnService {
    static boolean active;
    static String status="Отключено";
    static Runnable changed;
    private static final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private volatile boolean closing;
    private CoreController core;
    private ParcelFileDescriptor tun;
    private ScheduledFuture<?> checks;
    private void state(String text){status=text;if(changed!=null)changed.run();}
    private Notification notification(){
        NotificationManager manager=getSystemService(NotificationManager.class);
        Notification.Builder b;
        if(Build.VERSION.SDK_INT>=26){
            manager.createNotificationChannel(new NotificationChannel("vpn","VPN",NotificationManager.IMPORTANCE_LOW));
            b=new Notification.Builder(this,"vpn");
        }else b=new Notification.Builder(this);
        int flags=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;
        return b.setContentTitle("LV VPN").setContentText("Управление VPN-туннелем").setOngoing(true)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),flags))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel,"Остановить",
                PendingIntent.getService(this,1,new Intent(this,TunnelService.class).setAction("stop"),flags)).build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent==null||"stop".equals(intent.getAction())){end("Отключено");return START_NOT_STICKY;}
        if(active||closing)return START_NOT_STICKY;
        startForeground(1,notification());active=true;state("Запускаем туннель…");
        final String link=intent.getStringExtra("node");
        worker.execute(()->{
            try{
                String cfg=TunnelConfig.build(Uri.parse(link));
                go.Seq.setContext(getApplicationContext());
                Libv2ray.initCoreEnv(getFilesDir().getAbsolutePath(),"");
                Builder b=new Builder().setSession("LV VPN").setMtu(1500)
                    .addAddress("172.29.254.2",30).addAddress("fd76:4c56::2",126)
                    .addRoute("0.0.0.0",0).addRoute("::",0)
                    .addDnsServer("1.1.1.1").addDnsServer("2606:4700:4700::1111");
                b.addDisallowedApplication(getPackageName());
                if(closing)return;
                tun=b.establish();if(tun==null)throw new IllegalStateException();
                core=Libv2ray.newCoreController(new CoreCallbackHandler(){
                    public long startup(){return 0;}
                    public long shutdown(){ui.post(()->end("Отключено"));return 0;}
                    public long onEmitStatus(long code,String msg){return 0;}
                });
                core.startLoop(cfg,tun.getFd());if(!core.getIsRunning())throw new IllegalStateException();
                ui.post(()->{if(!closing)state("Туннель запущен");});
                checks=worker.scheduleWithFixedDelay(()->{
                    if(closing||!getSharedPreferences("MainActivity",0).getBoolean("telegram",true))return;
                    long ms=-1;try{ms=core.measureDelay("https://api.telegram.org/");}catch(Exception ignored){}
                    final String report=ms<0?"Telegram не ответил":"Telegram · "+ms+" мс";
                    ui.post(()->{if(!closing&&getSharedPreferences("MainActivity",0).getBoolean("telegram",true))state("Туннель запущен · "+report);});
                },1,30,TimeUnit.SECONDS);
            }catch(Exception|LinkageError e){ui.post(()->end("Не удалось запустить туннель. Проверьте ключ и разрешение VPN."));}
        });
        return START_NOT_STICKY;
    }
    private void release(){
        if(checks!=null)checks.cancel(false);
        if(core!=null){try{core.stopLoop();}catch(Exception ignored){}core=null;}
        if(tun!=null){try{tun.close();}catch(Exception ignored){}tun=null;}
    }
    private void end(String message){
        if(closing)return;
        closing=true;state("Останавливаем туннель…");
        worker.execute(()->{release();ui.post(()->{active=false;state(message);stopForeground(true);stopSelf();});});
    }
    @Override public void onRevoke(){ui.post(()->end("Разрешение VPN отозвано"));}
    @Override public void onDestroy(){if(!closing){closing=true;active=false;state("Отключено");worker.execute(this::release);}super.onDestroy();}
}
