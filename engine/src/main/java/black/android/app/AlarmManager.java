package black.android.app;

import android.os.IInterface;

import com.ofand04.virtualandroid.reflection.annotation.BClassName;
import com.ofand04.virtualandroid.reflection.annotation.BField;

@BClassName("android.app.AlarmManager")
public interface AlarmManager {
    @BField
    IInterface mService();

    @BField
    int mTargetSdkVersion();
}
