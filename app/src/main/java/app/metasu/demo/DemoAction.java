package app.metasu.demo;

/** The app-local action behind the Run button. */
final class DemoAction {
    interface Reporter {
        void log(String message);
    }

    enum Profile {
        STANDARD("Standard", "Basic placeholder"),
        COMPATIBILITY("Compatibility", "Alternate placeholder"),
        DIAGNOSTICS("Diagnostics", "Shows Android API level");

        final String label;
        final String description;

        Profile(String label, String description) {
            this.label = label;
            this.description = description;
        }

        static Profile fromPreference(String name) {
            for (Profile profile : values()) {
                if (profile.name().equals(name)) {
                    return profile;
                }
            }
            return STANDARD;
        }
    }

    private DemoAction() {
    }

    /** Replace this method to plug in an app-local action for each profile. */
    static String run(Profile profile, boolean modulesEnabled, int apiLevel, Reporter reporter) {
        reporter.log("Executing " + profile.label + ": " + profile.description + ".");
        String result = switch (profile) {
            case STANDARD -> "Standard demo completed.";
            case COMPATIBILITY -> "Compatibility demo completed.";
            case DIAGNOSTICS -> "Diagnostics: Android API " + apiLevel + ".";
        };
        if (modulesEnabled) {
            reporter.log("Applying the demo module flag to the result.");
            result += " Demo modules enabled.";
        }
        return result;
    }
}
