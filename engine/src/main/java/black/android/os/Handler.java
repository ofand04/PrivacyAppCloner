package black.android.os;

import android.os.Handler.Callback;

import com.ofand04.virtualandroid.reflection.annotation.BClassName;
import com.ofand04.virtualandroid.reflection.annotation.BField;

@BClassName("android.os.Handler")
public interface Handler {
    @BField
    Callback mCallback();
}
