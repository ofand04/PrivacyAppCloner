package black.libcore.io;


import com.ofand04.virtualandroid.reflection.annotation.BClassName;
import com.ofand04.virtualandroid.reflection.annotation.BField;

@BClassName("libcore.io.ForwardingOs")
public interface ForwardingOs {
    @BField
    Object os();
}
