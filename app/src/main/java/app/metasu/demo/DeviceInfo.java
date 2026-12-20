package app.metasu.demo;

import android.os.Build;

/** Auto-detects device model, chipset, kernel, and root support on Horizon OS headsets. */
final class DeviceInfo {
    static final class Result {
        final String deviceName;
        final String chipset;
        final String chipsetFamily;
        final String sdkInt;
        final String kernelVersion;
        final boolean supported;
        final String supportNote;

        Result(String deviceName, String chipset, String chipsetFamily, String sdkInt,
               String kernelVersion, boolean supported, String supportNote) {
            this.deviceName = deviceName;
            this.chipset = chipset;
            this.chipsetFamily = chipsetFamily;
            this.sdkInt = sdkInt;
            this.kernelVersion = kernelVersion;
            this.supported = supported;
            this.supportNote = supportNote;
        }
    }

    /** Read from /proc/cpuinfo to detect chipset. */
    private static String readCpuInfo() {
        try {
            java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.FileReader("/proc/cpuinfo"));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.startsWith("Hardware") || line.startsWith("Processor")) {
                    String result = line.substring(line.indexOf(":") + 1).trim();
                    r.close();
                    return result;
                }
            }
            r.close();
        } catch (java.io.IOException ignored) {
        }
        return "Unknown";
    }

    /** Read from /proc/version to get kernel version string. */
    private static String readKernelVersion() {
        try {
            java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.FileReader("/proc/version"));
            String line = r.readLine();
            r.close();
            // Example: "Linux version 5.10.124-xxx (root@build)" or "4.14.xxx-xxx"
            if (line != null) {
                int v = line.indexOf("Linux version ");
                if (v >= 0) {
                    line = line.substring(v + 14).trim();
                    // Extract just the version number up to first space
                    int space = line.indexOf(' ');
                    if (space > 0) line = line.substring(0, space);
                }
            }
            return line;
        } catch (java.io.IOException ignored) {
            return "Unknown";
        }
    }

    /** Read the product model from system properties. */
    private static String readDeviceModel() {
        try {
            java.lang.reflect.Method m = Build.class.getMethod("getProductModel");
            return (String) m.invoke(null);
        } catch (Exception ignored) {
            return Build.MODEL;
        }
    }

    /** Read the product name from system properties. */
    private static String readDeviceName() {
        try {
            java.lang.reflect.Method m = Build.class.getMethod("getProductName");
            return (String) m.invoke(null);
        } catch (Exception ignored) {
            return Build.PRODUCT;
        }
    }

    /** Detect chipset family from cpuinfo or Build properties. */
    private static String detectChipsetFamily(String cpuInfo) {
        // Quest 2/Quest Pro: Snapdragon XR1 (SD 835-derived)
        // Quest 3: Snapdragon XR2 Gen 2
        // Also check Build.HARDWARE if available
        String hw = Build.HARDWARE;
        if (hw != null) {
            if (hw.toLowerCase().contains("qcom") || hw.toLowerCase().contains("sdm")) {
                // Further distinguish XR1 vs XR2
                if (cpuInfo.contains("835") || cpuInfo.contains("845")) return "Snapdragon XR1 (8xx series)";
            }
        }
        // Use Build properties as fallback
        String board = Build.BOARD;
        if (board != null) {
            if (board.toLowerCase().contains("835") || board.toLowerCase().contains("845"))
                return "Snapdragon XR1 (8xx series)";
        }
        // If we get here, try kernel version hint
        // XR2 Gen 2 typically boots 5.10+ kernels
        String kv = readKernelVersion();
        if (kv.startsWith("5.10") || kv.startsWith("5.15") || kv.startsWith("6.")) {
            return "Snapdragon XR2 Gen 2 (XR2+)";
        }
        return "Snapdragon XR1 (835/845 derivative)";
    }

    /** Check if the device supports the ROOTBEAR-Lantern root chain. */
    private static boolean isSupported(String chipsetFamily, String kernelVersion) {
        // Dirty Wrap works on XR1 and XR2 Gen 2 if CONFIG_TLS is set
        // Dirty Pipe (Tiramisu) works on kernels ≥ 4.14
        int major;
        try {
            major = Integer.parseInt(kernelVersion.substring(0, kernelVersion.indexOf('.')));
        } catch (Exception e) {
            major = 4;
        }
        return major >= 4;
    }

    /** Build full device info. */
    static Result info() {
        String model = readDeviceModel();
        String name = readDeviceName();
        String deviceDisplay = name;
        if (!name.equals(model)) deviceDisplay += " (" + model + ")";

        String cpuInfo = readCpuInfo();
        String chipset = cpuInfo;
        String family = detectChipsetFamily(cpuInfo);
        String kernel = readKernelVersion();

        boolean supported = isSupported(family, kernel);
        String note;
        if (family.contains("XR2")) {
            note = "Supports Dirty Wrap (CVE-2026-145930) + vsockdrop (CVE-2026-53365)";
        } else {
            note = "Supports Dirty Pipe (Tiramisu) — vsockdrop requires Linux ≥6.7";
        }
        if (supported) {
            note += " — compatible with ROOTBEAR-Lantern chain";
        } else {
            note += " — kernel may be too old for Dirty Pipe";
        }

        return new Result(deviceDisplay, chipset, family,
                String.valueOf(Build.VERSION.SDK_INT), kernel, supported, note);
    }

    /** Format as a readable multi-line string for the Features dialog. */
    static String infoText() {
        Result r = info();
        return "DEVICE DETECTED\n\n"
                + "Device:     " + r.deviceName + "\n"
                + "Chipset:    " + r.chipset + "\n"
                + "Family:     " + r.chipsetFamily + "\n"
                + "Android:    " + r.sdkInt + "\n"
                + "Kernel:     " + r.kernelVersion + "\n"
                + "Support:    " + (r.supported ? "YES" : "LIMITED") + "\n"
                + r.supportNote + "\n";
    }
}
