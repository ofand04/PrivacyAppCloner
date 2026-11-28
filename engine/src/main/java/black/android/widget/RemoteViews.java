package black.android.widget;

import android.content.pm.ApplicationInfo;

import java.util.ArrayList;

import com.ofand04.virtualandroid.reflection.annotation.BClassName;
import com.ofand04.virtualandroid.reflection.annotation.BField;

@BClassName("android.widget.RemoteViews")
public interface RemoteViews {
    @BField
    ArrayList<Object> mActions();

    @BField
    ApplicationInfo mApplication();

    @BField
    String mPackage();
}
