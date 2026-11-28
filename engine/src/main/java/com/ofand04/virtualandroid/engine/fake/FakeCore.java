package com.ofand04.virtualandroid.engine.fake;

import com.ofand04.virtualandroid.jnihook.ReflectCore;


public class FakeCore {
    public static void init() {
        ReflectCore.set(android.app.ActivityThread.class);
    }
}
