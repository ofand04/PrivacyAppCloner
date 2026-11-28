package com.ofand04.virtualandroid.engine.core.system;

import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.util.Log;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import com.ofand04.virtualandroid.engine.VirtualCore;
import com.ofand04.virtualandroid.engine.core.env.AppSystemEnv;
import com.ofand04.virtualandroid.engine.core.env.BEnvironment;
import com.ofand04.virtualandroid.engine.core.system.accounts.BAccountManagerService;
import com.ofand04.virtualandroid.engine.core.system.am.BActivityManagerService;
import com.ofand04.virtualandroid.engine.core.system.am.BJobManagerService;
import com.ofand04.virtualandroid.engine.core.system.location.BLocationManagerService;
import com.ofand04.virtualandroid.engine.core.system.notification.BNotificationManagerService;
import com.ofand04.virtualandroid.engine.core.system.os.BStorageManagerService;
import com.ofand04.virtualandroid.engine.core.system.pm.BPackageInstallerService;
import com.ofand04.virtualandroid.engine.core.system.pm.BPackageManagerService;

import com.ofand04.virtualandroid.engine.core.system.user.BUserHandle;
import com.ofand04.virtualandroid.engine.core.system.user.BUserManagerService;
import com.ofand04.virtualandroid.engine.entity.pm.InstallOption;
import com.ofand04.virtualandroid.engine.utils.FileUtils;

import com.ofand04.virtualandroid.engine.core.system.JarManager;


public class VirtualSystem {
    private static VirtualSystem sVirtualSystem;
    private final List<ISystemService> mServices = new ArrayList<>();
    private final static AtomicBoolean isStartup = new AtomicBoolean(false);

    public static VirtualSystem getSystem() {
        if (sVirtualSystem == null) {
            synchronized (VirtualSystem.class) {
                if (sVirtualSystem == null) {
                    sVirtualSystem = new VirtualSystem();
                }
            }
        }
        return sVirtualSystem;
    }

    public void startup() {
        if (isStartup.getAndSet(true))
            return;
        BEnvironment.load();

        mServices.add(BPackageManagerService.get());
        mServices.add(BUserManagerService.get());
        mServices.add(BActivityManagerService.get());
        mServices.add(BJobManagerService.get());
        mServices.add(BStorageManagerService.get());
        mServices.add(BPackageInstallerService.get());

        mServices.add(BProcessManagerService.get());
        mServices.add(BAccountManagerService.get());
        mServices.add(BLocationManagerService.get());
        mServices.add(BNotificationManagerService.get());

        for (ISystemService service : mServices) {
            service.systemReady();
        }

        List<String> preInstallPackages = AppSystemEnv.getPreInstallPackages();
        for (String preInstallPackage : preInstallPackages) {
            try {
                if (!BPackageManagerService.get().isInstalled(preInstallPackage, BUserHandle.USER_ALL)) {
                    PackageInfo packageInfo = VirtualCore.getPackageManager().getPackageInfo(preInstallPackage, 0);
                    BPackageManagerService.get().installPackageAsUser(packageInfo.applicationInfo.sourceDir, InstallOption.installBySystem(), BUserHandle.USER_ALL);
                }
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
        
        JarManager.getInstance().initializeAsync();
        
        
     
    }
}
