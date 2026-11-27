QT += core gui widgets qml quick network concurrent
CONFIG += c++17 release
TARGET = LV-VPN
SOURCES += main.cpp profiles.cpp tunnel.cpp
HEADERS += controller.h profiles.h tunnel.h
RESOURCES += ui.qrc
win32:LIBS += -lshell32
win32:RC_ICONS = assets/lv-vpn.ico
