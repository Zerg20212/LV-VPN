pragma Singleton

import QtQuick 2.15

Item {
  readonly property string prefix:                           "dark"

  // General colors
  readonly property color window_background:                 "#0D0C13"
  readonly property color screen_background:                 "#181525"
  readonly property color screen_border_color:               "#242032"
  readonly property color setting_screen_background:         "#181525"
  readonly property color text_color:                        "#EAE8F8"
  readonly property color text_hover:                        "#FFFFFF"
  readonly property color text_pressed:                      "#AAAAAA"
  readonly property color text_disabled_color:               "#5c5c64"
  readonly property color secondary_text_color:              "#9793B0"
  readonly property color label_text_color:                  "#646464"
  readonly property color highlight_text_color:              "#FF3B30"
  readonly property color last_setting_text_color:           "#5F82FF"

  readonly property color nav_button_default:                "transparent"
  readonly property color nav_button_selected:               "#774EEC"
  readonly property color nav_button_hover:                  "#8862F0"
  readonly property color nav_rect_selected:                 "#774EEC"

  readonly property color separator_color:                   "#454545"
  readonly property color item_background:                   "#363636"

  // Switch
  readonly property color switch_background_disabled:        "#454545"
  readonly property color switch_background_off:             "#292929"
  readonly property color switch_background_on:              "#7C71FF"
  readonly property color switch_background_hover:           Qt.lighter("#292929", 1.2)
  readonly property color switch_indicator_on :              "#FFFFFF"
  readonly property color switch_indicator_off:              "#FFFFFF"
  readonly property color switch_indicator_disabled:         "#363636"
  readonly property color switch_border_on:                  "#7C71FF"
  readonly property color switch_border_off:                 "#FFFFFF"

  // RadioButton
  readonly property color radiobutton_checked:               "#7C71FF"
  readonly property color radiobutton_hovered:               "#8862F0"
  readonly property color radiobutton_default:               "#FFFFFF"

  // TextField
  readonly property color textfield_border_default:          "#747474"
  readonly property color textfield_border_hover_focus:      "#454545"
  readonly property color textfield_border_disabled:         "#454545"
  readonly property color textfield_text_focus:              "#FFFFFF"
  readonly property color textfield_text_enabled:            "#FFFFFF"
  readonly property color textfield_text_disabled:           "#ABABAB"
  readonly property color textfield_selection_color:         "#7C71FF"

  // Popup
  readonly property color popup_border:                      "#454545"//"#616161"
  readonly property color popup_background:                  "#454545"

  // ComboBox
  readonly property color input_background_light:            "#1D1D1D"
  readonly property color input_background:                  "#454545"
  readonly property color comboBox_item_hovered_background:  "#272727"
  // Groups rows inside the popup; separator_color matches popup_background here
  readonly property color comboBox_separator_color:          "#5A5A5A"
  readonly property color comboBox_border:                   "#454545"
  readonly property color comboBox_border_disabled:          "#454545"
  readonly property color comboBox_border_hover:             "#454545"
  readonly property color comboBox_rect_selected:            "#774EEC"
  readonly property color chevron_default:                   "#858585"
  readonly property color chevron_hovered:                   "#FFFFFF"
  readonly property color chevron_disabled:                  "#858585"

  // ScroolBar
  readonly property color scrollbar_back:                    "#1D1D1D"
  readonly property color scrollbar_pressed:                 "#FFFFFF"
  readonly property color scrollbar_hovered:                 "#FFFFFF"
  readonly property color scrollbar_default:                 "#858585"

  // Button
  readonly property color button_background_default:         "#1F1D2B"
  readonly property color button_background_hovered:         "#8862F0"
  readonly property color button_background_pressed:         "#1F1D2B"
  readonly property color cancel_button_background_default:  "#1F1D2B"
  readonly property color cancel_button_background_hovered:  "#8862F0"
  readonly property color cancel_button_background_pressed:  "#1F1D2B"
  readonly property color button_text_color:                 "#FFFFFF"
  readonly property color cancel_button_text_color:          "#242424"
  readonly property color button_border_color:               "#7C71FF"
  readonly property color cancel_button_border_color:        "#D1D1D1"

  // TextArea
  readonly property color textarea_background:               "#1D1D1D"
  readonly property color textarea_border:                   "#292929"
  readonly property color textarea_border_disabled:          "#292929"
  readonly property color textarea_border_active:            Qt.darker("#292929", 0.8)

  // Add configuration
  readonly property color add_conf_window_background:        "#272727"

  // Logs
  readonly property color tab_background_default:            "#272727"
  readonly property color tab_background_hovered:            Qt.darker("#272727", 0.8)
  readonly property color tab_border_color:                  "#454545"
  readonly property color active_tab_background:             "#774EEC"
  readonly property color active_tab_border:                 "#774EEC"
  readonly property color speed_card_color:                  "#101010"
  readonly property color speed_card_border:                 "#101010"

  // Servers
  readonly property color server_screen_background:          "#191919"
  readonly property color server_item_background:            "#272727"
  readonly property color server_item_selected:              "#774EEC"
  readonly property color server_item_active:                "#774EEC"
  readonly property color server_separator:                  "#454545"
  readonly property color connection_background:             "#1D1D1D"
  readonly property color server_section_background:         "#363636"
  readonly property color server_section_text:               "#FFFFFF"
  readonly property color server_section_subtext:            "#ABABAB"
  readonly property color server_section_info:               "#33333E"
  readonly property color server_section_info_separator:     "#454545"
  readonly property color success_check:                     "#66BB6A"
  readonly property color error_cross:                       "#E57373"
  readonly property color refresh_spinner:                   "#8B80FF"

  // Connect button
  readonly property color connect_outside:                   "#2a2f3f"
  readonly property color connect_gradient_start:            "#1c1e25"
  readonly property color connect_gradient_stop:             "#3c435b"
  readonly property color connect_middle_default:            "#464d67"
  readonly property color connect_middle_hovered:            "#3e455f"
  readonly property color connect_middle_pressed:            "#464d67"
  readonly property color connect_center_default:            "#1e212e"
  readonly property color connect_center_pressed:            "#1b1d28"

  // About
  readonly property color update_background:                 "#363636"
  readonly property color update_border:                     "#363636"
  readonly property color info_odd_background:               "#454545"
  readonly property color info_even_background:              "#363636"

  // IconButton
  readonly property color iconbutton_default:                "#1D1D1D"
  readonly property color iconbutton_hover:                  "#8862F0"
  readonly property color iconbutton_pressed:                "#454545"

  // Menu
  readonly property color menu_background:                   "#454545"
  readonly property color menu_background_hover:             "#272727"
  readonly property color menu_background_disabled:          "#454545"
  readonly property color menu_background_pressed:           "#171717"
  readonly property color menu_separator:                    "#858585"

  // ToolTip
  readonly property color tooltip_background:                "#292931"
  readonly property color tooltip_border:                    "#454545"
  readonly property color tooltip_text:                      "#f5f5fa"
  readonly property color tooltip_indicator:                 "#454545"

  // ProgressBar
  readonly property color progressbar_background:            "#8787b1"

  // Toogle button
  readonly property color toogle_border_checked:             "#44479B"
  readonly property color toogle_background_checked:         "#7C71FF"
  readonly property color toogle_card:                       "#1D1D1D"
  readonly property color toogle_stroke:                     "#252525"
  readonly property color toogle_text_checked:               "#FFFFFF"
  readonly property color toogle_text_default:               "#FFFFFF"
  readonly property color toogle_text_hovered:               "#ABABAB"

  // Message
  readonly property color message_background:                "#2F2F2F"
}
