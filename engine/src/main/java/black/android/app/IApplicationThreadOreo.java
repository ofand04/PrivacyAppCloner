package black.android.app;

import android.os.IBinder;
import android.os.IInterface;

import com.ofand04.virtualandroid.reflection.annotation.BClassName;
import com.ofand04.virtualandroid.reflection.annotation.BMethod;
import com.ofand04.virtualandroid.reflection.annotation.BStaticMethod;

@BClassName("android.app.IApplicationThread")
public interface IApplicationThreadOreo {
    @BMethod
    void scheduleServiceArgs();

    @BClassName("android.app.IApplicationThread$Stub")
    interface Stub {
        @BStaticMethod
        IInterface asInterface(IBinder IBinder0);
    }
}
