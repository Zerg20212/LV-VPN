#include <QQuickWindow>
#include "controller.h"
#include <QApplication>
#include <QQmlApplicationEngine>
#include <QQmlContext>
#include <QQmlComponent>
#include <QWindow>
#include <QSystemTrayIcon>
#include <QMenu>
#include <QIcon>
#include <windows.h>
#include <shellapi.h>
#include <shlobj.h>
int main(int argc,char**argv){
    if(argc==3 && QByteArray(argv[1])=="--interrupt"){interruptProcess(QByteArray(argv[2]).toULong());return 0;}
    qputenv("QT_QUICK_CONTROLS_STYLE","Basic");
    QApplication app(argc,argv);app.setOrganizationName("LungeVisuals");app.setApplicationName("LV VPN");
    const QIcon icon(":/assets/lv-vpn.ico");
    app.setWindowIcon(icon);
    bool test=app.arguments().contains("--self-test");
    if(test){QStandardPaths::setTestModeEnabled(true);app.setApplicationName("LV VPN UI test");}
    if(!test&&!IsUserAnAdmin()){
        auto path=QDir::toNativeSeparators(app.applicationFilePath()).toStdWString();
        return reinterpret_cast<INT_PTR>(ShellExecuteW(nullptr,L"runas",path.c_str(),nullptr,nullptr,SW_SHOW))>32?0:1;
    }
    QLockFile lock(QDir::temp().filePath("LungeVisuals-LV-VPN.lock"));
    if(!test&&!lock.tryLock())return 1;
    Controller backend;
    QTimer updates;
    if(!test){
        auto check=[&backend]{if(backend.option("updates",1))backend.checkUpdate(false);};
        QObject::connect(&updates,&QTimer::timeout,&backend,check);
        updates.start(6*60*60*1000);QTimer::singleShot(1500,&backend,check);
    }
    // The original theme is a QML singleton. Register it in this engine.
    qmlRegisterSingletonType(QUrl("qrc:/qml/Dark.qml"),"LV.Theme",1,0,"Dark");
    QQmlApplicationEngine engine;
    engine.rootContext()->setContextProperty("backend",&backend);
    engine.load(QUrl("qrc:/qml/Client.qml"));if(engine.rootObjects().isEmpty())return 2;
    auto window=qobject_cast<QWindow*>(engine.rootObjects().first());
    QSystemTrayIcon tray(icon,&app);QMenu menu;
    auto show=[window]{window->showNormal();window->raise();window->requestActivate();};
    menu.addAction("Открыть LV VPN",show);menu.addAction("Отключить и выйти",&app,&QCoreApplication::quit);
    tray.setContextMenu(&menu);tray.setToolTip("LV VPN");
    QObject::connect(&tray,&QSystemTrayIcon::activated,&app,[show](auto reason){if(reason==QSystemTrayIcon::Trigger)show();});
    if(!test && QSystemTrayIcon::isSystemTrayAvailable()){app.setQuitOnLastWindowClosed(false);tray.show();}
    if(!test && backend.option("autoStart",0))QTimer::singleShot(0,&backend,[&backend]{backend.toggle(-1);});
    if(test){
        const auto nodes=parseProfiles(QByteArray("vless://00000000-0000-4000-8000-000000000001@example.com:443?security=tls#Test").toBase64());
        if(nodes.size()!=1||nodes.first().name!="Test")return 3;
        QTemporaryDir dir;QFile f(dir.filePath("test.json"));
        if(!f.open(QIODevice::WriteOnly))return 4;
        f.write(QJsonDocument(makeConfig(nodes.first(),13008,true)).toJson());f.close();
        QProcess check;check.start(app.applicationDirPath()+"/core/xray.exe",{"run","-test","-c",f.fileName()});
        if(!check.waitForFinished(5000)||check.exitCode()!=0)return 5;
        if(app.arguments().contains("--test-ranking")){
            // Two loopback responders have deliberately different response times.
            const QStringList ports=app.arguments().last().split(',');
            if(ports.size()!=2)return 7;
            QList<Node> fixtures;
            for(const QString &port:ports){
                Obj outbound{{"protocol","freedom"},{"settings",Obj{{"redirect","127.0.0.1:"+port}}}};
                fixtures.append(Node{port,outbound});
            }
            std::atomic_bool cancel{false};
            auto order=measureServers(fixtures,cancel,[](int,int){},QUrl("http://127.0.0.1:12345/"));
            return order.size()==2&&order.first().second==1&&order.last().second==0?0:8;
        }
        const QString preview=qEnvironmentVariable("LV_VPN_PREVIEW");
        if(!preview.isEmpty()){
            QDir().mkpath(preview);
            auto *quick=qobject_cast<QQuickWindow*>(window);
            if(!quick)return 6;
            auto *timer=new QTimer(window);
            QObject::connect(timer,&QTimer::timeout,window,[quick,preview,page=0]() mutable {
                if(!quick->grabWindow().save(preview+"/"+QString::number(page)+".png")){
                    QCoreApplication::exit(6);return;
                }
                if(++page==4){QCoreApplication::quit();return;}
                quick->setProperty("page",page);
                quick->update();
            });
            timer->start(700);
        }else QTimer::singleShot(250,&app,&QCoreApplication::quit);
    }
    return app.exec();
}
