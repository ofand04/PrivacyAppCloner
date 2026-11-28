package com.ofand04.virtualandroid.engine.core.system.pm.installer;

import com.ofand04.virtualandroid.engine.core.env.BEnvironment;
import com.ofand04.virtualandroid.engine.core.system.pm.BPackageSettings;
import com.ofand04.virtualandroid.engine.entity.pm.InstallOption;
import com.ofand04.virtualandroid.engine.utils.FileUtils;


public class CreateUserExecutor implements Executor {

    @Override
    public int exec(BPackageSettings ps, InstallOption option, int userId) {
        String packageName = ps.pkg.packageName;
        FileUtils.deleteDir(BEnvironment.getDataLibDir(packageName, userId));

        
        FileUtils.mkdirs(BEnvironment.getDataDir(packageName, userId));
        FileUtils.mkdirs(BEnvironment.getDataCacheDir(packageName, userId));
        FileUtils.mkdirs(BEnvironment.getDataFilesDir(packageName, userId));
        FileUtils.mkdirs(BEnvironment.getDataDatabasesDir(packageName, userId));
        FileUtils.mkdirs(BEnvironment.getDeDataDir(packageName, userId));








        return 0;
    }
}
