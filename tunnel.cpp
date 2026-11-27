#include "tunnel.h"
#include <QtNetwork>
#include <QtConcurrent>
#include <windows.h>
#include <limits>
#include <stdexcept>
static QString engine(){return QCoreApplication::applicationDirPath()+"/core/xray.exe";}
void interruptProcess(unsigned long pid){
    FreeConsole(); if(AttachConsole(pid)){SetConsoleCtrlHandler(nullptr,TRUE);GenerateConsoleCtrlEvent(CTRL_C_EVENT,0);FreeConsole();}
}
Obj makeConfig(const Node &node,int port,bool tun){
    Arr in{Obj{{"listen","127.0.0.1"},{"port",port},{"protocol","http"},{"settings",Obj{}}}};
    if(tun)in.append(Obj{{"protocol","tun"},{"settings",Obj{{"name","LV VPN"},{"gateway",Arr{"172.29.254.1/30","fd76:4c56::1/126"}},{"dns",Arr{"1.1.1.1"}},{"autoSystemRoutingTable",Arr{"0.0.0.0/0","::/0"}},{"autoOutboundsInterface","auto"},{"autoSystemWfpBlockLeak",Arr{"dns","misconfigtun"}}}}});
    if(tun){auto t=in[1].toObject();auto settings=t["settings"].toObject();
        settings["dns"]=Arr{QSettings().value("interface/dns",0).toInt()==1?"9.9.9.9":"1.1.1.1"};
        t["settings"]=settings;in[1]=t;}
    QSettings prefs;Obj proxy=node.outbound,stream=proxy["streamSettings"].toObject(),sock=stream["sockopt"].toObject();
    int ip=prefs.value("interface/ip").toInt();
    if(ip)sock["domainStrategy"]=ip==1?"UseIPv4":"UseIPv6";
    Arr outs,rules;
    if(prefs.value("interface/fragment").toInt() && stream["security"]=="tls" && stream["network"]!="hysteria"){
        sock["dialerProxy"]="fragment";
        outs.append(Obj{{"tag","fragment"},{"protocol","freedom"},{"settings",Obj{{"fragment",Obj{{"packets","tlshello"},{"length","100-200"},{"interval","10-20"}}}}}});
    }
    if(!sock.isEmpty())stream["sockopt"]=sock;
    proxy["streamSettings"]=stream;
    if(prefs.value("interface/mux").toInt() && (proxy["protocol"]=="vmess"||proxy["protocol"]=="vless")
       && !QJsonDocument(proxy["settings"].toObject()).toJson().contains("xtls-rprx-vision"))
        proxy["mux"]=Obj{{"enabled",true},{"concurrency",8}};
    outs.prepend(proxy);
    if(tun){
        auto t=in[1].toObject();t["tag"]="vpn";
        for(QString key:{"domains","apps"}){
            QStringList values=prefs.value("interface/"+key).toString().split('\n',Qt::SkipEmptyParts);
            if(values.isEmpty())continue;
            Obj r{{"inboundTag",Arr{"vpn"}},{"outboundTag","direct"}};
            if(key=="domains"){for(auto &v:values)v="domain:"+v;t["sniffing"]=Obj{{"enabled",true},{"destOverride",Arr{"http","tls","quic"}},{"routeOnly",true}};}
            r[key=="domains"?"domain":"process"]=Arr::fromStringList(values);rules<<r;
        }
        in[1]=t;
    }
    Obj cfg{{"log",Obj{{"loglevel","none"}}},{"inbounds",in},{"outbounds",outs}};
    if(!rules.isEmpty()){outs<<Obj{{"tag","direct"},{"protocol","freedom"}};cfg["outbounds"]=outs;cfg["routing"]=Obj{{"rules",rules}};}
    return cfg;
}
class Core {
    QTemporaryDir dir;
    QProcess proc;
    HANDLE job=nullptr;
    bool tun=false;
public:
    int port=0;
    bool start(const Node &n,bool system,std::atomic_bool &stop){
        tun=system;
        QTcpServer socket; if(!dir.isValid()||!socket.listen(QHostAddress::LocalHost)) return false;
        port=socket.serverPort();QString path=dir.filePath("node.json");QFile f(path);
        if(!f.open(QIODevice::WriteOnly)||f.write(QJsonDocument(makeConfig(n,port,tun)).toJson())<0)return false;
        f.close(); socket.close();
        proc.setStandardOutputFile(QProcess::nullDevice());proc.setStandardErrorFile(QProcess::nullDevice());
        proc.setCreateProcessArgumentsModifier([system](QProcess::CreateProcessArguments *p){
            p->flags&=~(CREATE_NO_WINDOW|DETACHED_PROCESS);
            p->flags|=system?CREATE_NEW_CONSOLE:CREATE_NO_WINDOW;
            p->startupInfo->dwFlags|=STARTF_USESHOWWINDOW;p->startupInfo->wShowWindow=SW_HIDE;
        });
        proc.start(engine(),{"run","-c",path});
        if(!proc.waitForStarted(4000))return false;
        job=CreateJobObjectW(nullptr,nullptr);
        JOBOBJECT_EXTENDED_LIMIT_INFORMATION limits{};
        limits.BasicLimitInformation.LimitFlags=JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE;
        HANDLE h=OpenProcess(PROCESS_SET_QUOTA|PROCESS_TERMINATE,FALSE,DWORD(proc.processId()));
        bool guarded=h && job && SetInformationJobObject(job,JobObjectExtendedLimitInformation,&limits,sizeof(limits)) && AssignProcessToJobObject(job,h);
        if(h)CloseHandle(h);
        if(!guarded)return false;
        for(int i=0;i<(system?180:50)&&!stop;++i){
            QTcpSocket test;test.connectToHost(QHostAddress::LocalHost,port);
            if(test.waitForConnected(100))return true;
            if(proc.waitForFinished(80))break;
        }
        return false;
    }
    bool exited(){return proc.waitForFinished(1);}
    ~Core(){
        if(proc.state()!=QProcess::NotRunning){
            if(tun){QProcess::execute(QCoreApplication::applicationFilePath(),{"--interrupt",QString::number(proc.processId())});proc.waitForFinished(3500);}
            if(proc.state()!=QProcess::NotRunning){proc.kill();proc.waitForFinished(3000);}
        }
        if(job)CloseHandle(job);
    }
};
static bool telegramEnabled(){return QSettings().value("interface/telegram",1).toBool();}

