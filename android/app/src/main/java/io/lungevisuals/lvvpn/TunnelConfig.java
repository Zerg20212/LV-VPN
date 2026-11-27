package io.lungevisuals.lvvpn;

import android.net.Uri;
import org.json.*;

final class TunnelConfig {
    private static JSONObject obj(Object... fields)throws JSONException{
        JSONObject o=new JSONObject();
        for(int i=0;i<fields.length;i+=2)o.put((String)fields[i],fields[i+1]);return o;
    }
    private static String param(Uri u,String key,String fallback){
        String s=u.getQueryParameter(key);return s==null||s.isEmpty()?fallback:s;
    }
    static String build(Uri u)throws JSONException{
        String protocol=u.getScheme(),host=u.getHost(),credential=u.getUserInfo();
        boolean vless="vless".equals(protocol);
        if((!vless&&!"trojan".equals(protocol))||host==null||credential==null||credential.isEmpty())
            throw new IllegalArgumentException("Неполный ключ сервера");
        String security=param(u,"security",vless?"none":"tls"),type=param(u,"type","tcp");
        JSONObject stream=obj("network",type,"security",security);
        String sni=param(u,"sni",host);
        if("tls".equals(security)){
            JSONObject tls=obj("serverName",sni);
            if(u.getQueryParameter("fp")!=null)tls.put("fingerprint",u.getQueryParameter("fp"));
            if(u.getQueryParameter("alpn")!=null)tls.put("alpn",new JSONArray(param(u,"alpn","h2").split(",")));
            stream.put("tlsSettings",tls);
        }else if("reality".equals(security)){
            stream.put("realitySettings",obj("serverName",sni,"fingerprint",param(u,"fp","chrome"),
                "publicKey",param(u,"pbk",""),"shortId",param(u,"sid",""),"spiderX",param(u,"spx","/")));
        }else if(!"none".equals(security))throw new IllegalArgumentException("Неизвестный тип защиты");
        String path=param(u,"path","/"),authority=param(u,"host","");
        switch(type){
            case "raw":case "tcp":
                if("http".equals(param(u,"headerType","none")))
                    stream.put("tcpSettings",obj("header",obj("type","http","request",obj("path",new JSONArray().put(path),"headers",obj("Host",new JSONArray().put(param(u,"host",host)))))));
                break;
            case "xhttp":case "splithttp":
                stream.put("network","xhttp");JSONObject http=obj("path",path,"host",authority,"mode",param(u,"mode","auto"));
                if(u.getQueryParameter("extra")!=null)http.put("extra",new JSONObject(u.getQueryParameter("extra")));
                stream.put("xhttpSettings",http);break;
            case "ws":stream.put("wsSettings",obj("path",path,"host",authority));break;
            case "grpc":stream.put("grpcSettings",obj("serviceName",param(u,"serviceName",""),"authority",param(u,"authority",""),"multiMode","multi".equals(param(u,"mode","gun"))));break;
            default:throw new IllegalArgumentException("Транспорт не поддерживается: "+type);
        }
        JSONObject peer=obj("address",host,"port",u.getPort()),settings;
        if(vless){
            JSONObject user=obj("id",credential,"encryption",param(u,"encryption","none"),"flow",param(u,"flow",""));
            peer.put("users",new JSONArray().put(user));settings=obj("vnext",new JSONArray().put(peer));
        }else{peer.put("password",credential);settings=obj("servers",new JSONArray().put(peer));}
        return obj("log",obj("loglevel","warning"),"inbounds",new JSONArray().put(obj("protocol","tun","settings",obj("name","lvvpn","MTU",1500))),
            "outbounds",new JSONArray().put(obj("protocol",protocol,"settings",settings,"streamSettings",stream))).toString();
    }
}
