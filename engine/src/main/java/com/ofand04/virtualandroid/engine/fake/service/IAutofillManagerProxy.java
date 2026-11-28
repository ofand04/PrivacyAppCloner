package com.ofand04.virtualandroid.engine.fake.service;

import android.content.ComponentName;

import java.lang.reflect.Method;

import black.android.os.BRServiceManager;
import black.android.view.BRIAutoFillManagerStub;
import com.ofand04.virtualandroid.engine.VirtualCore;
import com.ofand04.virtualandroid.engine.app.BActivityThread;
import com.ofand04.virtualandroid.engine.fake.hook.BinderInvocationStub;
import com.ofand04.virtualandroid.engine.fake.hook.MethodHook;
import com.ofand04.virtualandroid.engine.fake.hook.ProxyMethod;
import com.ofand04.virtualandroid.engine.proxy.ProxyManifest;


public class IAutofillManagerProxy extends BinderInvocationStub {
    public static final String TAG = "AutofillManagerStub";

    public IAutofillManagerProxy() {
        super(BRServiceManager.get().getService("autofill"));
    }

    @Override
    protected Object getWho() {
        return BRIAutoFillManagerStub.get().asInterface(BRServiceManager.get().getService("autofill"));
    }

    @Override
    protected void inject(Object baseInvocation, Object proxyInvocation) {
        replaceSystemService("autofill");
    }

    @Override
    public boolean isBadEnv() {
        return false;
    }

    @ProxyMethod("startSession")
    public static class StartSession extends MethodHook {

        @Override
        protected Object hook(Object who, Method method, Object[] args) throws Throwable {
            if (args != null) {
                for (int i = 0; i < args.length; i++) {
                    if (args[i] == null)
                        continue;
                    if (args[i] instanceof ComponentName) {
                        args[i] = new ComponentName(VirtualCore.getHostPkg(), ProxyManifest.getProxyActivity(VirtualCore.getAppPid()));
                    }
                }
            }
            return method.invoke(who, args);
        }
    }
}
