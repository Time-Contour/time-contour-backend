package com.timecontour.identity.internal.infrastructure.seed;

import com.timecontour.identity.internal.domain.RoleName;
import com.timecontour.identity.internal.persistence.UserRepository;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Component
@ConditionalOnProperty(name="app.bootstrap.admin.id")
class AdminBootstrap implements ApplicationRunner {
    private final UserRepository users;
    private final UUID id;

    AdminBootstrap(UserRepository users, @Value("${app.bootstrap.admin.id}") UUID id) {
        this.users = users;
        this.id = id;
    }

    @Transactional
    public void run(ApplicationArguments args) {
        users.findById(id).orElseThrow(() -> new IllegalStateException("Проверьте UUID администратора"))
                .addRole(RoleName.ADMIN);
    }
}
