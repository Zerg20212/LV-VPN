#pragma once
#include "profiles.h"
#include <atomic>
#include <functional>
using Status=std::function<void(QString,bool)>;
using Delay=std::function<void(int,int)>;
using Ranking=QList<QPair<int,int>>; // (latency in milliseconds, original server index)
Ranking measureServers(const QList<Node>& nodes,std::atomic_bool &stop,Delay measured,const QUrl &target={});
void runTunnel(QList<Node> nodes,int selected,std::atomic_bool &stop,Status status,Delay measured);
void interruptProcess(unsigned long pid);
Obj makeConfig(const Node &node,int port,bool tun);
