package lk.nelum.banking.identity.service;

import static lk.nelum.banking.identity.model.AuthAuditEvent.Type.LOGGED_OUT;
import static lk.nelum.banking.identity.model.AuthAuditEvent.Type.LOGIN_SUCCEEDED;
import static lk.nelum.banking.identity.model.AuthAuditEvent.Type.OTP_REJECTED;
import static lk.nelum.banking.identity.model.AuthAuditEvent.Type.PASSWORD_ACCEPTED;
import static lk.nelum.banking.identity.model.AuthAuditEvent.Type.PASSWORD_REJECTED;
import static lk.nelum.banking.identity.model.AuthAuditEvent.Type.REFRESH_TOKEN_REUSED;
import static lk.nelum.banking.identity.model.AuthAuditEvent.Type.STEP_UP_SUCCEEDED;
import static lk.nelum.banking.identity.model.AuthAuditEvent.Type.USER_LOCKED;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import lk.nelum.banking.identity.config.IdentityProperties;
import lk.nelum.banking.identity.model.AuthAuditEvent;
import lk.nelum.banking.identity.model.MfaChallenge;
import lk.nelum.banking.identity.model.RefreshToken;
import lk.nelum.banking.identity.model.User;
import lk.nelum.banking.identity.repository.AuthAuditEventRepository;
import lk.nelum.banking.identity.repository.MfaChallengeRepository;
import lk.nelum.banking.identity.repository.RefreshTokenRepository;
import lk.nelum.banking.identity.repository.UserRepository;
import lk.nelum.banking.identity.security.CredentialDecryptor;
import lk.nelum.banking.identity.security.TokenIssuer;
import lk.nelum.banking.platform.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Login (password, then one-time code), session refresh, logout and step-up verification.
 *
 * <p>{@code noRollbackFor}: a rejected attempt throws, but its failure counter and audit row must be saved.
 */
@Service
@Transactional(noRollbackFor = ApiException.class)
public class AuthService {

    /** Browsers send requests in parallel; two of them may refresh with the same token at once. */
    private static final Duration REUSE_GRACE = Duration.ofSeconds(10);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final MfaChallengeRepository challenges;
    private final RefreshTokenRepository refreshTokens;
    private final AuthAuditEventRepository audit;
    private final CredentialDecryptor credentials;
    private final PasswordEncoder passwords;
    private final TokenIssuer tokens;
    private final IdentityProperties properties;
    private final Clock clock;
    private final String dummyHash;

