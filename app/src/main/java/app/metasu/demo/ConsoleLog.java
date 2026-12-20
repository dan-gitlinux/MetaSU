package app.metasu.demo;

import android.text.TextUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/** Bounded log for the current MetaSU session. */
final class ConsoleLog {
    private static final int MAX_ENTRIES = 120;
    private static final int MAX_MESSAGE_LENGTH = 400;

    private final ArrayList<String> entries = new ArrayList<>();
    private final SimpleDateFormat time = new SimpleDateFormat("HH:mm:ss", Locale.ROOT);

    void add(String level, String message) {
        if (entries.size() == MAX_ENTRIES) {
            entries.remove(0);
        }
        if (message.length() > MAX_MESSAGE_LENGTH) {
            message = message.substring(0, MAX_MESSAGE_LENGTH) + "…";
        }
        entries.add(time.format(new Date()) + "  " + level + "  " + message);
    }

    void restore(ArrayList<String> previousEntries) {
        if (previousEntries != null) {
            entries.addAll(previousEntries);
        }
    }

    ArrayList<String> snapshot() {
        return new ArrayList<>(entries);
    }

    String output() {
        return entries.isEmpty() ? "No log entries yet. Run a demo to start." : TextUtils.join("\n", entries);
    }

    void clear() {
        entries.clear();
    }
}
