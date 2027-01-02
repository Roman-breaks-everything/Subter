package com.pilltap;

import android.app.Activity;
import android.os.Bundle;
import android.widget.*;

/** What changed in each version, the newest first. A line is one change, said the way the user sees it; what nobody would notice is left out. */
public class ChangesActivity extends Activity {
    /** Version, date, then pairs of lines: Russian, English. Order inside a version: what to do, what is gone or moved, what is new, what no longer breaks. */
    static final String[][] NOTES = {
        {"3.15", "02.01.2027",
            "Системный монитор и Tempus больше не прижаты к кнопкам яркости: зазоры между блоками выровнены при любом порядке.",
            "System monitor and Tempus no longer stick to the brightness buttons: gaps between blocks are even in any order."},
        {"3.14", "02.01.2027",
            "Скругление углов панели теперь действует и внутри: карточки, широкие плитки и дорожки ползунков становятся острее вместе с панелью.",
            "The corner radius of the panel now works inside too: cards, wide tiles and slider tracks get sharper together with the panel.",
            "Круглые кнопки по-прежнему слушают «Форму плиток».",
            "Round buttons still follow “Tile shape”."},
        {"3.13", "02.01.2027",
            "Карточки монитора и Tempus, широкие и большие плитки сделаны из материала темы, как дорожки ползунков. Серой заливки больше нет.",
            "Monitor and Tempus cards, wide and large tiles now use the material of the theme, like slider tracks. No more grey fill.",
            "Время групп Tempus в панели совпадает с самим Tempus до секунды.",
            "Tempus times in the panel match Tempus itself to the second.",
            "При нечётном числе групп Tempus строки двух колонок стоят на одних линиях.",
            "With an odd number of Tempus groups the lines of the two columns stand on the same rows."},
        {"3.12", "02.01.2027",
            "«Системный монитор» и Tempus теперь карточки со списком: название слева, число справа.",
            "“System monitor” and Tempus are now cards with a list: the name on the left, the number on the right.",
            "В схеме «Крупные» монитор становится большим блоком, Tempus — широким. При смене схемы они переезжают сами.",
            "In the Large scheme the monitor becomes the large block and Tempus a wide one. They move when you change the scheme.",
            "Оба можно поставить и плиткой: «Добавить» → «Сведения».",
            "Both can also be added as a tile: Add → Readings.",
            "Весь текст панели одного размера: названия обычным, числа и заголовки жирным.",
            "All text in the panel is one size: names plain, numbers and titles bold."},
        {"3.11", "02.01.2027",
            "Плитки трёх размеров: обычная, широкая и большая. Готовые схемы — в «Меню» → «Схема».",
            "Tiles come in three sizes: ordinary, wide and large. Ready layouts are in Menu → Scheme.",
            "Блоки и плитки можно переставить: «Меню» → «Порядок в панели».",
            "Blocks and tiles can be reordered: Menu → Order in the panel.",
            "Новый блок «Системный монитор»: загрузка и температура процессора, память и хранилище. По умолчанию выключен.",
            "New block “System monitor”: processor load and temperature, memory and storage. Off by default.",
            "Панель показывает, сколько времени осталось в группах Tempus, если установлен Tempus 5.15 или новее.",
            "The panel shows the time left in Tempus groups when Tempus 5.15 or newer is installed.",
            "Удержание плитки приложения может открывать его в плавающем окне: «Настройки» → «Удержание плитки приложения».",
            "Holding an app tile can open the app in a floating window: Settings → Holding an app tile.",
            "HyperOS: жест «назад» от края закрывает панель и над рабочим столом.",
            "HyperOS: the back swipe from the edge now closes the panel over the home screen too.",
            "У Subter своя иконка. Стиль «Мягкое стекло» теперь называется «Стекло Xiaomi».",
            "Subter has its own icon. The “Soft glass” style is now called “Xiaomi glass”."},
        {"3.10", "31.12.2026",
            "«Пауза и пуск» больше не входит в стандартный набор плиток. Уже настроенное меню не меняется.",
            "“Pause and play” is no longer in the default tiles. A menu you have set up stays as it is.",
            "Панель открывается на HyperOS 1: двойной тап по зоне под жестовой полоской. Включается в «Двойной тап на HyperOS 1–3».",
            "The panel opens on HyperOS 1: double tap a zone under the gesture pill. Turn it on in “Double tap on HyperOS 1–3”.",
            "Панель можно открывать значком на главном экране: «Отдельный значок панели» на том же экране.",
            "The panel can open from a home screen icon: “Separate icon for the panel” on the same screen.",
            "При первом запуске Subter спрашивает, что открывать двойным тапом.",
            "On first start Subter asks what the double tap should open.",
            "«Сейчас играет» без доступа к уведомлениям показывает, где его выдать.",
            "“Now playing” without notification access shows where to allow it.",
            "«Тёмная тема» выключается с панели и на обычном Android.",
            "“Dark theme” turns off from the panel on plain Android too.",
            "«Прошлое приложение» на обычном Android больше не пропускает «Настройки».",
            "“Previous app” on plain Android no longer skips Settings.",
            "Мелкие исправления.", "Small fixes."},
        {"3.9", "30.12.2026", "Первая публичная версия.", "First public release."},
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); Ui ui = new Ui(this); LinearLayout all = ui.column(), l = ui.column(); all.addView(DesignActivity.top(this, ui, ui.t("Что нового", "What’s new")));
        ScrollView s = new ScrollView(this); s.addView(l); all.addView(s, new LinearLayout.LayoutParams(-1, 0, 1)); ui.screen(this, all);
        ui.onInset = () -> l.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(14) + ui.bottomInset); ui.onInset.run();
        boolean ru = ui.t("ru", "en").equals("ru");
        for (String[] n : NOTES) {
            LinearLayout c = ui.card(l, n[0] + " · " + n[1]);
            for (int i = ru ? 2 : 3; i < n.length; i += 2) { TextView t = ui.text(n[i], 15, ui.text); t.setPadding(0, 0, 0, ui.dp(8)); t.setLineSpacing(ui.dp(2), 1); c.addView(t); }
        }
    }
}
