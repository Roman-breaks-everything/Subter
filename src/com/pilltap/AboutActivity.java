package com.pilltap;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.*;
import com.miui.voiceassist.R;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Version and the licence of the icons. The licence text must stay in the app. */
public class AboutActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); Ui ui = new Ui(this); LinearLayout all = ui.column(), l = ui.column(); all.addView(DesignActivity.top(this, ui, ui.t("О приложении", "About")));
        ScrollView s = new ScrollView(this); s.addView(l); all.addView(s, new LinearLayout.LayoutParams(-1, 0, 1)); ui.screen(this, all);
        ui.onInset = () -> l.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(14) + ui.bottomInset); ui.onInset.run();
        String version = ""; try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { /* own package is always there */ }
        ui.card(l, "Subter").addView(ui.hint(ui.t("Версия ", "Version ") + (version == null ? "" : version.replace("-subter", ""))));
        pack(l, ui, "Tabler Icons 3.63.0", "Paweł Kuna", "MIT", "github.com/tabler/tabler-icons", ui.t("набор «Линии» и значки приложения", "the “Lines” set and the app itself"), R.raw.tabler_license);
        pack(l, ui, "Phosphor Icons 2.1.1", "Phosphor Icons", "MIT", "github.com/phosphor-icons/core", ui.t("наборы «Тонкие» и «Двухцветные»", "the “Thin” and “Two-tone” sets"), R.raw.phosphor_license);
        pack(l, ui, "Material Symbols", "Google", "Apache 2.0", "github.com/google/material-design-icons", ui.t("набор «Залитые»", "the “Solid” set"), R.raw.material_license);
    }
    /** The long licence text opens on demand. */
    private void pack(LinearLayout l, Ui ui, String name, String author, String licence, String link, String where, int file) {
        LinearLayout c = ui.card(l, name); c.addView(ui.text(ui.t("Где: ", "Used for: ") + where + ui.t(".\nАвтор: ", ".\nAuthor: ") + author + ui.t(". Лицензия: ", ". Licence: ") + licence + "\n" + link, 15, ui.text));
        String text; try (InputStream in = getResources().openRawResource(file)) { text = new String(in.readAllBytes(), StandardCharsets.UTF_8); } catch (IOException e) { text = licence; }
        TextView v = ui.text(text, 12, ui.dim); v.setTypeface(Typeface.MONOSPACE); v.setVisibility(android.view.View.GONE); TextView open = ui.action(ui.t("Показать лицензию", "Show licence"));
        open.setMinHeight(ui.dp(48)); open.setMinWidth(ui.dp(48)); open.setGravity(android.view.Gravity.CENTER_VERTICAL);
        ui.press(open, ui.dp(12), () -> { boolean show = v.getVisibility() != android.view.View.VISIBLE; v.setVisibility(show ? android.view.View.VISIBLE : android.view.View.GONE); open.setText(show ? ui.t("Скрыть лицензию", "Hide licence") : ui.t("Показать лицензию", "Show licence")); });
        c.addView(open); c.addView(v);
    }
}
