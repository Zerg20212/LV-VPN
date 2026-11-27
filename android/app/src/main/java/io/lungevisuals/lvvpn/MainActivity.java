package io.lungevisuals.lvvpn;

import android.app.Activity;
import android.os.Bundle;
import android.os.SystemClock;
import android.net.Uri;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;

public class MainActivity extends Activity {
    private static final int BG=0xff0d0c13, PANEL=0xff181525, BUTTON=0xff292433,
        ACCENT=0xff774eec, WHITE=0xffeae8f8, MUTED=0xffafa8c4;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final ArrayList<Uri> nodes=new ArrayList<>();
    private LinearLayout root,body;
    private int tab,selected;
    private boolean busy;
    private String feedback="",draft="";
    private EditText entry;
    private Updates updates;
    private final Map<String,Long> delays=new HashMap<>();
    private final android.os.Handler timer=new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean visible;
    private final Runnable scheduledPing=()->{if(visible&&!busy&&!nodes.isEmpty())measureAll(false);schedulePing();};
    private final Runnable scheduledUpdate=new Runnable(){public void run(){
        if(!visible||updates.installer())return;
        long now=System.currentTimeMillis(),last=getPreferences(0).getLong("lastUpdateCheck",0);
        if(getPreferences(0).getBoolean("updates",true)&&(now-last>=6*3600000L||now<last)){
            getPreferences(0).edit().putLong("lastUpdateCheck",now).apply();updates.check(false);
        }
        timer.postDelayed(this,6*3600000L);
    }};
    private void schedulePing(){
        timer.removeCallbacks(scheduledPing);
        int minutes=getPreferences(0).getInt("minutes",0);
        if(visible&&minutes>0&&!updates.installer())timer.postDelayed(scheduledPing,minutes*60000L);
    }
    @Override protected void onStart(){super.onStart();visible=true;TunnelService.changed=this::draw;draw();schedulePing();timer.postDelayed(scheduledUpdate,1200);}
    @Override protected void onStop(){visible=false;TunnelService.changed=null;timer.removeCallbacksAndMessages(null);super.onStop();}
    @Override protected void onActivityResult(int request,int result,android.content.Intent data){
        super.onActivityResult(request,result,data);if(request==41)updates.permissionResult();
        if(request==42){if(result==RESULT_OK)launchTunnel();else updateStatus("Запуск отменён");}
    }
    void updateStatus(String message){feedback=message;draw();}

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        updates=new Updates(this);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        String saved=getPreferences(0).getString("nodes","");
        if(!saved.isEmpty())nodes.addAll(parse(saved));
        selected=Math.max(0,Math.min(nodes.size()-1,getPreferences(0).getInt("selected",0)));
        if(state!=null){tab=state.getInt("tab");draft=state.getString("draft","");}
        draw();
    }
    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);state.putInt("tab",tab);
        state.putString("draft",entry==null?draft:entry.getText().toString());
    }
    @Override protected void onDestroy(){io.shutdownNow();updates.close();super.onDestroy();}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
    }
    private LinearLayout column(){LinearLayout c=new LinearLayout(this);c.setOrientation(1);return c;}
    private TextView label(LinearLayout parent,String text,int size,int color){
        TextView v=new TextView(this);v.setText(text);v.setTextSize(size+(getPreferences(0).getBoolean("large",false)?2:0));v.setTextColor(color);
        v.setPadding(0,dp(4),0,dp(6));parent.addView(v);return v;
    }
    private LinearLayout card(){
        LinearLayout c=column();c.setPadding(dp(18),dp(12),dp(18),dp(16));c.setBackground(shape(PANEL,22));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(14);body.addView(c,lp);return c;
    }
    private Button button(LinearLayout parent,String title,boolean primary, Runnable action){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextColor(WHITE);b.setTextSize(14);
        b.setBackground(shape(primary?ACCENT:BUTTON,12));b.setOnClickListener(v->action.run());
        LinearLayout.LayoutParams lp=parent.getOrientation()==LinearLayout.HORIZONTAL?
            new LinearLayout.LayoutParams(0,dp(48),1):new LinearLayout.LayoutParams(-1,dp(48));
        lp.setMargins(dp(2),dp(4),dp(2),dp(4));parent.addView(b,lp);return b;
    }
    private void draw(){
        if(entry!=null){draft=entry.getText().toString();entry=null;}
        root=column();root.setBackgroundColor(BG);root.setPadding(dp(16),dp(8),dp(16),dp(10));setContentView(root);
        LinearLayout brand=new LinearLayout(this);brand.setGravity(Gravity.CENTER_VERTICAL);
        brand.setPadding(dp(4),dp(6),0,dp(10));root.addView(brand);
        ImageView mark=new ImageView(this);mark.setImageResource(getApplicationInfo().icon);
        brand.addView(mark,new LinearLayout.LayoutParams(dp(30),dp(30)));
        TextView title=label(brand,"LV VPN",18,WHITE);title.setPadding(dp(10),0,0,0);
        title.setTypeface(Typeface.create("sans-serif-medium",0));
        ScrollView scroll=new ScrollView(this);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body=column();scroll.addView(body);
        if(updates.installer()){
            label(body,"Установка LV VPN",28,WHITE);LinearLayout c=card();
            label(c,"Скачать последнюю версию для Android из GitHub Releases",17,WHITE);
            button(c,"Проверить и установить",true,()->updates.check(true));
            if(!feedback.isEmpty())label(c,feedback,14,MUTED);return;
        }
        label(body,tab==0?"Подключение":tab==1?"Серверы":"Настройки",30,WHITE);
        if(tab==0){
            LinearLayout c=card();
            label(c,nodes.isEmpty()?"Добавьте сервер":name(nodes.get(selected)),23,WHITE);
            String state=TunnelService.status;
            if(!getPreferences(0).getBoolean("telegram",true))state=state.split(" · ",2)[0];
            label(c,state,14,MUTED);
            if(nodes.isEmpty())button(c,"Добавить сервер",true,()->{tab=1;draw();});
            else{
                button(c,TunnelService.active?"Остановить":"Запустить",true,this::toggleTunnel).setEnabled(TunnelService.active||!busy);
                button(c,busy?"Проверяем…":"Проверить TCP-пинг",false,this::ping).setEnabled(!busy);
                button(c,"Удалить сервер",false,()->deleteNodes(false)).setEnabled(!busy&&!TunnelService.active);
            }
        }else if(tab==1){
            LinearLayout c=card();label(c,"Импорт подписки",20,WHITE);
            entry=new EditText(this);entry.setSingleLine();entry.setTextSize(15);entry.setTextColor(WHITE);
            entry.setHintTextColor(MUTED);entry.setHint("HTTPS-ссылка или ключ сервера");entry.setText(draft);
            entry.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);c.addView(entry);
            label(c,"При загрузке HTTPS-подписки провайдер получает HWID для своего домена.",13,MUTED);
            button(c,busy?"Подождите…":"Загрузить",true,this::load).setEnabled(!busy&&!TunnelService.active);
            if(!nodes.isEmpty()){
                LinearLayout list=card();label(list,"Серверы · "+nodes.size(),18,WHITE);
                button(list,busy?"Замеряем…":"Пинг всех серверов",false,()->measureAll(false)).setEnabled(!busy);
                button(list,"Выбрать по пингу",false,()->measureAll(true)).setEnabled(!busy&&!TunnelService.active);
                button(list,"Удалить подписку",false,()->deleteNodes(true)).setEnabled(!busy&&!TunnelService.active);
                ArrayList<Integer> order=new ArrayList<>();for(int i=0;i<nodes.size();i++)order.add(i);
                int sort=getPreferences(0).getInt("sort",0);
                if(sort==1)Collections.sort(order,(a,b)->Long.compare(delay(nodes.get(a)),delay(nodes.get(b))));
                else if(sort>1){
                    java.text.Collator csort=java.text.Collator.getInstance(sort==2?new Locale("ru"):Locale.ENGLISH);
                    Collections.sort(order,(a,b)->csort.compare(name(nodes.get(a)),name(nodes.get(b))));
                }
                for(final int index:order){
                    Uri u=nodes.get(index);Long ms=delays.get(u.toString());
                    button(list,name(u)+(ms==null?"":ms<0?" · тайм-аут":" · "+ms+" мс"),selected==index,()->{
                        selected=index;getPreferences(0).edit().putInt("selected",index).apply();feedback="";tab=0;draw();
                    }).setEnabled(!busy&&!TunnelService.active);
                }
            }
        }else settings();
        if(!feedback.isEmpty())label(body,feedback,15,MUTED);
        LinearLayout nav=new LinearLayout(this);root.addView(nav);
        button(nav,"Главная",tab==0,()->{tab=0;draw();});
        button(nav,"Серверы",tab==1,()->{tab=1;draw();});
        button(nav,"Настройки",tab==2,()->{tab=2;draw();});
    }
    private void launchTunnel(){
        if(nodes.isEmpty()||TunnelService.active)return;
        android.content.Intent intent=new android.content.Intent(this,TunnelService.class).putExtra("node",nodes.get(selected).toString());
        if(android.os.Build.VERSION.SDK_INT>=26)startForegroundService(intent);else startService(intent);
    }
    private void toggleTunnel(){
        if(TunnelService.active){startService(new android.content.Intent(this,TunnelService.class).setAction("stop"));return;}
        android.content.Intent prompt=android.net.VpnService.prepare(this);
        if(prompt!=null)startActivityForResult(prompt,42);else launchTunnel();
    }
    private void deleteNodes(boolean all){
        if(nodes.isEmpty()||busy||TunnelService.active)return;
        new android.app.AlertDialog.Builder(this).setTitle(all?"Удалить подписку?":"Удалить сервер?")
            .setMessage(all?"Все серверы этой подписки будут удалены с телефона.":name(nodes.get(selected)))
            .setNegativeButton("Отмена",null).setPositiveButton("Удалить",(d,w)->{
                if(all){nodes.clear();delays.clear();}else delays.remove(nodes.remove(selected).toString());
                selected=Math.max(0,Math.min(selected,nodes.size()-1));
                StringBuilder saved=new StringBuilder();for(Uri node:nodes)saved.append(node).append('\n');
                getPreferences(0).edit().putString("nodes",saved.toString()).putInt("selected",selected).apply();
                feedback=all?"Подписка удалена":"Сервер удалён";draw();
            }).show();
    }
    private long delay(Uri u){Long ms=delays.get(u.toString());return ms==null||ms<0?Long.MAX_VALUE:ms;}
    private void toggle(LinearLayout panel,String key,String title,boolean fallback){
        Switch control=new Switch(this);control.setText(title);control.setTextColor(WHITE);control.setMinHeight(dp(50));
        control.setChecked(getPreferences(0).getBoolean(key,fallback));panel.addView(control);
        control.setOnCheckedChangeListener((v,on)->{getPreferences(0).edit().putBoolean(key,on).apply();draw();});
    }
    private void choice(LinearLayout panel,String key,String title,String[] labels,int[] values,int fallback){
        int i=0,current=getPreferences(0).getInt(key,fallback);
        while(i<values.length-1&&values[i]!=current)i++;
        final int active=i;
        button(panel,title+" · "+labels[i],false,()->new android.app.AlertDialog.Builder(this).setTitle(title)
            .setSingleChoiceItems(labels,active,(dlg,n)->{getPreferences(0).edit().putInt(key,values[n]).apply();
                if(key.equals("minutes"))schedulePing();dlg.dismiss();draw();}).setNegativeButton("Отмена",null).show());
    }
    private void settings(){
        LinearLayout ui=card();label(ui,"Интерфейс",20,WHITE);toggle(ui,"large","Крупный текст",false);
        LinearLayout p=card();label(p,"Серверы и пинг",20,WHITE);
        choice(p,"sort","Сортировка",new String[]{"Как в подписке","По пингу","А–Я","A–Z"},new int[]{0,1,2,3},0);
        choice(p,"parallel","Параллельные замеры",new String[]{"2","6"},new int[]{2,6},2);
        choice(p,"minutes","Повторный замер",new String[]{"Выкл.","10 мин","15 мин","30 мин"},new int[]{0,10,15,30},0);
        label(p,"TCP-пинг измеряется, пока приложение открыто.",14,MUTED);
        toggle(p,"telegram","Проверять Telegram через VPN",true);
        LinearLayout version=card();label(version,"Обновления",20,WHITE);
        toggle(version,"updates","Проверять обновления автоматически",true);
        button(version,"Проверить GitHub",false,()->updates.check(true));
    }
    private static String name(Uri u){
        String title=u.getFragment();return title==null||title.trim().isEmpty()?u.getHost():title;
    }
    private static List<Uri> parse(String raw){
        if(!raw.contains("://")){
            try{raw=new String(Base64.decode(raw.trim(),Base64.DEFAULT),StandardCharsets.UTF_8);}
            catch(IllegalArgumentException e){return Collections.emptyList();}
        }
        List<Uri> result=new ArrayList<>();
        for(String line:raw.split("[\\r\\n]+")){
            Uri u=Uri.parse(line.trim());String scheme=u.getScheme();
            if(("vless".equals(scheme)||"trojan".equals(scheme))&&u.getHost()!=null&&u.getPort()>0&&u.getPort()<=65535)result.add(u);
        }
        return result;
    }
    private String download(String address)throws Exception{
        HttpsURLConnection conn=(HttpsURLConnection)new URL(address).openConnection();
        conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(8000);conn.setReadTimeout(10000);
        try{
            {
                String id=android.provider.Settings.Secure.getString(getContentResolver(),android.provider.Settings.Secure.ANDROID_ID);
                if(id==null||id.isEmpty()){
                    id=getPreferences(0).getString("installationId","");
                    if(id.isEmpty()){id=UUID.randomUUID().toString();if(!getPreferences(0).edit().putString("installationId",id).commit())throw new IOException();}
                }
                String domain=conn.getURL().getHost().toLowerCase(Locale.ROOT);
                String scoped="LV-VPN:"+domain+":"+id;
                conn.setRequestProperty("x-hwid",Updates.hex(java.security.MessageDigest.getInstance("SHA-256").digest(scoped.getBytes(StandardCharsets.UTF_8))));
                conn.setRequestProperty("x-device-model",android.os.Build.MODEL);conn.setRequestProperty("x-device-os","Android");conn.setRequestProperty("x-ver-os",android.os.Build.VERSION.RELEASE);
            }
            if(conn.getResponseCode()!=200)throw new IOException();
            try(InputStream in=conn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[8192];int count;
                while((count=in.read(buf))!=-1){if(out.size()+count>2*1024*1024)throw new IOException();out.write(buf,0,count);}
                return out.toString("UTF-8");
            }
        }finally{conn.disconnect();}
    }
    private void finishTask(Runnable update){
        runOnUiThread(()->{if(isDestroyed()||isFinishing())return;busy=false;update.run();draw();});
    }
    private void load(){
        String input=entry.getText().toString().trim();if(input.isEmpty())return;
        busy=true;feedback="";draw();
        io.execute(()->{
            try{
                List<Uri> result=parse(input.startsWith("https://")?download(input):input);
                if(result.isEmpty()){finishTask(()->feedback="В списке нет ключей VLESS или Trojan");return;}
                finishTask(()->{
                    nodes.clear();nodes.addAll(result);delays.clear();selected=0;StringBuilder s=new StringBuilder();
                    for(Uri u:nodes)s.append(u).append('\n');
                    getPreferences(0).edit().putString("nodes",s.toString()).putInt("selected",0).apply();
                    draft="";if(entry!=null)entry.setText("");feedback="Загружено серверов: "+nodes.size();
                });
            }catch(Exception e){finishTask(()->feedback="Не удалось загрузить подписку. Проверьте ссылку и сеть.");}
        });
    }
    private long measure(Uri u){
        try(Socket socket=new Socket()){
            long start=SystemClock.elapsedRealtime();socket.connect(new InetSocketAddress(u.getHost(),u.getPort()),5000);
            return SystemClock.elapsedRealtime()-start;
        }catch(Exception e){return -1;}
    }
    private void measureAll(boolean choose){
        if(busy||nodes.isEmpty())return;
        busy=true;feedback="Измеряем TCP-пинг…";draw();
        ArrayList<Uri> snapshot=new ArrayList<>(nodes);
        int threads=getPreferences(0).getInt("parallel",2);
        io.execute(()->{
            ExecutorService pool=Executors.newFixedThreadPool(threads);
            java.util.Map<String,Long> result=new HashMap<>();
            try{
                List<Callable<Long>> jobs=new ArrayList<>();for(Uri u:snapshot)jobs.add(()->measure(u));
                List<Future<Long>> done=pool.invokeAll(jobs);
                for(int i=0;i<done.size();i++)result.put(snapshot.get(i).toString(),done.get(i).get());
                finishTask(()->{
                    delays.putAll(result);int fastest=-1;long best=Long.MAX_VALUE;
                    for(int i=0;i<nodes.size();i++)if(delay(nodes.get(i))<best){fastest=i;best=delay(nodes.get(i));}
                    feedback=fastest<0?"Серверы не ответили":"Минимальный пинг · "+best+" мс";
                    if(choose&&fastest>=0){selected=fastest;getPreferences(0).edit().putInt("selected",selected).apply();tab=0;}
                });
            }catch(Exception e){finishTask(()->feedback="Замер прерван");}finally{pool.shutdownNow();}
        });
    }
    private void ping(){
        Uri u=nodes.get(selected);busy=true;feedback="";draw();
        io.execute(()->{
            long ms=measure(u);
            finishTask(()->{delays.put(u.toString(),ms);feedback=ms<0?"Сервер не ответил":"TCP-пинг · "+ms+" мс";});
        });
    }
}
