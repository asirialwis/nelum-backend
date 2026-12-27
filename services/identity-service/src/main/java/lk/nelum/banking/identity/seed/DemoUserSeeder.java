package lk.nelum.banking.identity.seed;

import java.time.Clock;
import java.util.UUID;
import lk.nelum.banking.identity.model.User;
import lk.nelum.banking.identity.repository.UserRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Demo users, {@code local} profile only. In code, not SQL, because the secrets must be hashed and encrypted. */
@Component
@Profile("local")
class DemoUserSeeder implements ApplicationRunner {

    private static final String PASSWORD = "Nelum#2026";
    private static final String TOTP_SECRET = "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP";

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final Clock clock;

    DemoUserSeeder(UserRepository users, PasswordEncoder passwords, Clock clock) {
        this.users = users;
        this.passwords = passwords;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        seed("a0000000-0000-4000-8000-000000000001", "c0000000-0000-4000-8000-000000000001", "nimal");
        seed("a0000000-0000-4000-8000-000000000002", "c0000000-0000-4000-8000-000000000002", "kavitha");
    }

    private void seed(String id, String customerId, String username) {
        UUID userId = UUID.fromString(id);
        if (!users.existsById(userId)) {
            users.save(new User(userId, UUID.fromString(customerId), username, passwords.encode(PASSWORD),
                    TOTP_SECRET, clock.instant()));
        }
    }
}
