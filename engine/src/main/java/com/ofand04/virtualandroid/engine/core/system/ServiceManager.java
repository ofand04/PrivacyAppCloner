package com.ofand04.virtualandroid.engine.core.system;

import android.os.IBinder;

import java.util.HashMap;
import java.util.Map;

import com.ofand04.virtualandroid.engine.VirtualCore;
import com.ofand04.virtualandroid.engine.core.system.accounts.BAccountManagerService;
import com.ofand04.virtualandroid.engine.core.system.am.BActivityManagerService;
import com.ofand04.virtualandroid.engine.core.system.am.BJobManagerService;
import com.ofand04.virtualandroid.engine.core.system.location.BLocationManagerService;
import com.ofand04.virtualandroid.engine.core.system.notification.BNotificationManagerService;
import com.ofand04.virtualandroid.engine.core.system.os.BStorageManagerService;
import com.ofand04.virtualandroid.engine.core.system.pm.BPackageManagerService;

import com.ofand04.virtualandroid.engine.core.system.user.BUserManagerService;


public class ServiceManager {
    private static ServiceManager sServiceManager = null;
    public static final String ACTIVITY_MANAGER = "activity_manager";
    public static final String JOB_MANAGER = "job_manager";
    public static final String PACKAGE_MANAGER = "package_manager";
    public static final String STORAGE_MANAGER = "storage_manager";
    public static final String USER_MANAGER = "user_manager";

    public static final String ACCOUNT_MANAGER = "account_manager";
    public static final String LOCATION_MANAGER = "location_manager";
    public static final String NOTIFICATION_MANAGER = "notification_manager";

    private final Map<String, IBinder> mCaches = new HashMap<>();

    public static ServiceManager get() {
        if (sServiceManager == null) {
            synchronized (ServiceManager.class) {
                if (sServiceManager == null) {
                    sServiceManager = new ServiceManager();
                }
            }
        }
        return sServiceManager;
    }

    public static IBinder getService(String name) {
        return get().getServiceInternal(name);
    }

    private ServiceManager() {
        mCaches.put(ACTIVITY_MANAGER, BActivityManagerService.get());
        mCaches.put(JOB_MANAGER, BJobManagerService.get());
        mCaches.put(PACKAGE_MANAGER, BPackageManagerService.get());
        mCaches.put(STORAGE_MANAGER, BStorageManagerService.get());
        mCaches.put(USER_MANAGER, BUserManagerService.get());

        mCaches.put(ACCOUNT_MANAGER, BAccountManagerService.get());
        mCaches.put(LOCATION_MANAGER, BLocationManagerService.get());
        mCaches.put(NOTIFICATION_MANAGER, BNotificationManagerService.get());
    }

    public IBinder getServiceInternal(String name) {
        return mCaches.get(name);
    }

    public static void initBlackManager() {
        VirtualCore.get().getService(ACTIVITY_MANAGER);
        VirtualCore.get().getService(JOB_MANAGER);
        VirtualCore.get().getService(PACKAGE_MANAGER);
        VirtualCore.get().getService(STORAGE_MANAGER);
        VirtualCore.get().getService(USER_MANAGER);

        VirtualCore.get().getService(ACCOUNT_MANAGER);
        VirtualCore.get().getService(LOCATION_MANAGER);
        VirtualCore.get().getService(NOTIFICATION_MANAGER);
    }
}
