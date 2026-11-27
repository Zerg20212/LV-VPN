#pragma once
#include <QtCore>
using Obj = QJsonObject;
using Arr = QJsonArray;
struct Node { QString name; Obj outbound; };
QList<Node> parseProfiles(QByteArray bytes);
