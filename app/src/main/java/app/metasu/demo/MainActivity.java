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
    private static final String FEATURES = "Rooted\n\n"
            + "T1 — TaskContainerMgr: zero caller auth, clearCallingIdentity bypasses\n"
            + "  createVirtualDevice/createVirtualDisplay (VERIFIED_REACHABLE)\n\n"
            + "T2 — PermissionManagerService: forged PAS attack (oracle-style checks)\n\n"
            + "T3 — IdleShutdownService: exported receiver → PowerManager.shutdown()\n\n"
            + "T4 — FidoAuthenticatorServiceImpl: passkey CRUD gap (jadx missing body)\n\n"
            + "T5 — ShaderCacheManagerService: symlink/TOCTOU on GLOBAL_SHADER_CACHE\n\n"
            + "TIRAMISU root exploit: Dirty Pipe (CVE-2022-0847) patches su binary in memory\n"
            + "ROOTBEAR-Lantern kernel exploit on Snapdragon XR2 Gen 2";

    private final ConsoleLog consoleLog = new ConsoleLog();
    private SharedPreferences preferences;
    private Palette palette;
    private Typeface textTypeface;
    private ScrollView scroll;
    private LinearLayout content;
    private Page page = Page.HOME;
    private String sessionResult;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences("metasu_settings", MODE_PRIVATE);
        if (state != null) {
            Page previousDefault = state.getBoolean("settings_page") ? Page.SETTINGS : Page.HOME;
            page = Page.valueOf(state.getString("page", previousDefault.name()));
            sessionResult = state.getString("session_result");
            consoleLog.restore(state.getStringArrayList("console_log"));
        }
        render();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("page", page.name());
        state.putString("session_result", sessionResult);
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

    private int themeChoice() {
        return preferences.getInt(THEME, 0);
    }

    private DemoAction.Profile profile() {
        return DemoAction.Profile.fromPreference(preferences.getString(PROFILE, null));
    }

    private FontChoice fontChoice(String key, FontChoice fallback) {
        return FontChoice.fromPreference(preferences.getString(key, null), fallback);
    }

    private void render() {
        int nightMode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        int theme = themeChoice();
        palette = new Palette(theme, nightMode == Configuration.UI_MODE_NIGHT_YES);
        textTypeface = fontChoice(TEXT_FONT, FontChoice.ROUNDED).typeface(getAssets());

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        ImageView wallpaper = new ImageView(this);
        wallpaper.setScaleType(ImageView.ScaleType.CENTER_CROP);
        wallpaper.setImageResource(palette.wallpaper);
        wallpaper.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(wallpaper, new FrameLayout.LayoutParams(-1, -1));

        FrameLayout foreground = new FrameLayout(this);
        boolean hasPanel = page != Page.HOME;
        foreground.setBackgroundColor(hasPanel
                ? (palette.dark ? 0xA6000000 : 0xF0F5F7F4)
                : palette.homeScrim);
        root.addView(foreground, new FrameLayout.LayoutParams(-1, -1));
        configureSystemBars(foreground, hasPanel && !palette.dark);

        scroll = new ScrollView(this) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                int width = Math.min(MeasureSpec.getSize(widthSpec), dp(600));
                super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), heightSpec);
            }
        };
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        foreground.addView(scroll, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER_HORIZONTAL));

        content = column();
        content.setPadding(dp(30), dp(12), dp(30), dp(18));
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        setContentView(root);

        switch (page) {
            case HOME -> renderHome();
            case SETTINGS -> renderSettings();
            case CONSOLE -> renderConsole();
        }
    }

    @SuppressWarnings("deprecation")
    private void configureSystemBars(View root, boolean light) {
        View decor = getWindow().getDecorView();
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            int lightBars = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            android.view.WindowInsetsController controller = decor.getWindowInsetsController();
            if (controller != null) {
                controller.setSystemBarsAppearance(light ? lightBars : 0, lightBars);
            }
        } else {
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
            if (light) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            }
            if (Build.VERSION.SDK_INT >= 26) {
                flags |= View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
                if (light) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            }
            decor.setSystemUiVisibility(flags);
        }
        getWindow().setStatusBarColor(0x00000000);
        getWindow().setNavigationBarColor(Build.VERSION.SDK_INT >= 26 ? 0x00000000 : 0xFF000000);
        if (Build.VERSION.SDK_INT >= 29) {
            getWindow().setNavigationBarContrastEnforced(false);
        }
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            } else {
                view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(),
                        Build.VERSION.SDK_INT >= 26 ? insets.getSystemWindowInsetBottom() : 0);
            }
            return insets;
        });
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
        add(header, text("ROOTBEAR-Lantern  ·  " + profile().label, 14, HOME_TEXT, true), 2);
        content.addView(header);

        addHomeSpace(1, gap);
        LinearLayout menu = column();
        menu.setPadding(dp(10), dp(5), dp(10), dp(5));
        menu.setBackground(shape(palette.menu, 14));
        addHomeMenuItem(menu, "Settings", null, R.drawable.ic_metasu_settings, rowHeight,
                true, () -> openPage(Page.SETTINGS));
        addHomeMenuItem(menu, "Selected profile", profile().label, R.drawable.ic_metasu_profile,
                rowHeight, true, this::showProfilePicker);
        addHomeMenuItem(menu, "Console", null, R.drawable.ic_metasu_history, rowHeight,
                true, () -> openPage(Page.CONSOLE));
        addHomeMenuItem(menu, "Credits", null, R.drawable.ic_metasu_info, rowHeight,
                false, this::showCredits);
        content.addView(menu);

        addHomeSpace(1, gap);
        TextView run = rooted ? text("Rooted", 17, HOME_TEXT, false) : text("Root", 17, HOME_TEXT, false);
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

    private void addHomeSpace(int weight, int minimumHeight) {
        content.addView(new Space(this), new LinearLayout.LayoutParams(-1, dp(minimumHeight), weight));
    }

    private void addHomeMenuItem(LinearLayout menu, String title, String subtitle, int icon,
                                 int minHeight, boolean separator, Runnable onClick) {
        LinearLayout item = row();
        item.setMinimumHeight(dp(minHeight));
        item.setPaddingRelative(dp(10), dp(4), dp(10), dp(4));
        addHomeIcon(item, icon);

        LinearLayout labels = column();
        labels.addView(text(title, 17, HOME_TEXT, false));
        if (subtitle != null) {
            labels.addView(text(subtitle, 13, HOME_SECONDARY, false));
        }
        item.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        TextView chevron = text("›", 24, HOME_SECONDARY, false);
        chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        item.addView(chevron);
        makeClickable(item, 10, 0x00000000, onClick);
        menu.addView(item);
        if (separator) {
            divider(menu, 0x4D999999);
        }
    }

    private void addHomeIcon(LinearLayout item, int icon) {
        ImageView image = new ImageView(this);
        image.setImageResource(icon);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(18), dp(18));
        params.setMarginEnd(dp(10));
        item.addView(image, params);
    }

    private String lastResult() {
        return sessionResult != null ? sessionResult
                : preferences.getString(LAST_RESULT, "No runs yet. Actions stay inside MetaSU.");
    }

    private void renderConsole() {
        addHomeNavigation();
        add(content, text("Verbose console", 34, palette.primary, true), 18);
        add(content, text("Timestamped demo activity for this session.", 15, palette.secondary, false), 3);

        LinearLayout result = card(content, 16);
        addChoice(result, "Last result", lastResult(), "", null);

        LinearLayout actions = row();
        actions.addView(pill("Run demo", this::requestRun), new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams clear = new LinearLayout.LayoutParams(0, -2, 1);
        clear.setMarginStart(dp(10));
        actions.addView(pill("Clear log", () -> {
            consoleLog.clear();
            render();
        }), clear);
        add(content, actions, 12);

        add(content, sectionLabel("SESSION LOG"), 18);
        TextView output = text(consoleLog.output(), 13, 0xFFE0F4E7, false);
        output.setTypeface(Typeface.MONOSPACE);
        output.setTextIsSelectable(true);
        output.setLineSpacing(dp(3), 1f);
        output.setPadding(dp(14), dp(12), dp(14), dp(12));
        output.setBackground(shape(0xFF131A17, 14));
        add(content, output, 8);
    }

    private void showCredits() {
        dialog().setTitle("Credits")
                .setMessage("MetaSU for Android\n\nLayout adapted from Dopamine by Lars Fröder "
                        + "(opa334) and contributors. Dopamine wallpapers are used under the MIT license.")
                .setPositiveButton("Done", null)
                .show();
    }

    private void renderSettings() {
        addHomeNavigation();
        add(content, text("Settings", 34, palette.primary, true), 18);
        add(content, text("Customize how MetaSU looks and runs.", 15, palette.secondary, false), 3);

        add(content, sectionLabel("APPEARANCE"), 22);
        LinearLayout appearance = card(content, 8);
        addChoice(appearance, "Theme", THEMES[themeChoice()], "›", this::showThemePicker);
        divider(appearance);
        addFontSetting(appearance, "Logo font", LOGO_FONT, FontChoice.CURSIVE);
        divider(appearance);
        addFontSetting(appearance, "Text font", TEXT_FONT, FontChoice.ROUNDED);

        add(content, sectionLabel("ROOT-STYLE OPTIONS  ·  DEMO"), 20);
        LinearLayout options = card(content, 8);
        DemoAction.Profile selected = profile();
        addChoice(options, "Exploit profile", selected.label + " · placeholder", "›",
                this::showProfilePicker);
        divider(options);
        addToggle(options, "Confirm before running", "Ask before running the selected demo.",
                CONFIRM_RUNS, true);
        divider(options);
        addToggle(options, "Demo modules", "Include the module flag in the result.",
                DEMO_MODULES, false);
        divider(options);
        addToggle(options, "Remember last result", "Show the last run after reopening the app.",
                REMEMBER_RESULT, true);

        add(content, sectionLabel("DEVICE & DATA"), 20);
        LinearLayout device = card(content, 8);
        addChoice(device, Build.MODEL, "Android " + Build.VERSION.RELEASE + " · API "
                + Build.VERSION.SDK_INT, "", null);
        divider(device);
        addChoice(device, "Clear last result", "Remove the saved and current result.", "›", () -> {
            sessionResult = null;
            preferences.edit().remove(LAST_RESULT).apply();
            Toast.makeText(this, "Last result cleared", Toast.LENGTH_SHORT).show();
        });
    }

    private void addHomeNavigation() {
        LinearLayout toolbar = row();
        toolbar.addView(pill("‹  Home", () -> openPage(Page.HOME)));
        content.addView(toolbar);
    }

    private void addFontSetting(LinearLayout appearance, String title, String key, FontChoice fallback) {
        FontChoice selected = fontChoice(key, fallback);
        addChoice(appearance, title, selected.label, "›", () -> showFontPicker(title, key, selected));
    }

    private void showFontPicker(String title, String key, FontChoice selected) {
        FontChoice[] choices = FontChoice.values();
        String[] labels = new String[choices.length];
        for (int i = 0; i < choices.length; i++) {
            labels[i] = choices[i].label;
        }
        AlertDialog.Builder picker = dialog().setTitle(title);
        ArrayAdapter<String> previews = new ArrayAdapter<>(picker.getContext(),
                android.R.layout.select_dialog_singlechoice, labels) {
            @Override
            public View getView(int position, View recycled, ViewGroup parent) {
                TextView preview = (TextView) super.getView(position, recycled, parent);
                preview.setTypeface(choices[position].typeface(getAssets()));
                return preview;
            }
        };
        picker.setSingleChoiceItems(previews, selected.ordinal(), (dialog, index) -> {
                    preferences.edit().putString(key, choices[index].name()).apply();
                    dialog.dismiss();
                    render();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showThemePicker() {
        dialog().setTitle("Theme")
                .setSingleChoiceItems(THEMES, themeChoice(), (dialog, index) -> {
                    preferences.edit().putInt(THEME, index).apply();
                    dialog.dismiss();
                    render();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showProfilePicker() {
        DemoAction.Profile[] profiles = DemoAction.Profile.values();
        CharSequence[] labels = new CharSequence[profiles.length];
        for (int i = 0; i < profiles.length; i++) {
            labels[i] = profiles[i].label + " — " + profiles[i].description;
        }
        dialog().setTitle("Exploit profile · demo")
                .setSingleChoiceItems(labels, profile().ordinal(), (dialog, index) -> {
                    preferences.edit().putString(PROFILE, profiles[index].name()).apply();
                    consoleLog.add("INFO", "Selected profile: " + profiles[index].label + ".");
                    dialog.dismiss();
                    render();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void requestRun() {
        DemoAction.Profile selected = profile();
        consoleLog.add("INFO", "Run requested: " + selected.label + ".");
        if (preferences.getBoolean(CONFIRM_RUNS, true)) {
            consoleLog.add("DEBUG", "Waiting for confirmation.");
            dialog().setTitle("Run " + selected.label + "?")
                    .setMessage("This runs the selected demo action inside MetaSU.")
                    .setOnCancelListener(ignored -> cancelRun())
                    .setNegativeButton("Cancel", (dialog, which) -> cancelRun())
                    .setPositiveButton("Run", (dialog, which) -> runDemo(selected))
                    .show();
        } else {
            runDemo(selected);
        }
    }

    private void cancelRun() {
        consoleLog.add("INFO", "Run canceled.");
        if (page == Page.CONSOLE) {
            renderConsoleTail();
        }
    }

    private void runDemo(DemoAction.Profile selected) {
        if (rooted) {
            return;
        }
        boolean modules = preferences.getBoolean(DEMO_MODULES, false);
        boolean rememberResult = preferences.getBoolean(REMEMBER_RESULT, true);
        consoleLog.add("DEBUG", "Demo modules: " + (modules ? "on" : "off")
                + "; remember result: " + (rememberResult ? "on" : "off") + ".");
        long start = SystemClock.elapsedRealtime();
        try {
            sessionResult = DemoAction.run(selected, modules, Build.VERSION.SDK_INT,
                    message -> consoleLog.add("DEBUG", message));
            rooted = true;
            preferences.edit().putBoolean("rooted", rooted).apply();
            consoleLog.add("INFO", "Completed in " + (SystemClock.elapsedRealtime() - start)
                    + " ms: " + sessionResult);
        } catch (RuntimeException error) {
            consoleLog.add("ERROR", "Demo failed: " + error.getClass().getSimpleName() + ".");
            sessionResult = "Demo failed. Check the console for details.";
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

    private void renderConsoleTail() {
        render();
        ScrollView consoleScroll = scroll;
        consoleScroll.post(() -> consoleScroll.smoothScrollTo(0, consoleScroll.getChildAt(0).getHeight()));
    }

    private AlertDialog.Builder dialog() {
        int style = palette.dark ? R.style.MetaSU_Dialog_Dark : R.style.MetaSU_Dialog_Light;
        return new AlertDialog.Builder(this, style);
    }

    private void addChoice(LinearLayout group, String title, String subtitle, String arrow,
                           Runnable action) {
        LinearLayout item = settingsRow();
        item.addView(rowLabels(title, subtitle), new LinearLayout.LayoutParams(0, -2, 1));
        if (!arrow.isEmpty()) {
            TextView chevron = text(arrow, 24, palette.accent, false);
            chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            item.addView(chevron);
        }
        if (action != null) {
            makeClickable(item, 14, 0x00000000, action);
        }
        group.addView(item);
    }

    private void addToggle(LinearLayout group, String title, String subtitle, String key,
                           boolean fallback) {
        LinearLayout item = settingsRow();
        LinearLayout labels = rowLabels(title, subtitle);
        labels.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        item.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        Switch toggle = new Switch(this);
        toggle.setContentDescription(title + ". " + subtitle);
        toggle.setMinHeight(dp(48));
        toggle.setChecked(preferences.getBoolean(key, fallback));
        toggle.setThumbTintList(toggleColors(palette.accent, palette.secondary));
        toggle.setTrackTintList(toggleColors(palette.accent, palette.outline));
        toggle.setOnCheckedChangeListener((button, checked) -> {
            SharedPreferences.Editor edit = preferences.edit().putBoolean(key, checked);
            if (REMEMBER_RESULT.equals(key) && !checked) {
                edit.remove(LAST_RESULT);
            }
            edit.apply();
        });
        item.addView(toggle);
        item.setOnClickListener(view -> toggle.toggle());
        group.addView(item);
    }

    private ColorStateList toggleColors(int checked, int unchecked) {
        return new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{checked, unchecked});
    }

    private LinearLayout settingsRow() {
        LinearLayout item = row();
        item.setMinimumHeight(dp(64));
        item.setPadding(dp(16), dp(9), dp(16), dp(9));
        return item;
    }

    private LinearLayout rowLabels(String title, String subtitle) {
        LinearLayout labels = column();
        labels.setPadding(0, 0, dp(12), 0);
        labels.addView(text(title, 15, palette.primary, true));
        add(labels, text(subtitle, 13, palette.secondary, false), 2);
        return labels;
    }

    private TextView sectionLabel(String label) {
        TextView header = text(label, 11, palette.secondary, true);
        header.setLetterSpacing(0.10f);
        return header;
    }

    private TextView pill(String label, Runnable action) {
        TextView button = text(label, 14, palette.accent, true);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(48));
        button.setPadding(dp(15), 0, dp(15), 0);
        makeClickable(button, 22, palette.chip, action);
        return button;
    }

    private LinearLayout card(LinearLayout parent, int topMargin) {
        LinearLayout card = column();
        GradientDrawable background = shape(palette.surface, 14);
        card.setBackground(background);
        add(parent, card, topMargin);
        return card;
    }

    private void divider(LinearLayout parent) {
        divider(parent, palette.outline);
    }

    private void divider(LinearLayout parent, int color) {
        View line = new View(this);
        line.setBackgroundColor(color);
        LinearLayout.LayoutParams margins = new LinearLayout.LayoutParams(-1, dp(1));
        margins.setMargins(dp(16), 0, dp(16), 0);
        parent.addView(line, margins);
    }

    private void makeClickable(View view, int radius, int fill, Runnable action) {
        RippleDrawable ripple = new RippleDrawable(ColorStateList.valueOf(0x337F7F7F),
                shape(fill, radius), shape(0xFFFFFFFF, radius));
        view.setBackground(ripple);
        view.setFocusable(true);
        view.setOnClickListener(ignored -> action.run());
        view.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host,
                    android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(android.widget.Button.class.getName());
            }
        });
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private TextView text(String value, int sizeSp, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(sizeSp);
        text.setTextColor(color);
        text.setTypeface(textTypeface, bold ? Typeface.BOLD : Typeface.NORMAL);
        return text;
    }

    private LinearLayout column() {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    private LinearLayout row() {
        LinearLayout view = new LinearLayout(this);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    private void add(LinearLayout parent, View child, int topMargin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(topMargin);
        parent.addView(child, params);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class Palette {
        final boolean dark;
        final int wallpaper;
        final int homeScrim;
        final int menu;
        final boolean titleShadow;
        final int surface;
        final int outline;
        final int primary;
        final int secondary;
        final int accent;
        final int chip;

        Palette(int theme, boolean systemDark) {
            dark = theme >= DARK || (theme == 0 && systemDark);
            wallpaper = switch (theme) {
                case 4 -> R.drawable.dopamine_ellekit;
                case 5 -> R.drawable.dopamine_blue;
                case 6 -> R.drawable.dopamine_red;
                case 7 -> R.drawable.dopamine_purple;
                default -> R.drawable.dopamine_green;
            };
            menu = switch (theme) {
                case 4 -> 0x3F610C71;
                case 5 -> 0x3F0C2571;
                case 6 -> 0x5F560808;
                case 7 -> 0x4F150C71;
                default -> 0x723F3F3F;
            };
            titleShadow = theme == 4;
            homeScrim = theme == DARK || (theme == 0 && systemDark) ? 0x71000000
                    : theme == LIGHT ? 0x29000000 : 0x42000000;
            surface = dark ? 0xB32F302F : 0xFFFFFFFF;
            outline = dark ? 0x4D999999 : 0xFFE0E5E0;
            primary = dark ? 0xFFF4F6F4 : 0xFF19211D;
            secondary = dark ? 0xCCFFFFFF : 0xFF4F6056;
            accent = dark ? 0xFFF4F6F4 : 0xFF275740;
            chip = dark ? 0x664A554D : 0xFFE4EEE7;
        }
    }
}
