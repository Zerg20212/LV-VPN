#include "profiles.h"
#include <stdexcept>
static QByteArray b64(QByteArray s) {
    s.replace('-','+').replace('_','/');
    return QByteArray::fromBase64(s);
}
static Node fromLink(const QString &link) {
    QUrl u(link);
    auto scheme=u.scheme();
    if(scheme=="vmess"){
        auto v=QJsonDocument::fromJson(b64(link.mid(8).section('#',0,0).toLatin1())).object();
        QUrl x; x.setScheme("vless"); x.setUserName(v["id"].toString()); x.setHost(v["add"].toString());
        x.setPort(v["port"].toVariant().toInt());
        QUrlQuery q; for(auto pair: {qMakePair("type","net"),qMakePair("security","tls"),qMakePair("sni","sni"),qMakePair("host","host"),qMakePair("path","path"),qMakePair("serviceName","path")})
            if(!v[pair.second].toString().isEmpty()) q.addQueryItem(pair.first,v[pair.second].toString());
        x.setQuery(q); auto n=fromLink(x.toString()); auto o=n.outbound;
        Obj user{{"id",v["id"]},{"security",v["scy"].toString("auto")},{"alterId",v["aid"].toVariant().toInt()}};
        o["protocol"]="vmess"; o["settings"]=Obj{{"vnext",Arr{Obj{{"address",x.host()},{"port",x.port()},{"users",Arr{user}}}}}};
        return {v["ps"].toString(x.host()),o};
    }
    if(scheme=="ss" && u.userName().isEmpty())
        u=QUrl("ss://"+QString::fromUtf8(b64(link.mid(5).section('#',0,0).toLatin1()))+"#"+u.fragment());
    QUrlQuery query(u);
    auto get=[&](QString k,QString fallback=QString()){return query.hasQueryItem(k)?query.queryItemValue(k,QUrl::FullyDecoded):fallback;};
    if(u.host().isEmpty() || u.port()<=0) throw std::runtime_error("address");
    QString name=u.fragment(QUrl::FullyDecoded).section("?serverDescription=",0,0);
    QString auth=u.userName(QUrl::FullyDecoded);
    Obj server{{"address",u.host()},{"port",u.port()}}, settings, stream;
    auto transport=get("type","tcp"), security=get("security",scheme=="trojan"?"tls":"none");
    stream={{"network",transport},{"security",security}};
    if(security=="tls"){
        Obj tls{{"serverName",get("sni",u.host())},{"fingerprint",get("fp","chrome")}};
        if(query.hasQueryItem("alpn")) tls["alpn"]=Arr::fromStringList(get("alpn").split(','));
        stream["tlsSettings"]=tls;
    }
    if(security=="reality") stream["realitySettings"]=Obj{{"serverName",get("sni")},{"fingerprint",get("fp","chrome")},{"publicKey",get("pbk")},{"shortId",get("sid")},{"spiderX",get("spx","/")}};
    if(transport=="ws") stream["wsSettings"]=Obj{{"path",get("path","/")},{"host",get("host",u.host())}};
    if(transport=="grpc") stream["grpcSettings"]=Obj{{"serviceName",get("serviceName")},{"multiMode",get("mode")=="multi"}};
    if(transport=="xhttp"){
        Obj x{{"path",get("path","/")},{"host",get("host")},{"mode",get("mode","auto")}};
        if(query.hasQueryItem("extra")) x["extra"]=QJsonDocument::fromJson(get("extra").toUtf8()).object();
        stream["xhttpSettings"]=x;
    }
    if(scheme=="vless"){
        Obj user{{"id",auth},{"encryption",get("encryption","none")},{"flow",get("flow")}};
        server["users"]=Arr{user}; settings["vnext"]=Arr{server};
    }else{
        if(scheme=="trojan")server["password"]=auth;
        else if(scheme=="ss"){
            if(query.hasQueryItem("plugin")) throw std::runtime_error("plugin");
            auto credentials=u.password().isEmpty()?QString::fromUtf8(b64(auth.toLatin1())):auth+":"+u.password(QUrl::FullyDecoded);
            server["method"]=credentials.section(':',0,0);server["password"]=credentials.section(':',1);scheme="shadowsocks";
        }else if(scheme=="socks"||scheme=="socks5"){
            scheme="socks"; if(!auth.isEmpty())server["users"]=Arr{Obj{{"user",auth},{"pass",u.password(QUrl::FullyDecoded)}}};
        }else if(scheme=="hy2"||scheme=="hysteria2"){
            if(query.hasQueryItem("obfs")||query.hasQueryItem("mport"))throw std::runtime_error("extension");
            scheme="hysteria"; server["version"]=2;
            stream={{"network","hysteria"},{"security","tls"},{"tlsSettings",Obj{{"serverName",get("sni",u.host())},{"alpn",Arr{"h3"}}}},{"hysteriaSettings",Obj{{"version",2},{"auth",get("auth",u.userInfo(QUrl::FullyDecoded))}}}};
        }else throw std::runtime_error("scheme");
        if(scheme=="hysteria")settings=server;else settings["servers"]=Arr{server};
    }
    return {name.isEmpty()?u.host():name,Obj{{"tag","proxy"},{"protocol",scheme},{"settings",settings},{"streamSettings",stream}}};
}
QList<Node> parseProfiles(QByteArray raw){
    raw=raw.trimmed(); if(raw.startsWith("\xef\xbb\xbf"))raw.remove(0,3);
    if(!raw.startsWith('[')&&!raw.startsWith('{')&&!raw.contains("://"))raw=b64(raw).trimmed();
    QList<Node> nodes;
    const auto doc=QJsonDocument::fromJson(raw);
    if(doc.isArray()||doc.isObject()){
        const Arr list=doc.isArray()?doc.array():Arr{doc.object()};
        for(auto value:list){
            auto obj=value.toObject();
            const auto outs=obj.contains("outbounds")?obj["outbounds"].toArray():Arr{obj};
            for(auto val:outs){
                auto o=val.toObject(); if(!QStringList{"vless","vmess","trojan","shadowsocks","socks","hysteria"}.contains(o["protocol"].toString()))continue;
                Obj out{{"tag","proxy"},{"protocol",o["protocol"]},{"settings",o["settings"]},{"streamSettings",o["streamSettings"].toObject()}};
                nodes.append({obj["remarks"].toString(o["tag"].toString("JSON")),out});break;
            }
        }
    }else for(auto line:raw.split('\n')){
        line=line.trimmed(); if(line.startsWith('#')||!line.contains("://"))continue;
        try{nodes.append(fromLink(QString::fromUtf8(line)));}catch(const std::exception&){}
    }
    return nodes;
}
