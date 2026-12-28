package com.timecontour.identity.internal.application;

import com.timecontour.identity.api.UserDirectory;
import com.timecontour.identity.internal.application.port.out.UserStore;
import org.springframework.stereotype.Component;
import java.util.UUID;

@Component
public class UserDirectoryAdapter implements UserDirectory {
    private final UserStore userStore;

    public UserDirectoryAdapter(UserStore userStore) {
        this.userStore = userStore;
    }

    @Override
    public boolean exists(UUID userId) {
        return userId != null && userStore.findById(userId).isPresent();
    }
}