static int probe(int port,int method,std::atomic_bool &stop,const QUrl &target={}){
    if(method&&!telegramEnabled())return -1;
    QNetworkAccessManager manager;manager.setProxy(QNetworkProxy(QNetworkProxy::HttpProxy,"127.0.0.1",port));
    QNetworkRequest req{target.isEmpty()?QUrl(method?"https://api.telegram.org/":"https://cp.cloudflare.com/generate_204"):target};
    req.setAttribute(QNetworkRequest::RedirectPolicyAttribute,QNetworkRequest::ManualRedirectPolicy);
    QElapsedTimer elapsed; elapsed.start();
    auto reply=method==2?manager.head(req):manager.get(req);
    QEventLoop loop;QTimer timer;
    QObject::connect(&timer,&QTimer::timeout,&loop,[&]{if(stop||(method&&!telegramEnabled())||elapsed.elapsed()>6500)reply->abort();});
    QObject::connect(reply,&QNetworkReply::finished,&loop,&QEventLoop::quit);
    timer.start(80); if(!reply->isFinished())loop.exec();
    int code=reply->attribute(QNetworkRequest::HttpStatusCodeAttribute).toInt();
    return (method?(code==200||code==404||(code>=301&&code<=308)):code==204)?int(elapsed.elapsed()):-1;
}
Ranking measureServers(const QList<Node>& nodes,std::atomic_bool &stop,Delay measured,const QUrl &target){
    QSettings prefs;
    const int method=prefs.value("interface/pingMethod",0).toInt();
    QThreadPool pool;
    pool.setMaxThreadCount(prefs.value("interface/parallel",1).toInt()==1?6:2);
    QList<QFuture<QPair<int,int>>> pending;
    for(int i=0;i<nodes.size();++i){
        pending<<QtConcurrent::run(&pool,[&,i]{
            if(stop)return qMakePair(-1,i);
            Core core;
            const int ms=core.start(nodes[i],false,stop)?probe(core.port,telegramEnabled()?method:0,stop,target):-1;
            if(!stop)measured(i,ms);
            return qMakePair(ms,i);
        });
    }
    Ranking order;
    for(auto &task:pending){
        auto row=task.result();
        if(row.first>=0)order.append(row);
    }
    std::sort(order.begin(),order.end());
    return order;
}

static bool pauseFor(int milliseconds,std::atomic_bool &stop){
    QElapsedTimer elapsed;elapsed.start();
    while(!stop&&elapsed.elapsed()<milliseconds)QThread::msleep(100);
    return !stop;
}

void runTunnel(QList<Node> nodes,int selected,std::atomic_bool &stop,Status status,Delay measured){
    if(!QFileInfo::exists(engine())){status("Не найден core/xray.exe",false);return;}
    while(!stop){
        Ranking order;
        if(selected<0){
            status("Измеряем задержку серверов…",false);
            order=measureServers(nodes,stop,measured);
        }else order.append(qMakePair(-1,selected));
        for(auto [ms,i]:order){
            if(stop)return;
            status("Запуск туннеля · "+nodes[i].name,false);
            Core core;
            if(!core.start(nodes[i],true,stop))continue;
            QDeadlineTimer grace(60000);
            int health=-1;
            do{
                if(!telegramEnabled())break;
                health=probe(core.port,2,stop);
                if(!telegramEnabled()||health>=0||stop||core.exited()||grace.hasExpired())break;
                status("Ожидаем Telegram · "+nodes[i].name,false);
            }while(pauseFor(1500,stop)&&!grace.hasExpired());
            if(stop)return;
            if(core.exited()||(telegramEnabled()&&health<0))continue;
            int delay=ms>=0?ms:health;
            status(nodes[i].name+(delay>=0?QString("  ·  %1 мс").arg(delay):QString()),true);
            int failures=0;
            QElapsedTimer lastCheck;lastCheck.start();
            while(!stop&&!core.exited()){
                const int interval=QSettings().value("interface/interval",0).toInt()==0?30000:60000;
                if(!telegramEnabled()){failures=0;lastCheck.restart();}
                else if(lastCheck.elapsed()>=interval){
                    failures=probe(core.port,2,stop)<0?failures+1:0;
                    if(failures>=2&&telegramEnabled())break;
                    lastCheck.restart();
                }
                pauseFor(250,stop);
            }
            break;
        }
        if(stop)return;
        const QList<int> delays{0,10,15,30,60};
        int seconds=delays.value(QSettings().value("interface/retry",2).toInt(),15);
        if(!seconds){status("Нет соединения · переподключение выключено",false);return;}
        status(QString("Нет соединения · повтор через %1 с").arg(seconds),false);
        if(!pauseFor(1000*seconds,stop))return;
    }
}
