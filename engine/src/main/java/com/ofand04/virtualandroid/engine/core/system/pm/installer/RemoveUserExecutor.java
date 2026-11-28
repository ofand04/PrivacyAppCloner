package com.ofand04.virtualandroid.engine.core.system.pm.installer;

import com.ofand04.virtualandroid.engine.core.env.BEnvironment;
import com.ofand04.virtualandroid.engine.core.system.pm.BPackageSettings;
import com.ofand04.virtualandroid.engine.entity.pm.InstallOption;
import com.ofand04.virtualandroid.engine.utils.FileUtils;


public class RemoveUserExecutor implements Executor {

    @Override
    public int exec(BPackageSettings ps, InstallOption option, int userId) {
        String packageName = ps.pkg.packageName;
        
        FileUtils.deleteDir(BEnvironment.getDataDir(packageName, userId));
        FileUtils.deleteDir(BEnvironment.getDeDataDir(packageName, userId));
        FileUtils.deleteDir(BEnvironment.getExternalDataDir(packageName, userId));
        return 0;
    }
}
