package com.example.UserService.serviceImpl;

import com.example.UserService.config.UserCacheProperties;
import com.example.UserService.entity.User;
import com.example.UserService.repository.UserRepository;
import com.example.UserService.request.UserRequest;
import com.example.UserService.request.UserUpdateRequest;
import com.example.UserService.response.UserResponse;
import com.example.UserService.service.UserService;
import com.quickkart.common.exception.ApiException;
import com.quickkart.common.service.CommonCacheService;
import com.quickkart.resources.HttpCode;
import com.quickkart.resources.HttpStatus;
import com.quickkart.resources.Message;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@EnableConfigurationProperties(UserCacheProperties.class)
public class UserServiceImpl implements UserService {

    private static final int MAX_NAME_LENGTH = 120;
    private static final int MAX_EMAIL_LENGTH = 150;
    private static final int MAX_ROLE_LENGTH = 40;
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int PBKDF2_ITERATIONS = 65_536;
    private static final int PBKDF2_KEY_BITS = 256;
    private static final int SALT_BYTES = 16;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final UserRepository repository;
    private final CommonCacheService cacheService;
    private final UserCacheProperties cacheProperties;

    @Override
    @Transactional
    public UserResponse create(UserRequest req) {
        validateCreateRequest(req);
        String normalizedEmail = normalizeEmail(req.getEmail());
        ensureUniqueEmail(normalizedEmail, null);

        User user = User.builder()
                .name(req.getName().trim())
                .email(normalizedEmail)
                .passwordHash(hashPassword(req.getPassword()))
                .role(normalizeRole(req.getRole()))
                .active(Boolean.TRUE)
                .build();

        User saved = repository.save(user);
        UserResponse response = toResponse(saved);
        cacheService.put(cacheProperties.getItemCache(), saved.getId(), response);
        cacheService.clear(cacheProperties.getListCache());
        log.info("Saved user to PostgreSQL and cached id={} email={}", saved.getId(), saved.getEmail());
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> getAll() {
        return cacheService.getOrLoadList(
                cacheProperties.getListCache(),
                cacheProperties.getListKey(),
                () -> {
                    log.info("Cache MISS -> querying PostgreSQL for all users");
                    List<UserResponse> result = repository.findAll().stream()
                            .map(this::toResponse)
                            .collect(Collectors.toCollection(ArrayList::new));
                    log.debug("Fetched users from PostgreSQL count={}", result.size());
                    return result;
                });
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getById(Long id) {
        validateId(id);
        return cacheService.getOrLoad(
                cacheProperties.getItemCache(),
                id,
                UserResponse.class,
                () -> {
                    log.info("Cache MISS -> querying PostgreSQL for user id={}", id);
                    User user = findUserById(id);
                    log.debug("Found user in PostgreSQL id={} email={}", user.getId(), user.getEmail());
                    return toResponse(user);
                });
    }

    @Override
    @Transactional
    public UserResponse update(Long id, UserUpdateRequest req) {
        validateId(id);
        validateUpdateRequest(req);
        User user = findUserById(id);

        String normalizedEmail = normalizeEmail(req.getEmail());
        ensureUniqueEmail(normalizedEmail, id);

        user.setName(req.getName().trim());
        user.setEmail(normalizedEmail);
        if (req.getPassword() != null && !req.getPassword().isBlank()) {
            user.setPasswordHash(hashPassword(req.getPassword()));
        }
        if (req.getRole() != null && !req.getRole().isBlank()) {
            user.setRole(normalizeRole(req.getRole()));
        }
        if (req.getActive() != null) {
            user.setActive(req.getActive());
        }

        User updated = repository.save(user);
        logIfDisabled(updated);
        UserResponse response = toResponse(updated);
        cacheService.put(cacheProperties.getItemCache(), id, response);
        cacheService.clear(cacheProperties.getListCache());
        log.info("Updated user in PostgreSQL and refreshed cache id={} email={}", updated.getId(), updated.getEmail());
        return response;
    }

    @Override
    @Transactional
    public void delete(Long id) {
        validateId(id);
        User user = findUserById(id);
        repository.delete(user);
        cacheService.evict(cacheProperties.getItemCache(), id);
        cacheService.clear(cacheProperties.getListCache());
        log.info("Deleted user from PostgreSQL and evicted cache id={}", id);
    }

    private void validateId(Long id) {
        if (id == null || id <= 0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    HttpCode.BAD_REQUEST,
                    Message.BAD_REQUEST);
        }
    }

    private void validateCreateRequest(UserRequest req) {
        if (req == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, HttpCode.BAD_REQUEST, Message.BAD_REQUEST);
        }
        validateName(req.getName());
        validateEmail(req.getEmail());
        validatePassword(req.getPassword(), true);
        validateRole(req.getRole());
    }

