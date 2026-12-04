package com.orders.service;

import com.orders.common.ApiException;
import com.orders.common.ResponseCodeEnum;
import com.orders.controller.dto.RegisterUserRequest;
import com.orders.entity.UserEntity;
import com.orders.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Business logic for the {@code users} table; the only class that uses {@link UserRepository}.
 */
@Service
public class UserService {

    static final int NAME_MAX_LENGTH = 100;
    static final int EMAIL_MAX_LENGTH = 255;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+?[0-9]{7,15}$");

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * Registers a new ACTIVE user. Email is trimmed and lower-cased; a blank phone is stored as null.
     *
     * @throws ApiException INVALID_REQUEST, EMAIL_ALREADY_REGISTERED or PHONE_ALREADY_REGISTERED
     */
    @Transactional
    public UserEntity registerNewUser(RegisterUserRequest request) {
        validateRegisterUserRequest(request);

        UserEntity user = new UserEntity(request.getName().trim(), normaliseEmail(request.getEmail()),
                normalisePhone(request.getPhone()));
        return userRepository.save(user);
    }

    /** Validates a registration request without side effects; checks run on the normalised email/phone. */
    void validateRegisterUserRequest(RegisterUserRequest request) {
        if (request == null) {
            throw invalid("Request body is required");
        }
        String name = request.getName();
        if (name == null || name.isBlank()) {
            throw invalid("name is required");
        }
        if (name.trim().length() > NAME_MAX_LENGTH) {
            throw invalid("name must be at most " + NAME_MAX_LENGTH + " characters");
        }

        String email = normaliseEmail(request.getEmail());
        if (email == null) {
            throw invalid("email is required");
        }
        if (email.length() > EMAIL_MAX_LENGTH || !EMAIL_PATTERN.matcher(email).matches()) {
            throw invalid("email is not a valid email address");
        }

        String phone = normalisePhone(request.getPhone());
        if (phone != null && !PHONE_PATTERN.matcher(phone).matches()) {
            throw invalid("phone must be 7-15 digits with an optional leading '+'");
        }

        if (userRepository.existsByEmail(email)) {
            throw new ApiException(ResponseCodeEnum.EMAIL_ALREADY_REGISTERED, "email is already registered");
        }
        if (phone != null && userRepository.existsByPhone(phone)) {
            throw new ApiException(ResponseCodeEnum.PHONE_ALREADY_REGISTERED, "phone is already registered");
        }
    }

    /**
     * @throws ApiException USER_NOT_FOUND
     */
    @Transactional(readOnly = true)
    public UserEntity getUserById(Long userId) {
        return userRepository.findById(userId).orElseThrow(() -> userNotFound(userId));
    }

    private static String normaliseEmail(String email) {
        return email == null || email.isBlank() ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalisePhone(String phone) {
        return phone == null || phone.isBlank() ? null : phone.trim();
    }

    private static ApiException invalid(String message) {
        return new ApiException(ResponseCodeEnum.INVALID_REQUEST, message);
    }

    private static ApiException userNotFound(Long userId) {
        return new ApiException(ResponseCodeEnum.USER_NOT_FOUND, "User not found: " + userId);
    }
}
