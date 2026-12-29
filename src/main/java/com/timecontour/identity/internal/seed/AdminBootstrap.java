package com.timecontour.identity.internal.seed;

import com.timecontour.identity.internal.entity.RoleName;
import com.timecontour.identity.internal.repository.UserRepository;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "app.bootstrap.admin.id")
class AdminBootstrap implements ApplicationRunner {
    private final UserRepository userRepository;
    private final UUID id;

    AdminBootstrap(UserRepository userRepository, @Value("${app.bootstrap.admin.id}") UUID id) {
        this.userRepository = userRepository;
        this.id = id;
    }

    /**
     * Processes eligible task groups, handling failures and respecting project budgets.
     */
    @Transactional
    public void run(ApplicationArguments args) {
        userRepository.findById(id).orElseThrow(() -> new IllegalStateException("Проверьте UUID администратора"))
            .addRole(RoleName.ADMIN);
    }
}
