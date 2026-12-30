package com.timecontour.identity.internal.seed;

import com.timecontour.identity.api.DemoUserProvisioner;
import com.timecontour.identity.internal.entity.RoleName;
import com.timecontour.identity.internal.entity.User;
import com.timecontour.identity.internal.repository.UserRepository;

import java.util.Locale;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("local")
@RequiredArgsConstructor
class DemoUserProvisionerImpl implements DemoUserProvisioner {
    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    /**
     * Создаёт демонстрационную учётную запись, если она ещё не существует.
     */
    @Override
    @Transactional
    public UUID ensureDemoUser(String email, String firstName, String lastName, String password) {
        String normalizedEmail = email.strip().toLowerCase(Locale.ROOT);
        return userRepository.findByEmail(normalizedEmail)
            .map(User::getId)
            .orElseGet(() -> {
                User user = User.builder()
                    .email(normalizedEmail)
                    .firstName(firstName)
                    .lastName(lastName)
                    .passwordHash(passwordEncoder.encode(password))
                    .build();
                if (normalizedEmail.equals("admin@time-contour.local")) {
                    user.addRole(RoleName.ADMIN);
                }
                return userRepository.save(user).getId();
            });
    }
}
