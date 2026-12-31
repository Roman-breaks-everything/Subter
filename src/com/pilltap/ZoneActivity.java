package com.pilltap;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import com.miui.voiceassist.R;

/** Double tap for HyperOS 1 to 3: the strip under the pill, where it lies, the icon of the panel, the report. */
public class ZoneActivity extends Activity {
    private Ui ui; private LinearLayout list; private TextView warning;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); ui = new Ui(this); LinearLayout all = ui.column(); list = ui.column(); all.addView(DesignActivity.top(this, ui, ui.t("Двойной тап на HyperOS 1–3", "Double tap on HyperOS 1–3")));
        ScrollView s = new ScrollView(this); s.setVerticalScrollBarEnabled(false); s.addView(list); all.addView(s, new LinearLayout.LayoutParams(-1, 0, 1)); ui.screen(this, all);
        ui.onInset = () -> list.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(Strip.MAX_LIFT + Strip.MAX_HEIGHT + 16) + ui.bottomInset); ui.onInset.run(); // the last card is not under the painted strip, however high it stands
    }
    @Override protected void onResume() { super.onResume(); Strip.show(true); Strip.sync(this); draw(); }
    @Override protected void onPause() { Strip.show(false); super.onPause(); }

    private void draw() {
        list.removeAllViews(); boolean on = Strip.on(this), may = Settings.canDrawOverlays(this);
        LinearLayout c = ui.card(list, null);
        c.addView(toggle(ui.t("Ловить двойной тап по полоске", "Catch the double tap on the pill"), on, () -> { Strip.on(this, !on); draw(); }));
        c.addView(ui.hint(Strip.unneeded(this) ? ui.t("На этом телефоне HyperOS сама передаёт двойной тап. Включать не нужно.", "On this phone HyperOS sends the double tap by itself. Leave this off.")
                : Strip.silenced(this) ? ui.t("Полоска скрыта, и HyperOS двойной тап не передаёт. Subter может ловить его сам: положит у нижнего края невидимую зону. Свайпы «домой» и «недавние» остаются у системы. В горизонтальном положении зона не работает.", "The pill is hidden, so HyperOS does not send the double tap. Subter can catch it itself with an invisible zone at the bottom edge. Swipes for Home and Recents stay with the system. In landscape the zone is off.")
                : ui.t("На HyperOS 1–3 двойного тапа по полоске нет. Subter положит под неё невидимую зону. Свайпы «домой» и «недавние» остаются у системы. В горизонтальном положении зона убирается.", "HyperOS 1–3 has no double tap on the pill. Subter puts an invisible zone under it. Swipes for Home and Recents stay with the system. In landscape the zone is taken away.")));
        if (Strip.buttons(this)) c.addView(ui.hint(ui.t("Сейчас включены три кнопки навигации. Под кнопками зона не получает касаний: открывай панель отдельным значком ниже или подними зону выше кнопок отступом от нижнего края.", "The phone uses the three navigation buttons. Under the buttons the zone gets no taps: open the panel with the separate icon below, or raise the zone above the buttons with the distance from the bottom edge.")));
        if (on && !may) c.addView(ui.line(null, ui.t("Поверх других приложений", "Display over other apps"), ui.t("Без этого разрешения зоны не будет", "Without it there is no zone"), ui.action(ui.t("Выдать", "Allow")),
                () -> open(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())))));

        if (on) {
            c = ui.card(list, ui.t("Зона тапа", "Tap zone"));
            boolean sideways = getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
            if (sideways) c.addView(ui.hint(ui.t("В горизонтальном положении зона не работает. Поверни телефон вертикально, чтобы увидеть её.", "In landscape the zone is off. Turn the phone upright to see it.")));
            else if (may) c.addView(ui.hint(ui.t("Пока открыт этот экран, зона закрашена синим. Попробуй двойной тап прямо здесь.", "While this screen is open, the zone is painted blue. Try the double tap right here.")));
            c.addView(ui.slider(ui.t("Ширина", "Width"), "", Strip.MIN_WIDTH, Strip.MAX_WIDTH, 10, Strip.width(this), v -> { Strip.width(this, v); warn(); }));
            c.addView(ui.slider(ui.t("Высота", "Height"), "", Strip.MIN_HEIGHT, Strip.MAX_HEIGHT, 1, Strip.height(this), v -> { Strip.height(this, v); warn(); }));
            c.addView(ui.slider(ui.t("Отступ от нижнего края", "Distance from the bottom edge"), "", 0, Strip.MAX_LIFT, 1, Strip.lift(this), v -> { Strip.lift(this, v); warn(); }));
            c.addView(warning = ui.hint("")); warn();
            TextView r = ui.action(ui.t("Вернуть как было", "Reset")); r.setGravity(android.view.Gravity.CENTER_VERTICAL); r.setMinHeight(ui.dp(48)); r.setMinWidth(ui.dp(48)); ui.press(r, ui.dp(12), () -> { Strip.reset(this); draw(); }); c.addView(r);

            c = ui.card(list, ui.t("Чтобы не отключалось", "To keep it running"));
            c.addView(ui.link(R.drawable.ic_refresh, ui.t("Автозапуск", "Autostart"), ui.t("Включи Subter, иначе после перезагрузки зоны не будет", "Turn Subter on, or the zone is gone after a restart"),
                    () -> open(new Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))));
            c.addView(ui.link(R.drawable.ic_shield_check, ui.t("Контроль активности", "Battery saver"), ui.t("Выбери «Нет ограничений»", "Choose “No restrictions”"),
                    () -> open(new Intent().setClassName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity").putExtra("package_name", getPackageName()).putExtra("package_label", "Subter"))));
        }

        boolean icon = PanelActivity.on(this); c = ui.card(list, null);
        c.addView(toggle(ui.t("Отдельный значок панели", "Separate icon for the panel"), icon, () -> { PanelActivity.on(this, !icon); draw(); }));
        String name = getString(R.string.panel_name); // the launcher names the icon in the language of the system, not of Subter
        c.addView(ui.hint(ui.t("Появится значок «" + name + "», он сразу открывает панель. Его можно положить в плавающий шарик HyperOS.", "Adds the icon “" + name + "” that opens the panel at once. It can be put into the Quick ball of HyperOS.")));

        c = ui.card(list, ui.t("Отчёт", "Report"));
        c.addView(ui.hint(ui.t("Если что-то не работает, сделай двойной тап, открой панель и скопируй отчёт. В нём модель, версия системы, настройки зоны и последние касания в ней. Сам Subter ничего не отправляет.", "If something does not work, try the double tap, open the panel, then copy the report. It holds the model, system version, zone settings and the last touches in the zone. Subter itself sends nothing.")));
        c.addView(ui.main(ui.t("Скопировать отчёт", "Copy the report"), () -> {
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Subter", Report.text(this))); Actions.toast(this, ui.t("Отчёт скопирован", "Report copied")); }));
    }
    private void warn() {
        warning.setText(Strip.hidden(this) ? ui.t("Полоска скрыта, поэтому зона лежит поверх приложения: нажатия и прокрутка в ней до него не дойдут.", "The pill is hidden, so the zone lies over the app: taps and scrolling in it will not reach the app.")
                : Strip.overApps(this) ? ui.t("Верх зоны выступает над полосой системы. Там нажатия и прокрутка не дойдут до приложения.", "The top of the zone is above the system's strip. Taps and scrolling there will not reach the app.")
                : ui.t("Зона целиком внутри полосы системы, приложениям мешает только в тапах по самой полоске.", "The zone is inside the system's strip. Apps only lose taps on the pill itself."));
    }
    private View toggle(String name, boolean on, Runnable run) {
        Switch s = new Switch(this); s.setChecked(on); s.setClickable(false); s.setFocusable(false); s.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); s.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        android.content.res.ColorStateList t = android.content.res.ColorStateList.valueOf(on ? ui.accent : ui.dim); s.setThumbTintList(t); s.setTrackTintList(t);
        LinearLayout v = ui.line(null, name, null, s, run); v.setStateDescription(on ? ui.t("Включено", "On") : ui.t("Выключено", "Off")); return v;
    }
    /** Pages of HyperOS differ between versions; the page of the app is always there. */
    private void open(Intent i) {
        try { startActivity(i); } catch (RuntimeException e) { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
    }
}
