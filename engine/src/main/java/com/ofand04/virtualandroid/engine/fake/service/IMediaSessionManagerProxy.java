package com.ofand04.virtualandroid.engine.fake.service;

import android.content.Context;

import java.lang.reflect.Method;

import black.android.media.session.BRISessionManagerStub;
import black.android.os.BRServiceManager;
import com.ofand04.virtualandroid.engine.VirtualCore;
import com.ofand04.virtualandroid.engine.fake.hook.BinderInvocationStub;
import com.ofand04.virtualandroid.engine.fake.hook.MethodHook;
import com.ofand04.virtualandroid.engine.fake.hook.ProxyMethod;


public class IMediaSessionManagerProxy extends BinderInvocationStub {

    public IMediaSessionManagerProxy() {
        super(BRServiceManager.get().getService(Context.MEDIA_SESSION_SERVICE));
    }

    @Override
    protected Object getWho() {
        return BRISessionManagerStub.get().asInterface(BRServiceManager.get().getService(Context.MEDIA_SESSION_SERVICE));
    }

    @Override
    protected void inject(Object baseInvocation, Object proxyInvocation) {
        replaceSystemService(Context.MEDIA_SESSION_SERVICE);
    }

    @Override
    public boolean isBadEnv() {
        return false;
    }

    @ProxyMethod("createSession")
    public static class CreateSession extends MethodHook {
        @Override
        protected Object hook(Object who, Method method, Object[] args) throws Throwable {
            if (args != null && args.length > 0 && args[0] instanceof String) {
                args[0] = VirtualCore.getHostPkg();
            }
            return method.invoke(who, args);
        }
    }
}
