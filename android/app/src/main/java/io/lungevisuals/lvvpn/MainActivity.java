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

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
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
    @Override protected void onDestroy(){io.shutdownNow();super.onDestroy();}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
    }
    private LinearLayout column(){LinearLayout c=new LinearLayout(this);c.setOrientation(1);return c;}
    private TextView label(LinearLayout parent,String text,int size,int color){
        TextView v=new TextView(this);v.setText(text);v.setTextSize(size);v.setTextColor(color);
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
        label(body,tab==0?"Подключение":"Серверы",30,WHITE);
        if(tab==0){
            LinearLayout c=card();
            label(c,nodes.isEmpty()?"Добавьте сервер":name(nodes.get(selected)),23,WHITE);
            label(c,"Предварительная версия · VPN-туннель в разработке",14,MUTED);
            if(nodes.isEmpty())button(c,"Добавить сервер",true,()->{tab=1;draw();});
            else button(c,busy?"Проверяем…":"Проверить TCP-пинг",true,this::ping).setEnabled(!busy);
        }else{
            LinearLayout c=card();label(c,"Импорт подписки",20,WHITE);
            entry=new EditText(this);entry.setSingleLine();entry.setTextSize(15);entry.setTextColor(WHITE);
            entry.setHintTextColor(MUTED);entry.setHint("HTTPS-ссылка или ключ сервера");entry.setText(draft);
            entry.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);c.addView(entry);
            button(c,busy?"Подождите…":"Загрузить",true,this::load).setEnabled(!busy);
            if(!nodes.isEmpty()){
                LinearLayout list=card();label(list,"Серверы · "+nodes.size(),18,WHITE);
                for(int i=0;i<nodes.size();i++){final int index=i;
                    button(list,name(nodes.get(i)),selected==i,()->{
                        selected=index;getPreferences(0).edit().putInt("selected",index).apply();feedback="";tab=0;draw();
                    }).setEnabled(!busy);
                }
            }
        }
        if(!feedback.isEmpty())label(body,feedback,15,MUTED);
        LinearLayout nav=new LinearLayout(this);root.addView(nav);
        button(nav,"Подключение",tab==0,()->{tab=0;draw();});
        button(nav,"Серверы",tab==1,()->{tab=1;draw();});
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
    private String download(String address)throws IOException{
        HttpsURLConnection conn=(HttpsURLConnection)new URL(address).openConnection();
        conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(8000);conn.setReadTimeout(10000);
        try{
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
                    nodes.clear();nodes.addAll(result);selected=0;StringBuilder s=new StringBuilder();
                    for(Uri u:nodes)s.append(u).append('\n');
                    getPreferences(0).edit().putString("nodes",s.toString()).putInt("selected",0).apply();
                    draft="";if(entry!=null)entry.setText("");feedback="Загружено серверов: "+nodes.size();
                });
            }catch(Exception e){finishTask(()->feedback="Не удалось загрузить подписку. Проверьте ссылку и сеть.");}
        });
    }
    private void ping(){
        Uri u=nodes.get(selected);busy=true;feedback="";draw();
        io.execute(()->{
            try(Socket socket=new Socket()){
                long start=SystemClock.elapsedRealtime();socket.connect(new InetSocketAddress(u.getHost(),u.getPort()),5000);
                long ms=SystemClock.elapsedRealtime()-start;finishTask(()->feedback="TCP-пинг · "+ms+" мс");
            }catch(Exception e){finishTask(()->feedback="Сервер не ответил");}
        });
    }
}
