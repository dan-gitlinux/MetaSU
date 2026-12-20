package app.metasu.demo;

import android.content.res.AssetManager;
import android.graphics.Typeface;

enum FontChoice {
    CURSIVE("Cursive · Dancing Script", "DancingScript.ttf", null),
    ROUNDED("Bubbly · Quicksand", "Quicksand.ttf", null),
    SYSTEM("System", null, Typeface.DEFAULT),
    SERIF("Serif", null, Typeface.SERIF),
    MONOSPACE("Monospace", null, Typeface.MONOSPACE);

    final String label;
    private final String asset;
    private Typeface typeface;

    FontChoice(String label, String asset, Typeface typeface) {
        this.label = label;
        this.asset = asset;
        this.typeface = typeface;
    }

    Typeface typeface(AssetManager assets) {
        if (typeface == null) {
            typeface = Typeface.createFromAsset(assets, "fonts/" + asset);
        }
        return typeface;
    }

    static FontChoice fromPreference(String name, FontChoice fallback) {
        for (FontChoice choice : values()) {
            if (choice.name().equals(name)) {
                return choice;
            }
        }
        return fallback;
    }
}
