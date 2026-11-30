package com.fitness.nosql_lab1.services;

import tools.jackson.databind.ObjectMapper;
import com.fitness.nosql_lab1.db.repos.UserDao;
import com.fitness.nosql_lab1.db.db_services.EtcdService;
import com.fitness.nosql_lab1.dtos.AuthDto;
import com.fitness.nosql_lab1.objects.user.Role;
import com.fitness.nosql_lab1.objects.user.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {
    private static final String MODERATOR_SECRET_CODE = "CHEREMSHA";
    private static final String PASSWORD_PEPPER = "ChErEmShA_SuPeR_PePpEr_#67!";

    private static final String ATTEMPTS_PREFIX = "auth:attempts:";
    private static final int MAX_LOGIN_ATTEMPTS = 5;
    private static final long LOCKOUT_TTL_SECONDS = 120;

    private static final String SESSION_PREFIX = "session:";
    private static final long SESSION_TTL_SECONDS = 3600;

    private final UserDao userDao;
    private final EtcdService etcdService;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;

    public AuthDto.AuthResponse register(AuthDto.RegisterRequest request, int node) {
        if (request.getUsername() == null || request.getUsername().isBlank()
                || request.getPassword() == null || request.getPassword().isBlank()) {
            throw new IllegalArgumentException("логин и пароль не могут быть пустыми");
        }

        String cleanUsername = request.getUsername().trim();

        Role assignedRole = Role.USER;
        if (request.getModeratorCode() != null && !request.getModeratorCode().isBlank()) {
            if (!MODERATOR_SECRET_CODE.equals(request.getModeratorCode().trim())) {
                throw new IllegalArgumentException("неверный секретный код модератора");
            }
            assignedRole = Role.MODERATOR;
        }

        String saltedAndPepperedHash = passwordEncoder.encode(request.getPassword() + PASSWORD_PEPPER);

        User newUser = User.builder()
                .id(userDao.buildId(cleanUsername))
                .username(cleanUsername)
                .passwordHash(saltedAndPepperedHash)
                .role(assignedRole)
                .build();

        try {
            User created = userDao.create(newUser, node);
            return createSessionResponse(created);
        } catch (HttpClientErrorException.Conflict e) {
            throw new IllegalStateException("пользователь с логином '" + cleanUsername + "' уже существует");
        }
    }

    public AuthDto.AuthResponse login(AuthDto.LoginRequest request, int node) {
        if (request.getUsername() == null || request.getPassword() == null) {
            throw new IllegalArgumentException("введите логин и пароль");
        }

        String cleanUsername = request.getUsername().trim();
        String attemptKey = ATTEMPTS_PREFIX + cleanUsername;

        String currentAttemptsStr = etcdService.get(attemptKey);
        if (currentAttemptsStr != null && Integer.parseInt(currentAttemptsStr) >= MAX_LOGIN_ATTEMPTS) {
            throw new SecurityException("слишком много неудачных попыток входа, попробуйте снова через 2 минуты");
        }

        Optional<User> userOpt = userDao.findById(cleanUsername, node);
        if (userOpt.isEmpty()) {
            throw new IllegalStateException("пользователь с логином '" + cleanUsername + "' ещё не зарегистрирован");
        }

        boolean passwordValid = passwordEncoder.matches(request.getPassword() + PASSWORD_PEPPER, userOpt.get().getPasswordHash());

        if (!passwordValid) {
            int attempts = etcdService.processCounter(attemptKey, LOCKOUT_TTL_SECONDS, MAX_LOGIN_ATTEMPTS, false);
            if (attempts >= MAX_LOGIN_ATTEMPTS) {
                throw new SecurityException("превышен лимит попыток входа, аккаунт временно заблокирован на 2 минуты");
            }
            throw new IllegalArgumentException("неверный пароль (осталось попыток: " + (MAX_LOGIN_ATTEMPTS - attempts) + ")");
        }

        etcdService.processCounter(attemptKey, LOCKOUT_TTL_SECONDS, MAX_LOGIN_ATTEMPTS, true);
        return createSessionResponse(userOpt.get());
    }

    public Optional<AuthDto.SessionInfo> validateToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        String json = etcdService.get(SESSION_PREFIX + token);
        if (json == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(json, AuthDto.SessionInfo.class));
        } catch (Exception e) {
            log.warn("ошибка чтения сессии из etcd: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            etcdService.delete(SESSION_PREFIX + token);
        }
    }

    private AuthDto.AuthResponse createSessionResponse(User user) {
        String token = UUID.randomUUID().toString();

        AuthDto.SessionInfo sessionInfo = AuthDto.SessionInfo.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .role(user.getRole())
                .build();

        try {
            etcdService.putTemporary(
                    SESSION_PREFIX + token,
                    objectMapper.writeValueAsString(sessionInfo),
                    SESSION_TTL_SECONDS
            );
        } catch (Exception e) {
            throw new RuntimeException("не удалось создать сессию в etcd", e);
        }

        AuthDto.UserProfile profile = AuthDto.UserProfile.builder()
                .id(user.getId())
                .username(user.getUsername())
                .role(user.getRole())
                .createdAt(user.getCreatedAt())
                .build();

        return AuthDto.AuthResponse.builder()
                .token(token)
                .user(profile)
                .build();
    }
}
