import LV.Theme 1.0
import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
ApplicationWindow {
 id:w; width:1060;height:740;minimumWidth:810;minimumHeight:610;visible:true;title:"LV VPN";font.family:"Segoe UI";color:"#100F16"
 flags:Qt.Window | Qt.FramelessWindowHint | Qt.WindowMinMaxButtonsHint | Qt.WindowCloseButtonHint
 function toggleMaximized(){if(visibility===Window.Maximized)showNormal();else showMaximized()}
 component WindowButton:ToolButton{
     required property string hint
     Accessible.name:hint
     ToolTip.visible:hovered;ToolTip.text:hint
     implicitWidth:34;implicitHeight:30
     background:Rectangle{radius:12;color:parent.hovered?"#393146":"#211D2B";border.color:parent.activeFocus?w.accent:"transparent"}
     contentItem:Text{text:parent.text;color:"#EAE8F8";font.pixelSize:16;horizontalAlignment:Text.AlignHCenter;verticalAlignment:Text.AlignVCenter}
 }
 header:Rectangle{
     id:chrome;height:55;color:"#0D0C13"
     Rectangle{height:1;anchors.bottom:parent.bottom;width:parent.width;color:"#262231"}
     MouseArea{anchors.fill:parent;onDoubleClicked:w.toggleMaximized()}
     DragHandler{target:null;onActiveChanged:if(active)w.startSystemMove()}
     Row{anchors.left:parent.left;anchors.leftMargin:20;anchors.verticalCenter:parent.verticalCenter;spacing:10
         Rectangle {
             width:30; height:30; radius:8
             color:"#774EEC"; antialiasing:true
             Text {
                 anchors.centerIn:parent
                 text:"LV"; color:"white"
                 font.family:"Segoe UI"; font.weight:Font.Bold; font.pixelSize:16
                 renderType:Text.NativeRendering
             }
         }
         Text{anchors.verticalCenter:parent.verticalCenter;text:w.title;color:w.ink;font.family:"Segoe UI";font.pixelSize:17;font.weight:Font.DemiBold}
     }
     Row{anchors.right:parent.right;anchors.rightMargin:14;anchors.verticalCenter:parent.verticalCenter;spacing:7
         WindowButton{text:"−";hint:"Свернуть";onClicked:w.showMinimized()}
         WindowButton{text:w.visibility===Window.Maximized?"❐":"□";hint:w.visibility===Window.Maximized?"Восстановить":"Развернуть";onClicked:w.toggleMaximized()}
         WindowButton{text:"×";hint:"Закрыть";onClicked:w.close()}
     }
 }
 Repeater{
     model:[Qt.LeftEdge,Qt.RightEdge,Qt.TopEdge,Qt.BottomEdge,Qt.TopEdge|Qt.LeftEdge,Qt.TopEdge|Qt.RightEdge,Qt.BottomEdge|Qt.LeftEdge,Qt.BottomEdge|Qt.RightEdge]
     delegate:MouseArea{
         parent:chrome.parent;z:100
         required property int modelData
         readonly property bool horizontalEdge:!!(modelData&(Qt.LeftEdge|Qt.RightEdge))
         readonly property bool verticalEdge:!!(modelData&(Qt.TopEdge|Qt.BottomEdge))
         width:horizontalEdge?5:parent.width;height:verticalEdge?5:parent.height
         x:modelData&Qt.RightEdge?parent.width-width:0;y:modelData&Qt.BottomEdge?parent.height-height:0
         enabled:w.visibility===Window.Windowed
         cursorShape:!horizontalEdge?Qt.SizeVerCursor:!verticalEdge?Qt.SizeHorCursor:(modelData===(Qt.LeftEdge|Qt.TopEdge)||modelData===(Qt.RightEdge|Qt.BottomEdge))?Qt.SizeFDiagCursor:Qt.SizeBDiagCursor
         onPressed:w.startSystemResize(modelData)
     }
 }
 property int page:0
 property int chosen:-1
 property int revision:0
 property var titles:["Подключение","Подписки","Настройки","Журнал"]
 property color ink:"#F0EDF7";property color muted:"#A19AAC";property color accent:"#B697FF"
 function opt(key,def){return revision>=0?backend.option(key,def):def}
 component Txt:Text{color:w.ink;font.family:"Segoe UI";font.pixelSize:w.opt("large",0)?16:14;textFormat:Text.PlainText;verticalAlignment:Text.AlignVCenter}
 component Hint:Txt{color:w.muted;font.pixelSize:12}
 component Btn:Button{id:b;property bool primary:false;hoverEnabled:true;implicitHeight:38;leftPadding:16;rightPadding:16;opacity:enabled?1:0.46
 contentItem:Txt{text:b.text;horizontalAlignment:Text.AlignHCenter;font.weight:Font.DemiBold;font.pixelSize:13}
 background:Rectangle{radius:11;color:b.primary?(b.hovered?"#895FF5":"#774EEC"):(b.hovered?"#393142":"#292532");border.color:b.activeFocus?w.accent:"transparent"}}
 component Selector:ComboBox{id:c;implicitHeight:36;implicitWidth:178;leftPadding:12;rightPadding:30
 contentItem:Txt{text:c.displayText||"Нет подписок";elide:Text.ElideRight;font.pixelSize:13}
 background:Rectangle{radius:9;color:"#2C2836";border.color:c.activeFocus?w.accent:"#383241"}
 indicator:Txt{text:"⌄";color:w.muted;x:c.width-width-12;anchors.verticalCenter:parent.verticalCenter}
 delegate:ItemDelegate{required property var modelData;width:c.width;contentItem:Txt{text:modelData;font.pixelSize:13}
 background:Rectangle{color:parent.hovered?"#40344F":"#282330"}}
 popup:Popup{y:c.height+5;width:c.width;padding:4;implicitHeight:Math.min(220,choices.contentHeight+8)
 background:Rectangle{radius:10;color:"#282330";border.color:"#44394F"}
 contentItem:ListView{id:choices;clip:true;model:c.popup.visible?c.delegateModel:null;currentIndex:c.highlightedIndex}}}
 component Toggle:Switch{id:t;implicitWidth:40;implicitHeight:26;indicator:Rectangle{width:40;height:22;anchors.centerIn:parent;radius:11;color:t.checked?"#774EEC":"#403A49";Rectangle{width:16;height:16;radius:8;y:3;x:t.checked?21:3;color:t.checked?"white":"#B7AFBF"}}}
 component Card:Rectangle{radius:18;color:Dark.screen_background;Layout.fillWidth:true}
 component Line:Rectangle{Layout.fillWidth:true;height:1;color:"#302A3B"}
 component Setting:Item{id:row;property string caption;property string note;default property alias controls:slot.data
 Layout.fillWidth:true;implicitHeight:48
 property Item labels:Column{parent:row;anchors.left:parent.left;width:Math.max(0,row.width-slot.width-12);anchors.verticalCenter:parent.verticalCenter;spacing:3
 Txt{text:row.caption}Hint{text:row.note;visible:text.length>0}}
 property Item rightSlot:Row{id:slot;parent:row;anchors.right:parent.right;anchors.verticalCenter:parent.verticalCenter}
 } component Crest:Canvas{onPaint:{let c=getContext("2d"),k=Math.min(width/100,height/100);c.save();c.scale(k,k);
 for(let p of [[7,58,28,12,42,44,"#BA9BF4"],[28,12,65,19,42,44,"#DBC4FF"],[65,19,86,48,42,44,"#8863C6"],[7,58,42,44,41,92,"#65499D"],[42,44,86,48,41,92,"#A17CDC"]]){c.fillStyle=p[6];c.beginPath();c.moveTo(p[0],p[1]);c.lineTo(p[2],p[3]);c.lineTo(p[4],p[5]);c.fill()}c.restore()}}
 RowLayout{anchors.fill:parent;spacing:0
 Rectangle{Layout.preferredWidth:w.width<930?168:192;Layout.fillHeight:true;color:"#15121B"
 ColumnLayout{anchors.fill:parent;anchors.margins:15;spacing:6
 Repeater{model:w.titles;delegate:Btn{required property int index;required property string modelData;Layout.fillWidth:true;implicitHeight:43;text:modelData;onClicked:w.page=index
 contentItem:Txt{text:parent.text;color:w.page===index?"#D8C6FF":w.muted;font.weight:w.page===index?Font.DemiBold:Font.Normal}
 background:Rectangle{radius:10;color:w.page===index?"#332540":parent.hovered?"#24202B":"transparent";Rectangle{width:3;height:15;radius:2;color:w.accent;visible:w.page===index;anchors.verticalCenter:parent.verticalCenter}}}}
 Item{Layout.fillHeight:true}Line{}Hint{text:"Xray 26.11.9";font.pixelSize:11}
 }}
 ColumnLayout{Layout.fillWidth:true;Layout.fillHeight:true;Layout.margins:w.width<930?20:30;spacing:16
 RowLayout{Layout.fillWidth:true;Txt{text:w.titles[w.page];font.pixelSize:w.opt("large",0)?34:30;font.weight:Font.DemiBold;Layout.fillWidth:true}
 Rectangle{implicitWidth:badge.implicitWidth+26;implicitHeight:28;radius:14;color:"#27212F";Hint{id:badge;anchors.centerIn:parent;text:backend.online?"●  Подключено":backend.busy?"◌  Подключение":"○  Отключено";color:backend.online?"#99DAB8":"#BEAECF"}}}
 StackLayout{currentIndex:w.page;Layout.fillWidth:true;Layout.fillHeight:true
 ColumnLayout{spacing:14
 Card{implicitHeight:155;gradient:Gradient{orientation:Gradient.Horizontal;GradientStop{position:0;color:"#261D35"}GradientStop{position:1;color:"#47305D"}}
 RowLayout{anchors.fill:parent;anchors.margins:22;ColumnLayout{Layout.fillWidth:true;spacing:7
 Hint{text:"ТУННЕЛЬ WINDOWS";color:"#CDB2EE";font.letterSpacing:1.2}
 Txt{text:backend.online?"Соединение активно":backend.busy?"Соединяемся…":"Соединение выключено";font.pixelSize:w.width<930?20:25}
 Hint{text:backend.message;Layout.fillWidth:true;elide:Text.ElideRight}
 Btn{primary:true;text:backend.busy?"Отключить":backend.group<0?"Добавить подписку":"Подключить";enabled:backend.busy||!backend.loading;onClicked:backend.group<0?w.page=1:backend.toggle(w.chosen)}}
 Crest{Layout.preferredWidth:96;Layout.preferredHeight:96}}}
 Card{Layout.fillHeight:true;ColumnLayout{anchors.fill:parent;anchors.margins:18;spacing:12
 RowLayout{Txt{text:"Серверы";font.pixelSize:19;Layout.fillWidth:true}Selector{model:backend.groups;currentIndex:backend.group;enabled:!backend.busy&&!backend.loading&&count>0;onActivated:i=>{backend.choose(i);w.chosen=-1}}}
 RowLayout{Btn{text:"Автовыбор по пингу";primary:w.chosen<0;enabled:backend.group>=0&&!backend.busy&&!backend.loading;onClicked:{w.chosen=-1;backend.toggle(-1)}}
 Btn{text:backend.measuring?"Замеряем…":"Пинг";enabled:backend.group>=0&&!backend.loading&&(!backend.busy||backend.online);onClicked:backend.ping()}}
 Line{}Hint{text:backend.servers.length?"Название сервера":"Серверы появятся после добавления подписки"}
 ListView{Layout.fillWidth:true;Layout.fillHeight:true;clip:true;model:backend.servers;ScrollBar.vertical:ScrollBar{}
 delegate:Rectangle{required property var modelData;required property int index;width:ListView.view.width;height:44;radius:8;color:w.chosen===modelData.nodeId?"#372B46":hit.containsMouse?"#24202D":"transparent"
 RowLayout{anchors.fill:parent;anchors.margins:8;Txt{text:modelData.name;Layout.fillWidth:true;elide:Text.ElideRight}Hint{text:modelData.protocol}Hint{text:modelData.delay;color:w.accent}}
 MouseArea{id:hit;anchors.fill:parent;hoverEnabled:true;enabled:!backend.busy;onClicked:w.chosen=modelData.nodeId}}}}}}
 ColumnLayout{spacing:14
 Card{implicitHeight:174;ColumnLayout{anchors.fill:parent;anchors.margins:18
 Txt{text:"Добавить подписку";font.pixelSize:19}RowLayout{TextField{id:entry;Layout.fillWidth:true;implicitHeight:42;leftPadding:12;placeholderText:"HTTPS-ссылка или ключ сервера";color:w.ink;placeholderTextColor:w.muted;selectByMouse:true;background:Rectangle{radius:10;color:"#211D29";border.color:entry.activeFocus?w.accent:"#3B3445"}}
 Btn{primary:true;text:"Загрузить";enabled:entry.text.trim().length>0&&!backend.busy&&!backend.loading;onClicked:{backend.add(entry.text,hw.checked);w.chosen=-1;entry.clear()}}}
 Setting{caption:"Передавать HWID провайдеру";note:"Привязка устройства для этой подписки";Toggle{id:hw}}}}
 Card{implicitHeight:130;ColumnLayout{anchors.fill:parent;anchors.margins:18;Txt{text:"Сохранённые подписки";font.pixelSize:18}
 RowLayout{Selector{Layout.fillWidth:true;model:backend.groups;currentIndex:backend.group;enabled:!backend.busy&&!backend.loading;onActivated:i=>{backend.choose(i);w.chosen=-1}}
 Btn{text:"Обновить";enabled:backend.group>=0&&!backend.busy&&!backend.loading;onClicked:{backend.refresh();w.chosen=-1}}
 Btn{text:"Удалить";enabled:backend.group>=0&&!backend.busy&&!backend.loading;onClicked:confirm.open()}}}}
 Hint{text:backend.message;wrapMode:Text.Wrap;Layout.fillWidth:true}Item{Layout.fillHeight:true}}
 ScrollView{id:prefScroll;clip:true;contentWidth:availableWidth; ColumnLayout{width:prefScroll.availableWidth;spacing:12
 Hint{text:"ИНТЕРФЕЙС";font.letterSpacing:1}
 Card{implicitHeight:72;ColumnLayout{anchors.fill:parent;anchors.margins:18;Setting{caption:"Крупный текст";note:"Размер текста в строках и заголовках разделов"
 Toggle{checked:w.opt("large",0)===1;onToggled:{backend.setOption("large",checked?1:0);w.revision++}}}}
 } Hint{text:"ТУННЕЛЬ И ПРОВЕРКИ";font.letterSpacing:1;Layout.topMargin:5}
 Card{implicitHeight:278;ColumnLayout{anchors.fill:parent;anchors.margins:18
 Setting{caption:"DNS туннеля";note:"Применяется при следующем подключении";Selector{model:["Cloudflare · 1.1.1.1","Quad9 · 9.9.9.9"];currentIndex:w.opt("dns",0);onActivated:i=>{backend.setOption("dns",i);w.revision++}}}
 Line{}Setting{caption:"Proxy GET";note:"Число одновременных замеров";Selector{model:["2 сервера","6 серверов"];currentIndex:w.opt("parallel",1);onActivated:i=>{backend.setOption("parallel",i);w.revision++}}}
 Line{}Setting{caption:"Проверка Telegram";note:"При запуске туннеля и во время работы";Toggle{checked:w.opt("telegram",1)>0;onToggled:{backend.setOption("telegram",checked?1:0);w.revision++}}}
 Line{}Setting{caption:"Интервал проверки";enabled:w.opt("telegram",1)>0;opacity:enabled?1:0.5;Selector{model:["30 секунд","60 секунд"];currentIndex:w.opt("interval",0);onActivated:i=>{backend.setOption("interval",i);w.revision++}}}}}
 Hint{text:"ПИНГ И АВТОВЫБОР";font.letterSpacing:1;Layout.topMargin:5}
 Card{implicitHeight:320;ColumnLayout{anchors.fill:parent;anchors.margins:18
 Setting{caption:"Автовыбор при запуске";note:"Измерить пинг и подключиться при открытии клиента";Toggle{checked:w.opt("autoStart",0)>0;onToggled:{backend.setOption("autoStart",checked?1:0);w.revision++}}}
 Line{}Setting{caption:"Сортировка серверов";note:"Меняет порядок строк в подписке";Selector{model:["Как в подписке", "По пингу", "По имени · А–Я", "По имени · A–Z"];currentIndex:w.opt("sort",0);onActivated:i=>{backend.setOption("sort",i);w.revision++}}}
 Line{}Setting{caption:"Метод замера";note:"Запрос через прокси каждого сервера";Selector{model:w.opt("telegram",1)?["GET · Cloudflare","GET · Telegram","HEAD · Telegram"]:["GET · Cloudflare"];currentIndex:w.opt("telegram",1)?w.opt("pingMethod",0):0;onActivated:i=>{backend.setOption("pingMethod",i);w.revision++}}}
 Line{}Setting{caption:"Переподключение";note:"Задержка после потери соединения";Selector{model:["Выключено", "10 секунд", "15 секунд", "30 секунд", "1 минута"];currentIndex:w.opt("retry",2);onActivated:i=>{backend.setOption("retry",i);w.revision++}}}
 Line{}Setting{caption:"Повторный замер";note:"Обновляет пинг списка без переключения VPN";Selector{model:["Выключено", "10 минут", "15 минут", "30 минут"];currentIndex:w.opt("remeasure",0);onActivated:i=>{backend.setOption("remeasure",i);w.revision++}}}
 }}
 Card{implicitHeight:318;ColumnLayout{anchors.fill:parent;anchors.margins:18
 Setting{caption:"Правила маршрутизации";note:"Домены с прямым подключением";Btn{text:"Настроить";onClicked:rules.edit("domains")}}
 Line{}Setting{caption:"Исключения приложений";note:"Процессы Windows с прямым подключением";Btn{text:"Настроить";onClicked:rules.edit("apps")}}
 Line{}Setting{caption:"Фрагментация TLS";note:"Разделять ClientHello для TLS-соединений";Toggle{checked:w.opt("fragment",0)>0;onToggled:{backend.setOption("fragment",checked?1:0);w.revision++}}}
 Line{}Setting{caption:"Мультиплексор";note:"VMess и VLESS без Vision";Toggle{checked:w.opt("mux",0)>0;onToggled:{backend.setOption("mux",checked?1:0);w.revision++}}}
 Line{}Setting{caption:"Предпочитаемый IP";Selector{model:["Автоматически","IPv4","IPv6"];currentIndex:w.opt("ip",0);onActivated:i=>{backend.setOption("ip",i);w.revision++}}}
 }}
 Card{implicitHeight:138;ColumnLayout{anchors.fill:parent;anchors.margins:18
 Setting{caption:"Автообновление с GitHub";note:"При активном VPN потребуется подтверждение";Toggle{checked:w.opt("updates",1)>0;onToggled:{backend.setOption("updates",checked?1:0);w.revision++}}}
 Line{}Setting{caption:"Версия 1.0.6";note:backend.updateInfo;Btn{text:"Проверить";onClicked:backend.checkUpdate(true)}}
 }}
 RowLayout{Btn{text:"Открыть журнал";onClicked:w.page=3}Btn{text:"Сбросить настройки";onClicked:resetDialog.open()}}
 Item{Layout.fillHeight:true}}}
 ColumnLayout{Card{Layout.fillHeight:true;ColumnLayout{anchors.fill:parent;anchors.margins:18
 RowLayout{Txt{text:"События клиента";font.pixelSize:18;Layout.fillWidth:true}Btn{text:"Очистить";onClicked:clearDialog.open()}}
 Line{}ListView{Layout.fillHeight:true;Layout.fillWidth:true;clip:true;model:backend.events;ScrollBar.vertical:ScrollBar{}
 delegate:Txt{required property string modelData;text:modelData;width:ListView.view.width;height:36;font.family:"Consolas";font.pixelSize:12;elide:Text.ElideRight;color:"#C7BDD3"}}}}}
 }
 }}
 Dialog{id:rules;modal:true;anchors.centerIn:parent;width:420;padding:20;property string key;property string errorText
 function edit(k){key=k;errorText="";editor.text=backend.ruleText(k);open()}
 background:Rectangle{radius:18;color:"#25202E";border.color:"#473A52"}
 contentItem:ColumnLayout{spacing:12;Txt{text:rules.key==="apps"?"Исключения приложений":"Правила маршрутизации";font.pixelSize:20}
 Hint{text:rules.key==="apps"?"Имя EXE на каждой строке":"Домен на каждой строке, включая поддомены"}
 TextArea{id:editor;Layout.fillWidth:true;Layout.preferredHeight:150;wrapMode:TextEdit.Wrap;color:w.ink;selectByMouse:true;background:Rectangle{radius:9;color:"#17131E"}}
 Hint{text:rules.errorText;visible:text.length>0}
 RowLayout{Item{Layout.fillWidth:true}Btn{text:"Отмена";onClicked:rules.close()}Btn{text:"Сохранить";primary:true;onClicked:{if(backend.saveRules(rules.key,editor.text))rules.close();else rules.errorText="Проверьте формат строк"}}}}} component Ask:Dialog{id:ask;anchors.centerIn:parent;modal:true;padding:20;property string question;contentItem:Txt{text:question} background:Rectangle{radius:16;color:"#292333";border.color:"#53465E"} footer:RowLayout{spacing:8;Item{Layout.fillWidth:true}Btn{text:"Отмена";onClicked:ask.reject()}Btn{text:"Подтвердить";primary:true;onClicked:ask.accept()}}}
 Ask{id:confirm;question:"Удалить выбранную подписку?";onAccepted:{backend.remove();w.chosen=-1}}
 Connections{target:backend;function onUpdateAvailable(){upgrade.open()}}
 Ask{id:upgrade;question:backend.updateInfo+". Закрыть LV VPN и установить обновление?";onAccepted:backend.installUpdate()}
 Ask{id:resetDialog;question:"Восстановить настройки по умолчанию?";onAccepted:{backend.resetOptions();w.revision++}}
 Ask{id:clearDialog;question:"Очистить журнал событий?";onAccepted:backend.clearEvents()}
}