    private void validateUpdateRequest(UserUpdateRequest req) {
        if (req == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, HttpCode.BAD_REQUEST, Message.BAD_REQUEST);
        }
        validateName(req.getName());
        validateEmail(req.getEmail());
        validatePassword(req.getPassword(), false);
        validateRole(req.getRole());
    }

    private void validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    HttpCode.VALIDATION_FAILED,
                    "User name must not be blank.");
        }
        if (name.trim().length() > MAX_NAME_LENGTH) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    HttpCode.VALIDATION_FAILED,
                    "User name must not exceed " + MAX_NAME_LENGTH + " characters.");
        }
    }

    private void validateEmail(String email) {
        if (email == null || email.isBlank()
                || email.trim().length() > MAX_EMAIL_LENGTH
                || !EMAIL_PATTERN.matcher(email.trim()).matches()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    HttpCode.INVALID_EMAIL,
                    Message.USER_INVALID_EMAIL + email);
        }
    }

    private void validatePassword(String password, boolean required) {
        if (password == null || password.isBlank()) {
            if (required) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        HttpCode.INVALID_PASSWORD,
                        Message.USER_INVALID_PASSWORD);
            }
            return;
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    HttpCode.INVALID_PASSWORD,
                    Message.USER_INVALID_PASSWORD);
        }
    }

    private void validateRole(String role) {
        if (role != null && role.trim().length() > MAX_ROLE_LENGTH) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    HttpCode.VALIDATION_FAILED,
                    "User role must not exceed " + MAX_ROLE_LENGTH + " characters.");
        }
    }

    private void ensureUniqueEmail(String email, Long excludeId) {
        boolean exists = excludeId == null
                ? repository.existsByEmailIgnoreCase(email)
                : repository.existsByEmailIgnoreCaseAndIdNot(email, excludeId);
        if (exists) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    HttpCode.USER_ALREADY_EXISTS,
                    Message.USER_ALREADY_EXISTS + email);
        }
    }

    private User findUserById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        HttpCode.USER_NOT_FOUND,
                        Message.USER_NOT_FOUND + id));
    }

    private void logIfDisabled(User user) {
        if (Boolean.FALSE.equals(user.getActive())) {
            log.warn("code={} id={} email={} msg={}",
                    HttpCode.ACCOUNT_DISABLED, user.getId(), user.getEmail(), Message.USER_ACCOUNT_DISABLED);
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeRole(String role) {
        if (role == null || role.isBlank()) {
            return "ROLE_USER";
        }
        return role.trim().toUpperCase(Locale.ROOT);
    }

    private String hashPassword(String rawPassword) {
        byte[] salt = new byte[SALT_BYTES];
        SECURE_RANDOM.nextBytes(salt);
        PBEKeySpec spec = new PBEKeySpec(rawPassword.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] hash = factory.generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(salt) + ":" + Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException | InvalidKeySpecException ex) {
            throw new IllegalStateException("Password hashing algorithm unavailable", ex);
        } finally {
            spec.clearPassword();
        }
    }

    private UserResponse toResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .role(user.getRole())
                .active(user.getActive())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }
}
