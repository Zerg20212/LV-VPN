#pragma once
#include "tunnel.h"
#include <QtNetwork>
#include <QtConcurrent>
class Controller:public QObject {
    Q_OBJECT
    Q_PROPERTY(QString message READ message NOTIFY changed)
    Q_PROPERTY(bool busy READ busy NOTIFY changed)
    Q_PROPERTY(bool loading READ loading NOTIFY changed)
    Q_PROPERTY(bool online READ online NOTIFY changed)
    Q_PROPERTY(QVariantList servers READ servers NOTIFY changed)
    Q_PROPERTY(QStringList groups READ groups NOTIFY changed)
    Q_PROPERTY(int group READ group NOTIFY changed)
    Q_PROPERTY(QStringList events READ events NOTIFY changed)
    Q_PROPERTY(bool measuring READ measuring NOTIFY changed)
    QTimer periodic;
    Q_PROPERTY(QString updateInfo READ updateMessage NOTIFY updateChanged)
    QString updateInfo;
    bool checkingUpdate=false;
    QFutureWatcher<void> pingWorker;
    std::atomic_bool cancelPing{false};
    bool scanning=false;
    int generation=0;
    QStringList history;
    QString logPath()const{return QFileInfo(file()).absolutePath()+"/events.log";}
    void record(QString message){
        history.prepend(QDateTime::currentDateTime().toString("dd.MM  HH:mm:ss")+"    "+message);
        while(history.size()>200)history.removeLast();
        QDir().mkpath(QFileInfo(file()).absolutePath());
        QSaveFile f(logPath());if(f.open(QIODevice::WriteOnly)){f.write(history.join('\n').toUtf8());f.commit();}
    }
    QNetworkAccessManager net;
    Arr library;QList<Node> nodes;QHash<int,int> latency;
    int idx=-1;bool running=false,fetching=false,connected=false;
    QString info="Добавьте подписку или выберите сервер";
    QFutureWatcher<void> worker;std::atomic_bool stop{false};
    QString file() const {return QStandardPaths::writableLocation(QStandardPaths::AppLocalDataLocation)+"/subscriptions.json";}
    void save(){QDir().mkpath(QFileInfo(file()).absolutePath());QSaveFile f(file());if(!f.open(QIODevice::WriteOnly)||f.write(QJsonDocument(library).toJson())<0||!f.commit())info="Не удалось сохранить подписки";}
    void select(int i){
        idx=i;++generation;nodes.clear();latency.clear();schedulePing();
        if(i>=0)nodes=parseProfiles(QByteArray::fromBase64(library.at(i).toObject()["data"].toString().toLatin1()));
    }
    void store(QString source,QByteArray data,QString title,bool hwid){
        auto parsed=parseProfiles(data);
        if(parsed.isEmpty()){info="В подписке нет поддерживаемых серверов";emit changed();return;}
        for(const auto &n:parsed)if(n.name.contains("лимит устройств",Qt::CaseInsensitive)||n.name.contains("включите поддержку HWID",Qt::CaseInsensitive)){
            info=n.name;emit changed();return;
        }
        for(auto line:data.split('\n'))if(line.toLower().startsWith("#profile-title:"))title=QString::fromUtf8(line.mid(15)).trimmed();
        if(title.startsWith("base64:"))title=QString::fromUtf8(QByteArray::fromBase64(title.mid(7).toLatin1()));
        if(title.isEmpty())title=parsed.first().name;
        Obj entry{{"source",source},{"data",QString::fromLatin1(data.toBase64())},{"name",title},{"hwid",hwid}};
        int i=0;while(i<library.size()&&library.at(i).toObject()["source"]!=source)++i;
        if(i==library.size())library.append(entry);else library[i]=entry;
        select(i);info=QString("Загружено серверов: %1").arg(nodes.size());save();emit changed();
    }
    void schedulePing(){
        periodic.stop();
        const QList<int> minutes{0,10,15,30};
        int interval=minutes.value(option("remeasure",0));
        if(interval && idx>=0 && !fetching && !scanning && (!running||connected))
            periodic.start(interval*60000);
    }
    Delay results(int version){
        return [this,version](int i,int ms){
            QMetaObject::invokeMethod(this,[this,version,i,ms]{
                if(version!=generation)return;
                latency[i]=ms;emit changed();
            });
        };
    }
public:
    QString updateMessage()const{return updateInfo;}
    Q_INVOKABLE void checkUpdate(bool manual){
        if(checkingUpdate)return;
        checkingUpdate=true;
        if(manual){updateInfo="Проверяем GitHub…";emit updateChanged();}
        QNetworkRequest request(QUrl("https://api.github.com/repos/Zerg20212/LV-VPN/releases/latest"));
        request.setRawHeader("User-Agent","LV-VPN");request.setTransferTimeout(15000);
        auto reply=net.get(request);
        connect(reply,&QNetworkReply::finished,this,[this,reply,manual]{
            checkingUpdate=false;
            auto tag=QJsonDocument::fromJson(reply->readAll()).object()["tag_name"].toString();
            auto match=QRegularExpression("^windows-v([0-9]+[.][0-9]+[.][0-9]+)$").match(tag);
            bool valid=reply->error()==QNetworkReply::NoError&&match.hasMatch();
            reply->deleteLater();
            if(!manual&&!option("updates",1))return;
            if(valid&&QVersionNumber::fromString(match.captured(1))>QVersionNumber(1,0,6)){
                updateInfo="Доступна версия "+match.captured(1);
                if(!manual&&!running&&!loading())installUpdate();else emit updateAvailable();
            }else if(manual)updateInfo=valid?"Установлена актуальная версия":"GitHub недоступен";
            emit updateChanged();
        });
    }
    Q_INVOKABLE void installUpdate(){
        if(QProcess::startDetached(QCoreApplication::applicationDirPath()+"/LV-VPN-Setup.exe",{"--update"}))QCoreApplication::quit();
        else{updateInfo="Не удалось открыть установщик";emit updateChanged();}
    }
    Controller(){
        QFile log(logPath());if(log.open(QIODevice::ReadOnly))history=QString::fromUtf8(log.read(65536)).split('\n',Qt::SkipEmptyParts);
        record("Запуск клиента");
        QFile f(file());if(f.open(QIODevice::ReadOnly)){library=QJsonDocument::fromJson(f.readAll()).array();if(!library.isEmpty())select(0);}
        periodic.setSingleShot(true);
        connect(&periodic,&QTimer::timeout,this,&Controller::ping);
        connect(&pingWorker,&QFutureWatcher<void>::finished,this,[this]{
            scanning=false;
            if(!cancelPing){
                int ok=std::count_if(latency.cbegin(),latency.cend(),[](int ms){return ms>=0;});
                QString result=QString("Пинг завершён · доступно %1 из %2").arg(ok).arg(nodes.size());
                record(result);if(!running)info=result;
            }
            schedulePing();emit changed();
        });
        schedulePing();
        connect(&worker,&QFutureWatcher<void>::finished,this,[this]{running=connected=false;schedulePing();if(stop)info="Отключено";emit changed();});
    }
    ~Controller(){stop=true;cancelPing=true;worker.waitForFinished();pingWorker.waitForFinished();}
    QStringList events()const{return history;}
    Q_INVOKABLE int option(QString key,int fallback)const{return QSettings().value("interface/"+key,fallback).toInt();}
    Q_INVOKABLE void setOption(QString key,int value){QSettings().setValue("interface/"+key,value);if(key=="remeasure")schedulePing();emit changed();}
    Q_INVOKABLE void resetOptions(){QSettings().remove("interface");schedulePing();record("Настройки восстановлены");emit changed();}
    Q_INVOKABLE QString ruleText(QString key)const{return QSettings().value("interface/"+key).toString();}
    Q_INVOKABLE bool saveRules(QString key,QString value){
        if(key!="domains"&&key!="apps")return false;
        QStringList lines=value.split(QRegularExpression("[,;\\n]+"),Qt::SkipEmptyParts),clean;
        for(QString line:lines){line=line.trimmed();if(line.isEmpty())continue;
            if(key=="domains"&&!QRegularExpression("^[a-zA-Z0-9-]+(\\.[a-zA-Z0-9-]+)*$").match(line).hasMatch())return false;
            if(key=="apps"&&(!line.endsWith(".exe",Qt::CaseInsensitive)||line.contains('/')||line.contains('\\')))return false;
            clean<<line;
        }
        QSettings().setValue("interface/"+key,clean.join('\n'));record("Правила маршрутизации сохранены");emit changed();return true;
    }
    Q_INVOKABLE void clearEvents(){history.clear();record("Журнал очищен");emit changed();}
    QString message()const{return info;} bool busy()const{return running;}bool online()const{return connected;}
    bool measuring()const{return scanning;} bool loading()const{return fetching||scanning;}int group()const{return idx;}
    QStringList groups()const{QStringList list;for(auto g:library)list<<g.toObject()["name"].toString();return list;}
    QVariantList servers()const{
        QVariantList list;
        QList<int> order;
        for(int i=0;i<nodes.size();++i)order.append(i);
        int sort=option("sort",0);
        if(sort==1){
            auto key=[this](int i){int ms=latency.value(i,-1);return ms<0?std::numeric_limits<int>::max():ms;};
            std::stable_sort(order.begin(),order.end(),[&](int a,int b){return key(a)<key(b);});
        }else if(sort==2||sort==3){
            QCollator collation(QLocale(sort==2?QLocale::Russian:QLocale::English));
            collation.setCaseSensitivity(Qt::CaseInsensitive);
            collation.setNumericMode(true);
            std::stable_sort(order.begin(),order.end(),[&](int a,int b){
                return collation.compare(nodes[a].name,nodes[b].name)<0;
            });
        }
        for(int i:order){auto o=nodes[i].outbound;auto s=o["streamSettings"].toObject();
            QStringList desc{o["protocol"].toString().toUpper(),s["network"].toString("tcp").toUpper()};
            if(s["security"].toString("none")!="none")desc<<s["security"].toString().toUpper();
            list<<QVariantMap{{"nodeId",i},{"name",nodes[i].name},{"protocol",desc.join(" / ")},{"delay",!latency.contains(i)?"—":latency[i]<0?"Тайм-аут":QString::number(latency[i])+" мс"}};}
        return list;
    }
    Q_INVOKABLE void choose(int i){if(!running&&!loading()&&i>=0&&i<library.size()){select(i);emit changed();}}
    Q_INVOKABLE void remove(){if(running||loading()||idx<0)return;library.removeAt(idx);select(library.isEmpty()?-1:0);info="Подписка удалена";save();emit changed();}
    Q_INVOKABLE void refresh(){if(idx>=0){auto g=library[idx].toObject();add(g["source"].toString(),g["hwid"].toBool());}}
    Q_INVOKABLE void add(QString source,bool hwid){
        if(running||loading())return;source=source.trimmed();if(source.isEmpty())return;
        if(!source.startsWith("https://",Qt::CaseInsensitive)){store(source,source.toUtf8(),{},false);return;}
        QUrl url(source);QNetworkRequest req(url);req.setTransferTimeout(20000);
        if(hwid){
            QSettings machine("HKEY_LOCAL_MACHINE\\SOFTWARE\\Microsoft\\Cryptography",QSettings::NativeFormat);
            auto guid=machine.value("MachineGuid").toString();if(guid.isEmpty()){info="Недоступен идентификатор Windows";emit changed();return;}
            req.setRawHeader("x-hwid",QCryptographicHash::hash(("LV-VPN:"+url.host()+":"+guid).toUtf8(),QCryptographicHash::Sha256).toHex());
            req.setRawHeader("x-device-os","Windows");req.setRawHeader("x-ver-os",QSysInfo::productVersion().toLatin1());req.setRawHeader("x-device-model","PC");
            req.setAttribute(QNetworkRequest::RedirectPolicyAttribute,QNetworkRequest::SameOriginRedirectPolicy);
        }
        req.setRawHeader("User-Agent","LV-VPN/1.0");fetching=true;info="Загрузка подписки…";emit changed();
        periodic.stop();auto reply=net.get(req);reply->setReadBufferSize(4*1024*1024+1);
        connect(reply,&QIODevice::readyRead,reply,[reply]{if(reply->bytesAvailable()>4*1024*1024)reply->abort();});
        connect(reply,&QNetworkReply::finished,this,[=]{fetching=false;schedulePing();
            if(reply->error()==QNetworkReply::NoError)store(source,reply->readAll(),QString::fromUtf8(reply->rawHeader("profile-title").isEmpty()?url.host().toUtf8():reply->rawHeader("profile-title")),hwid);
            else{info="Не удалось загрузить подписку";emit changed();}reply->deleteLater();});
    }
    Q_INVOKABLE void ping(){
        if(nodes.isEmpty()||loading()||(running&&!connected))return;
        periodic.stop();scanning=true;cancelPing=false;latency.clear();
        if(!running)info="Измеряем задержку серверов…";
        emit changed();
        pingWorker.setFuture(QtConcurrent::run([this,copy=nodes,callback=results(generation)]{
            measureServers(copy,cancelPing,callback);
        }));
    }
    Q_INVOKABLE void toggle(int selected){
        if(running){stop=true;cancelPing=true;++generation;periodic.stop();info="Отключение…";record("Отключение по запросу");emit changed();return;}
        if(loading()||nodes.isEmpty()||selected>=nodes.size())return;
        stop=false;running=true;periodic.stop();if(selected<0)latency.clear();emit changed();
        auto copy=nodes;
        worker.setFuture(QtConcurrent::run([this,copy,selected,callback=results(++generation)]{runTunnel(copy,selected,stop,
            [this](QString s,bool ok){QMetaObject::invokeMethod(this,[this,s,ok]{if(stop||(info==s&&connected==ok))return;info=s;connected=ok;if(!ok&&scanning)cancelPing=true;schedulePing();record(ok?"Туннель подключён":s.startsWith("Запуск туннеля")?"Запуск туннеля":s);emit changed();});},
            callback); }));
    }
signals:void changed();void updateChanged();void updateAvailable();
};
