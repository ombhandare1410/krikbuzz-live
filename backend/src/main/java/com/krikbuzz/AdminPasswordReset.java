
package com.krikbuzz;

import com.krikbuzz.model.Role;
import com.krikbuzz.model.User;
import com.krikbuzz.repository.UserRepository;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AdminPasswordReset {

    @Bean
    CommandLineRunner resetAdminPassword(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {

        return args -> {

            User admin = userRepository
                .findByEmailIgnoreCase("admin@krikbuzz.live")
                .orElseGet(() -> {
    User newAdmin = new User();

    newAdmin.setName("Krikbuzz Admin");
    newAdmin.setEmail("admin@krikbuzz.live");

    return newAdmin;
});
            admin.setPasswordHash(
                passwordEncoder.encode("ChangeMeAdmin123!")
            );

            admin.setRole(Role.ADMIN);

            userRepository.save(admin);

            System.out.println(
                "Admin account created/updated successfully!"
            );
        };
    }
}
