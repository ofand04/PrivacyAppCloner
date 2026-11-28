package com.ofand04.virtualandroid.engine.core.system.pm.installer;

import com.ofand04.virtualandroid.engine.core.env.BEnvironment;
import com.ofand04.virtualandroid.engine.core.system.pm.BPackageSettings;
import com.ofand04.virtualandroid.engine.entity.pm.InstallOption;
import com.ofand04.virtualandroid.engine.utils.FileUtils;


public class RemoveAppExecutor implements Executor {
    @Override
    public int exec(BPackageSettings ps, InstallOption option, int userId) {
        FileUtils.deleteDir(BEnvironment.getAppDir(ps.pkg.packageName));
        return 0;
    }
}