    public AuthService(UserRepository users, MfaChallengeRepository challenges, RefreshTokenRepository refreshTokens,
            AuthAuditEventRepository audit, CredentialDecryptor credentials, PasswordEncoder passwords,
            TokenIssuer tokens, IdentityProperties properties, Clock clock) {
        this.users = users;
        this.challenges = challenges;
        this.refreshTokens = refreshTokens;
        this.audit = audit;
        this.credentials = credentials;
        this.passwords = passwords;
        this.tokens = tokens;
        this.properties = properties;
        this.clock = clock;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    public record Challenge(UUID challengeId, Instant expiresAt) {
    }

    public record Session(String accessToken, String refreshToken, long expiresIn) {
    }

    /** Every failure looks the same to the caller, so usernames and locks cannot be discovered. */
    public Challenge startLogin(String username, String encryptedCredential) {
        Instant now = clock.instant();
        String password = credentials.decrypt(encryptedCredential).orElseThrow(AuthService::invalidLogin);
        User user = users.lockByUsername(username.toLowerCase(Locale.ROOT)).orElse(null);
        // Hash even for unknown users: otherwise the response time reveals which usernames exist.
        boolean matches = passwords.matches(password, user == null ? dummyHash : user.getPasswordHash());
        if (user == null || !user.canAuthenticate(now)) {
            record(user, PASSWORD_REJECTED);
            throw invalidLogin();
        }
        if (!matches) {
            recordFailure(user, PASSWORD_REJECTED, now);
            throw invalidLogin();
        }
        record(user, PASSWORD_ACCEPTED);
        MfaChallenge challenge = challenges.save(
                new MfaChallenge(user.getId(), now.plus(properties.mfaChallengeTtl())));
        return new Challenge(challenge.getId(), challenge.getExpiresAt());
    }

    public Session completeLogin(UUID challengeId, String code) {
        Instant now = clock.instant();
        MfaChallenge challenge = challenges.lockById(challengeId).orElseThrow(AuthService::expiredLogin);
        User user = users.lockById(challenge.getUserId()).orElseThrow(AuthService::expiredLogin);
        if (!challenge.isUsable(now) || !user.canAuthenticate(now)) {
            throw expiredLogin();
        }
        requireOtp(user, code, now);
        challenge.consume(now);
        record(user, LOGIN_SUCCEEDED);
        return newSession(user, UUID.randomUUID(), now, now);
    }

    /** Rotates the refresh token. Seeing an already-rotated token again means it leaked: the session ends. */
    public Session refresh(String refreshToken) {
        Instant now = clock.instant();
        RefreshToken current = refreshTokens.lockByHash(sha256(refreshToken))
                .filter(t -> t.isLive(now))
                .orElseThrow(AuthService::sessionEnded);
        User user = users.findById(current.getUserId()).filter(u -> u.canAuthenticate(now))
                .orElseThrow(AuthService::sessionEnded);
        if (current.getRotatedAt() != null && now.isAfter(current.getRotatedAt().plus(REUSE_GRACE))) {
            refreshTokens.revokeSession(current.getSessionId(), now);
            record(user, REFRESH_TOKEN_REUSED);
            throw sessionEnded();
        }
        if (now.isAfter(current.getSessionStartedAt().plus(properties.sessionMaxAge()))) {
            throw sessionEnded();
        }
        current.rotate(now);
        return newSession(user, current.getSessionId(), current.getSessionStartedAt(), now);
    }

    public void logout(String refreshToken) {
        refreshTokens.lockByHash(sha256(refreshToken)).ifPresent(token -> {
            refreshTokens.revokeSession(token.getSessionId(), clock.instant());
            audit.save(new AuthAuditEvent(token.getUserId(), LOGGED_OUT, clock.instant()));
        });
    }

    /** Fresh one-time code for a sensitive action. Failures count towards the same lock as login. */
    public void verifyStepUp(UUID userId, String code) {
        Instant now = clock.instant();
        User user = users.lockById(userId).filter(u -> u.canAuthenticate(now)).orElseThrow(AuthService::invalidOtp);
        requireOtp(user, code, now);
        record(user, STEP_UP_SUCCEEDED);
    }

    private void requireOtp(User user, String code, Instant now) {
        if (!user.useTotp(code, now)) {
            recordFailure(user, OTP_REJECTED, now);
            throw invalidOtp();
        }
    }

    private void recordFailure(User user, AuthAuditEvent.Type type, Instant now) {
        record(user, type);
        if (user.recordFailure(properties.maxFailedAttempts(), properties.lockDuration(), now)) {
            record(user, USER_LOCKED);
        }
    }

    private void record(User user, AuthAuditEvent.Type type) {
        audit.save(new AuthAuditEvent(user == null ? null : user.getId(), type, clock.instant()));
    }

    private Session newSession(User user, UUID sessionId, Instant startedAt, Instant now) {
        byte[] random = new byte[32];
        RANDOM.nextBytes(random);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        refreshTokens.save(new RefreshToken(sessionId, user.getId(), sha256(refreshToken), startedAt,
                now.plus(properties.refreshTokenTtl())));
        return new Session(tokens.forCustomer(user, sessionId), refreshToken, tokens.expiresInSeconds());
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ApiException invalidLogin() {
        return unauthorized("INVALID_CREDENTIALS", "The username or password is not correct");
    }

    private static ApiException expiredLogin() {
        return unauthorized("LOGIN_EXPIRED", "This sign-in has expired. Start again");
    }

    private static ApiException sessionEnded() {
        return unauthorized("SESSION_ENDED", "Your session has ended. Sign in again");
    }

    /** 422, not 401: the caller's own token is fine, the code they typed is not. */
    private static ApiException invalidOtp() {
        return ApiException.rejected("INVALID_OTP", "That code is not valid. Wait for a new code and try again");
    }

    private static ApiException unauthorized(String code, String message) {
        return new ApiException(HttpStatus.UNAUTHORIZED, code, message);
    }
}
