package com.ofand04.virtualandroid.engine.utils;

import android.os.Build;

import java.lang.reflect.Method;

/**
 * Asks the runtime to exempt all hidden APIs from the greylist restrictions for this process.
 * It uses "meta reflection": reflecting on java.lang.Class itself so that the call to VMRuntime is made by the
 * boot class path, which is not subject to the restrictions. Failure is non-fatal; callers continue without it.
 */
public final class HiddenApiUnseal {
    private HiddenApiUnseal() {
    }

    public static boolean unseal() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return true;
        }
        try {
            Method forName = Class.class.getDeclaredMethod("forName", String.class);
            Method getDeclaredMethod = Class.class.getDeclaredMethod("getDeclaredMethod", String.class, Class[].class);
            Class<?> vmRuntime = (Class<?>) forName.invoke(null, "dalvik.system.VMRuntime");
            Method getRuntime = (Method) getDeclaredMethod.invoke(vmRuntime, "getRuntime", null);
            Method setExemptions = (Method) getDeclaredMethod.invoke(
                    vmRuntime, "setHiddenApiExemptions", new Class[]{String[].class});
            Object runtime = getRuntime.invoke(null);
            setExemptions.invoke(runtime, new Object[]{new String[]{"L"}});
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
