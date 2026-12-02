package me.awabi2048.mwmplaceholder;

/** An absent MWM may use Bukkit names; an enabled but failed MWM must fail closed. */
final class WorldFallback {
    private WorldFallback() {}
    static String name(String actualName, boolean mwmEnabled) {
        return mwmEnabled ? "" : actualName;
    }
}
