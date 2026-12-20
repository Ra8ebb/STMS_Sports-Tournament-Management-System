package com.stms.config;

import com.stms.control.support.Permissions;
import com.stms.model.user.Role;
import com.stms.model.user.User;
import com.stms.model.user.UserData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the first System Administrator from STMS_ADMIN_EMAIL / STMS_ADMIN_PASSWORD when the
 * platform has none. Credentials are therefore never stored in the repository or migrations.
 */
@Component
@Order(1)
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserData userData;
    private final String email;
    private final String password;
    private final String name;

    public AdminBootstrap(UserData userData, @Value("${stms.admin.email:}") String email,
                          @Value("${stms.admin.password:}") String password, @Value("${stms.admin.name:System Administrator}") String name) {
        this.userData = userData;
        this.email = email;
        this.password = password;
        this.name = name;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!userData.findUsersWithRole(Permissions.ROLE_SYSTEM_ADMIN).isEmpty()) {
            return;
        }
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            log.warn("No System Administrator exists. Set STMS_ADMIN_EMAIL and STMS_ADMIN_PASSWORD to create one.");
            return;
        }
        Role admin = userData.findRoleByName(Permissions.ROLE_SYSTEM_ADMIN).orElseThrow();
        User user = userData.findUserByEmail(email).orElse(null);
        if (user == null) {
            user = userData.saveUser(new User(name, email, password, admin));
        } else {
            user.assignRole(admin);
        }
        log.info("System Administrator account ready: {}", user.getEmail());
    }
}
