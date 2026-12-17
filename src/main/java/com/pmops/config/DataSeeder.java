package com.pmops.config;

import com.pmops.entity.Cart;
import com.pmops.entity.Role;
import com.pmops.entity.RoleName;
import com.pmops.entity.User;
import com.pmops.repository.CartRepository;
import com.pmops.repository.RoleRepository;
import com.pmops.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DataSeeder implements CommandLineRunner {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final CartRepository cartRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(RoleRepository roleRepository,
                      UserRepository userRepository,
                      CartRepository cartRepository,
                      PasswordEncoder passwordEncoder) {
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.cartRepository = cartRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        Role userRole = ensureRole(RoleName.USER);
        Role adminRole = ensureRole(RoleName.ADMIN);
        Role superAdminRole = ensureRole(RoleName.SUPER_ADMIN);

        ensureUser("superadmin", "superadmin@pmops.local", "SuperAdmin@123", "System Super Admin", superAdminRole);
        ensureUser("admin", "admin@pmops.local", "Admin@123", "Store Admin", adminRole);
        ensureUser("user", "user@pmops.local", "User@123", "Default Customer", userRole);
    }

    private Role ensureRole(RoleName roleName) {
        return roleRepository.findByName(roleName)
                .orElseGet(() -> roleRepository.save(new Role(roleName)));
    }

    private void ensureUser(String username, String email, String rawPassword, String fullName, Role role) {
        if (userRepository.existsByUsername(username)) {
            return;
        }
        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setFullName(fullName);
        user.setRole(role);
        user.setEnabled(true);
        User saved = userRepository.save(user);

        Cart cart = new Cart();
        cart.setUser(saved);
        cartRepository.save(cart);
    }
}
