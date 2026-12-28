package com.timecontour.identity.internal.infrastructure.seed;

import com.timecontour.identity.api.DemoUserProvisioner;
import com.timecontour.identity.internal.domain.User;
import com.timecontour.identity.internal.application.port.out.UserStore;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
@Profile("local")
@RequiredArgsConstructor
class DemoUserProvisionerImpl implements DemoUserProvisioner {
    private final UserStore userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public UUID ensureDemoUser(String email, String firstName, String lastName, String password) {
        String normalizedEmail = email.strip().toLowerCase(Locale.ROOT);
        return userRepository.findByEmail(normalizedEmail)
                .map(User::getId)
                .orElseGet(() -> userRepository.save(User.builder()
                        .email(normalizedEmail)
                        .firstName(firstName)
                        .lastName(lastName)
                        .passwordHash(passwordEncoder.encode(password))
                        .build()).getId());
    }
}
