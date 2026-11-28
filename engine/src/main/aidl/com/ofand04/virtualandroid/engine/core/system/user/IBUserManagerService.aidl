// IBUserManagerService.aidl
package com.ofand04.virtualandroid.engine.core.system.user;

// Declare any non-default types here with import statements
import com.ofand04.virtualandroid.engine.core.system.user.BUserInfo;
import java.util.List;


interface IBUserManagerService {
    BUserInfo getUserInfo(int userId);
    boolean exists(int userId);
    BUserInfo createUser(int userId);
    List<BUserInfo> getUsers();
    void deleteUser(int userId);
}
