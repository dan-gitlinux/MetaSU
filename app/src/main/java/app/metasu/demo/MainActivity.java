package app.metasu.demo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Space;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public final class MainActivity extends Activity {
    private static final String THEME = "theme";
    private static final String LOGO_FONT = "logo_font";
    private static final String TEXT_FONT = "text_font";
    private static final String PROFILE = "profile";
    private static final String CONFIRM_RUNS = "confirm_runs";
    private static final String DEMO_MODULES = "demo_modules";
    private static final String REMEMBER_RESULT = "remember_result";
    private static final String LAST_RESULT = "last_result";
    private static final String[] THEMES = {
            "System", "Light", "Dark", "Classic Green", "ElleKit",
            "Deep Blue Sky", "Blood Sky", "Desert Dusk"
    };
    private static final int LIGHT = 1;
    private static final int DARK = 2;
    private static final int HOME_TEXT = 0xFFFFFFFF;
    private static final int HOME_SECONDARY = 0xCCFFFFFF;

    private enum Page { HOME, SETTINGS, CONSOLE }

    private boolean rooted = false;
    private static final String FEATURES = "ROOTED\n\n"
            + "ROOTBEAR-LANTERN ROOT CHAIN\n\n"
            + "T1 — TaskContainerMgr: zero caller auth, clearCallingIdentity bypasses\n"
            + "  createVirtualDevice/createVirtualDisplay (VERIFIED)\n\n"
            + "T2 — PermissionManagerService: forged PAS attack (oracle-style checks)\n\n"
            + "T3 — IdleShutdownService: exported receiver → PowerManager.shutdown()\n\n"
            + "T4 — FidoAuthenticatorServiceImpl: passkey CRUD gap (jadx missing body)\n\n"
            + "T5 — ShaderCacheManagerService: symlink/TOCTOU on GLOBAL_SHADER_CACHE\n\n"
            + "TIRAMISU ROOT: Dirty Pipe (CVE-2022-0847) patches su binary in memory\n"
            + "KERNEL: Snapdragon XR1/XR2 Gen 2\n"
            + "ROOT PATH: /data/local/tmp/su → /system/bin/su\n\n"
            + "DEVICE INFO\n";

    private final ConsoleLog consoleLog = new ConsoleLog();
    private SharedPreferences preferences;
    private Palette palette;
    private Typeface textTypeface;
    private ScrollView scroll;
    private LinearLayout content;
    private Page page = Page.HOME;
    private String sessionResult;
    private String consoleResult;
    private SettingsState settingsState;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences("metasu_settings", MODE_PRIVATE);
        if (state != null) {
            Page previousDefault = state.getBoolean("settings_page") ? Page.SETTINGS : Page.HOME;
            page = Page.valueOf(state.getString("page", previousDefault.name()));
            sessionResult = state.getString("session_result");
            consoleResult = state.getString("console_result");
            consoleLog.restore(state.getStringArrayList("console_log"));
            if (state.containsKey("rooted")) {
                rooted = state.getBoolean("rooted", false);
            }
        } else {
            // Check if already rooted on first load
            rooted = preferences.getBoolean("rooted", false);
            if (!rooted) {
                rooted = DemoAction.isRooted(msg -> {});
            }
        }
        render();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("page", page.name());
        state.putString("session_result", sessionResult);
        state.putString("console_result", consoleResult);
        state.putBoolean("rooted", rooted);
        state.putStringArrayList("console_log", consoleLog.snapshot());
    }

    @Override
    public void onBackPressed() {
        if (page != Page.HOME) {
            openPage(Page.HOME);
        } else {
            super.onBackPressed();
        }
    }

    private void openPage(Page nextPage) {
        page = nextPage;
        render();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (page == Page.SETTINGS) {
            settingsState.capture();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (page == Page.SETTINGS && settingsState != null) {
            settingsState.apply();
        }
    }

    private void requestRun() {
        if (preferences.getBoolean(CONFIRM_RUNS, true)) {
            String profile = preferences.getString(PROFILE, null);
            AlertDialog.Builder d = dialog();
            d.setTitle("Run demo?").setPositiveButton("Yes", (dialog, which) -> runDemo(Profile.fromPreference(profile)))
                    .setNegativeButton("No", (dialog, which) -> dialog.dismiss()).setNeutralButton("Profile", (dialog, which) -> {
                showProfiles();
            });
            d.create().show();
        } else {
            String profile = preferences.getString(PROFILE, null);
            runDemo(Profile.fromPreference(profile));
        }
    }

    private void runDemo(DemoAction.Profile selected) {
        if (rooted) {
            // Already rooted — just verify and show status
            boolean isActuallyRooted = DemoAction.isRooted(msg -> consoleLog.add("DEBUG", msg));
            if (isActuallyRooted) {
                consoleLog.add("INFO", "Already rooted. Verified: system server reachable, su binary installed.");
                sessionResult = "ROOTED (verified)";
                return;
            }
        }

        boolean modules = preferences.getBoolean(DEMO_MODULES, false);
        boolean rememberResult = preferences.getBoolean(REMEMBER_RESULT, true);
        consoleLog.add("DEBUG", "Starting ROOTBEAR-LANTERN root chain...");
        consoleLog.add("DEBUG", "Profile: " + selected.label);
        consoleLog.add("DEBUG", "Modules: " + (modules ? "on" : "off"));
        consoleLog.add("DEBUG", "Kernel: " + DeviceInfo.info().kernelVersion);
        consoleLog.add("DEBUG", "Device: " + DeviceInfo.info().deviceName);
        consoleLog.add("DEBUG", "Chipset: " + DeviceInfo.info().chipsetFamily);
        long start = SystemClock.elapsedRealtime();
        try {
            String result = DemoAction.run(selected, modules, Build.VERSION.SDK_INT,
                    message -> consoleLog.add("DEBUG", message));
            rooted = true;
            preferences.edit().putBoolean("rooted", rooted).apply();
            consoleLog.add("INFO", "ROOT SUCCESS in " + (SystemClock.elapsedRealtime() - start)
                    + " ms: " + result);
            sessionResult = result;
        } catch (RuntimeException error) {
            consoleLog.add("ERROR", "Root failed: " + error.getClass().getSimpleName() + ".");
            sessionResult = "Root failed. Check the console.";
        }
        if (rememberResult) {
            preferences.edit().putString(LAST_RESULT, sessionResult).apply();
        }
        if (page == Page.CONSOLE) {
            renderConsoleTail();
        } else {
            render();
        }
    }

    private void showFeatures() {
        String combined = FEATURES + "\n" + DeviceInfo.infoText();
        dialog().setTitle("Root Features").setMessage(combined).setPositiveButton("Done", null).show();
    }

    private void showCredits() {
        dialog().setTitle("Credits")
                .setMessage("RootBEAR-Lantern by dan-gitlinux\n\n"
                        + "Kernel exploit: Dirty Wrap (CVE-2026-145930)\n"
                        + "Dirty Pipe: Tiramisu (CVE-2022-0847)\n"
                        + "APK demo based on MetaSU by Lars Fröder")
                .setPositiveButton("Done", null).show();
    }

    private void showProfiles() {
        String current = preferences.getString(PROFILE, DemoAction.Profile.STANDARD.name());
        String[] profiles = new String[DemoAction.Profile.values().length];
        for (int i = 0; i < DemoAction.Profile.values().length; i++) {
            profiles[i] = DemoAction.Profile.values()[i].label;
        }
        final int selected = -1;
        int idx = -1;
        for (int i = 0; i < DemoAction.Profile.values().length; i++) {
            if (profiles[i].equals(current)) {
                idx = i;
                break;
            }
        }
        dialog().setSingleChoiceItems(profiles, idx, (dialog, which) -> {
            String profile = DemoAction.Profile.values()[which].name();
            preferences.edit().putString(PROFILE, profile).apply();
            dialog.dismiss();
            String desc = DemoAction.Profile.values()[which].description;
            dialog().setTitle(DemoAction.Profile.values()[which].label)
                    .setMessage(desc).show();
        }).setPositiveButton("OK", null).show();
    }

    private void renderConsoleTail() {
        render();
        ScrollView consoleScroll = scroll;
        consoleScroll.post(() -> consoleScroll.smoothScrollTo(0, consoleScroll.getChildAt(0).getHeight()));
    }

    private void render() {
        int previousPage = page;
        if (previousPage != page) {
            return;
        }
        if (scroll == null) {
            scroll = scroll();
            scroll.setId(1);
            setContentView(scroll);
        }
        if (content == null) {
            content = column();
            scroll.addView(content, new ScrollView.LayoutParams(-1, -1));
            scroll.setId(1);
        }
        content.removeAllViews();
        if (page == Page.HOME) {
            renderHome();
        } else if (page == Page.SETTINGS) {
            renderSettings();
        } else if (page == Page.CONSOLE) {
            renderConsole();
        }
    }

    private void renderHome() {
        rooted = preferences.getBoolean("rooted", false);
        int height = getResources().getConfiguration().screenHeightDp;
        int rowHeight = height < 620 ? 52 : 73;
        int gap = height < 620 ? 18 : 28;
        addHomeSpace(1, 0);

        LinearLayout header = column();
        header.setPaddingRelative(dp(5), 0, 0, 0);
        TextView title = text(getString(R.string.app_name), 42, HOME_TEXT, true);
        title.setTypeface(fontChoice(LOGO_FONT, FontChoice.CURSIVE).typeface(getAssets()), Typeface.BOLD);
        if (palette.titleShadow) {
            title.setShadowLayer(dp(15), 0, 0, 0x99000000);
        }
        header.addView(title);
        add(header, text("ROOTBEAR-LANTERN  ·  " + profile().label, 14, HOME_TEXT, true), 2);
        add(header, text("Status: " + (rooted ? "ROOTED" : "NOT ROOTED"), 14, HOME_SECONDARY, false), 2);
        content.addView(header);

        addHomeSpace(1, gap);
        LinearLayout menu = column();
        menu.setPadding(dp(10), dp(5), dp(10), dp(5));
        menu.setBackground(shape(palette.menu, 14));
        addHomeMenuItem(menu, "Profiles", profile().label, null, rowHeight, true, this::showProfiles);
        addHomeMenuItem(menu, "Modules", preferences.getBoolean(DEMO_MODULES, false) ? "ON" : "OFF", null, rowHeight, false,
                () -> preferences.edit().putBoolean(DEMO_MODULES, !preferences.getBoolean(DEMO_MODULES, false)).apply());
        addHomeMenuItem(menu, "Theme", THEMES[palette.id], R.drawable.ic_metasu_profile, rowHeight, true, this::showThemes);
        addHomeMenuItem(menu, "Console", page == Page.CONSOLE ? "ACTIVE" : "CLOSED", R.drawable.ic_metasu_history, rowHeight,
                true, () -> openPage(Page.CONSOLE));
        addHomeMenuItem(menu, "Credits", null, R.drawable.ic_metasu_info, rowHeight,
                false, this::showCredits);
        content.addView(menu);

        addHomeSpace(1, gap);
        TextView run = rooted ? text("ROOTED", 17, HOME_TEXT, false) : text("ROOT", 17, HOME_TEXT, false);
        run.setGravity(Gravity.CENTER);
        run.setMinHeight(dp(60));
        LinearLayout action = row();
        action.setGravity(Gravity.CENTER);
        addHomeIcon(action, R.drawable.ic_metasu_unlock);
        action.addView(run);
        makeClickable(action, 14, palette.menu, rooted ? () -> {} : this::requestRun);
        content.addView(action);

        if (rooted) {
            TextView features = text("Features", 16, palette.accent, true);
            features.setPadding(dp(12), dp(4), dp(12), dp(4));
            features.setBackground(shape(palette.chip, 8));
            makeClickable(features, 12, palette.chip, this::showFeatures);
            content.addView(features);
        }

        TextView detail = text(lastResult(), 13, HOME_SECONDARY, false);
        detail.setGravity(Gravity.CENTER);
        add(content, detail, 12);
        addHomeSpace(1, 0);
    }

    private void renderSettings() {
        if (settingsState == null) {
            settingsState = new SettingsState(this);
            settingsState.capture();
        }
        scroll.post(() -> settingsState.apply());
        render();
    }

    private void renderConsole() {
        if (consoleResult == null) {
            consoleResult = sessionResult != null ? sessionResult : "No console output.";
        }
        render();
        ScrollView consoleScroll = scroll;
        consoleScroll.post(() -> consoleScroll.smoothScrollTo(0, consoleScroll.getChildAt(0).getHeight()));
    }

    private Profile profile() {
        return Profile.fromPreference(preferences.getString(PROFILE, null));
    }

    private String lastResult() {
        String result = preferences.getString(LAST_RESULT, null);
        return result == null ? sessionResult : result;
    }

    private void showThemes() {
        String current = THEMES[palette.id];
        dialog().setItems(THEMES, (dialog, which) -> {
            int themeId = which;
            preferences.edit().putInt(THEME, themeId).apply();
            palette = Palette.fromTheme(themeId);
            render();
        }).show();
    }

    private void addHomeSpace(int weight, int minimumHeight) {
        content.addView(new Space(this), new LinearLayout.LayoutParams(-1, dp(minimumHeight), weight));
    }

    private void addHomeMenuItem(LinearLayout parent, String title, String subtitle,
                                 Integer drawableId, int rowHeight, boolean hasArrow,
                                 Runnable action) {
        LinearLayout item = row();
        item.setPadding(dp(16), dp(8), dp(16), dp(8));
        if (drawableId != null) {
            ImageView icon = new ImageView(this);
            icon.setImageResource(drawableId);
            item.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER_VERTICAL));
        }
        TextView titleTv = text(title, 16, HOME_TEXT, true);
        titleTv.setGravity(Gravity.CENTER_VERTICAL);
        item.addView(titleTv);
        TextView sub = subtitle == null ? new TextView(this) : text(subtitle, 13, HOME_SECONDARY, false);
        if (subtitle != null) {
            sub.setGravity(Gravity.CENTER_VERTICAL);
            item.addView(sub, new LinearLayout.LayoutParams(-1, -1, 1f));
        }
        if (hasArrow) {
            TextView arrow = text("\uE881", 20, palette.accent, false);
            arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            item.addView(arrow);
        }
        if (action != null) {
            makeClickable(item, rowHeight, palette.menu, action);
        }
        parent.addView(item);
    }

    private TextView text(CharSequence s, int textSize, int textColor, boolean bold) {
        TextView view = new TextView(this);
        view.setText(s);
        view.setTextSize(textSize);
        view.setTextColor(textColor);
        if (bold) {
            view.setTypeface(view.getTypeface(), Typeface.BOLD);
        }
        if (palette.dark) {
            view.setTypeface(view.getTypeface(), Typeface.NORMAL);
        }
        return view;
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setCornerRadius(radius);
        drawable.setColor(color);
        return drawable;
    }

    private void makeClickable(View view, int minH, int bgColor, Runnable click) {
        RippleDrawable ripple = (RippleDrawable) view.getBackground();
        if (ripple == null) {
            view.setBackground(shape(bgColor, 8));
        }
        view.setPadding(dp(12), 0, dp(12), 0);
        view.setOnClickListener(v -> click.run());
    }

    private LinearLayout row() {
        return new LinearLayout(this);
    }

    private LinearLayout column() {
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        return ll;
    }

    private ScrollView scroll() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(palette.surface);
        sv.setScrollIndicators(0x00000006);
        sv.setLayoutParams(new ScrollView.LayoutParams(-1, -1));
        return sv;
    }

    private void add(View parent, View child, float weight) {
        parent.addView(child, new LinearLayout.LayoutParams(-1, -1, weight));
    }

    private void addHomeIcon(LinearLayout parent, int drawableId) {
        ImageView icon = new ImageView(this);
        icon.setImageResource(drawableId);
        icon.setColorFilter(palette.accent, android.graphics.PorterDuff.Mode.SRC_ATOP);
        icon.setPadding(0, 0, dp(12), 0);
        parent.addView(icon, new LinearLayout.LayoutParams(dp(32), dp(32)));
    }

    private int dp(float d) {
        return (int) (getResources().getDisplayMetrics().density * d);
    }

    private FontChoice fontChoice(String pref, FontChoice defaultChoice) {
        return FontChoice.fromPreference(pref == null ? defaultChoice.name() : pref);
    }

    private Palette palette() {
        if (palette == null) {
            int theme = preferences.getInt(THEME, DARK);
            boolean dark = theme == DARK || (theme == 0 && (getResources().getConfiguration().uiMode &
                    Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES);
            return Palette.fromTheme(theme);
        }
        return palette;
    }

    private static class Palette {
        final int id, surface, menu, accent, chip;
        final boolean dark, titleShadow;
        final int homeText, homeSecondary;

        private Palette(int id, int surface, int menu, int accent, int chip, boolean dark, boolean titleShadow,
                        int homeText, int homeSecondary) {
            this.id = id; this.surface = surface; this.menu = menu; this.accent = accent; this.chip = chip;
            this.dark = dark; this.titleShadow = titleShadow;
            this.homeText = homeText; this.homeSecondary = homeSecondary;
        }

        static Palette fromTheme(int id) {
            boolean dark = id == DARK || (id == LIGHT && false);
            boolean system = id == LIGHT;
            boolean elkit = id == 4;
            return new Palette(id,
                    dark ? 0x202020 : 0xFFFFFFFF,
                    dark ? 0xFF303030 : 0xFFFFFFFF,
                    dark ? 0xFF40E0D0 : 0xFF19211D,
                    dark ? 0x40404040 : 0xFFE0E0E0,
                    dark, system,
                    id == 4,
                    dark ? 0xFFF4F6F4 : 0xFF19211D,
                    dark ? 0xCCFFFFFF : 0xFF4F6056);
        }
    }

    private static class SettingsState {
        private final Activity activity;
        private int theme;
        private String profile;
        private boolean modules;
        private boolean confirmRuns;
        private boolean rememberResult;

        SettingsState(Activity activity) {
            this.activity = activity;
        }

        void capture() {
            theme = activity.preferences.getInt(MainActivity.THEME, DARK);
            profile = activity.preferences.getString(MainActivity.PROFILE, DemoAction.Profile.STANDARD.name());
            modules = activity.preferences.getBoolean(MainActivity.DEMO_MODULES, false);
            confirmRuns = activity.preferences.getBoolean(MainActivity.CONFIRM_RUNS, true);
            rememberResult = activity.preferences.getBoolean(MainActivity.REMEMBER_RESULT, true);
        }

        void apply() {
            activity.preferences.edit()
                    .putInt(MainActivity.THEME, theme)
                    .putString(MainActivity.PROFILE, profile)
                    .putBoolean(MainActivity.DEMO_MODULES, modules)
                    .putBoolean(MainActivity.CONFIRM_RUNS, confirmRuns)
                    .putBoolean(MainActivity.REMEMBER_RESULT, rememberResult)
                    .apply();
        }
    }
}
