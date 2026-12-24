package dev.aura.os;

// Host-only JNI contract check. The Android binder is tested separately.
public final class AuraService {
    private native int authorize(String command, boolean firstUnlock, boolean locked);
    private void expect(int wanted, String command, boolean firstUnlock) {
        int actual = authorize(command, firstUnlock, false);
        if (actual != wanted) throw new AssertionError("Unexpected action for " + command);
    }
    public static void main(String[] args) {
        System.load(args[0]);
        AuraService reader = new AuraService();
        reader.expect(1, "time batao", true);
        reader.expect(2, "battery kitni hai", true);
        reader.expect(0, "time batao", false);
        for (String s : new String[]{null, "camera kholo", "torch on karo", "photo lo",
            "brightness 50% karo", "time mat batao", "battery status".repeat(25)})
            reader.expect(0, s, true);
        System.out.println("JNI read-only contract passed");
    }
}
