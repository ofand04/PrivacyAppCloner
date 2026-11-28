package com.ofand04.virtualandroid.engine.core.system.pm.installer;

import com.ofand04.virtualandroid.engine.core.system.pm.BPackageSettings;
import com.ofand04.virtualandroid.engine.entity.pm.InstallOption;


public interface Executor {
    public static final String TAG = "InstallExecutor";

    int exec(BPackageSettings ps, InstallOption option, int userId);
}
