package com.ofand04.virtualandroid.engine.proxy;

import java.util.Locale;

import com.ofand04.virtualandroid.engine.VirtualCore;


public class ProxyManifest {
    public static final int FREE_COUNT = 50;

    public static boolean isProxy(String msg) {
        return getBindProvider().equals(msg) || msg.contains("proxy_content_provider_");
    }

    public static String getBindProvider() {
        return VirtualCore.getHostPkg() + ".vbox.SystemCallProvider";
    }

    public static String getProxyAuthorities(int index) {
        return String.format(Locale.CHINA, "%s.proxy_content_provider_%d", VirtualCore.getHostPkg(), index);
    }

    public static String getProxyPendingActivity(int index) {
        return String.format(Locale.CHINA, "com.ofand04.virtualandroid.engine.proxy.ProxyPendingActivity$P%d", index);
    }

    public static String getProxyActivity(int index) {
        return String.format(Locale.CHINA, "com.ofand04.virtualandroid.engine.proxy.ProxyActivity$P%d", index);
    }

    public static String TransparentProxyActivity(int index) {
        return String.format(Locale.CHINA, "com.ofand04.virtualandroid.engine.proxy.TransparentProxyActivity$P%d", index);
    }

    public static String getProxyService(int index) {
        return String.format(Locale.CHINA, "com.ofand04.virtualandroid.engine.proxy.ProxyService$P%d", index);
    }

    public static String getProxyJobService(int index) {
        return String.format(Locale.CHINA, "com.ofand04.virtualandroid.engine.proxy.ProxyJobService$P%d", index);
    }

    public static String getProxyFileProvider() {
        return VirtualCore.getHostPkg() + ".vbox.FileProvider";
    }

    public static String getProxyReceiver() {
        return VirtualCore.getHostPkg() + ".stub_receiver";
    }

    public static String getProcessName(int bPid) {
        return VirtualCore.getHostPkg() + ":p" + bPid;
    }
}
