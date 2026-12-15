package com.learning.ExpenseTracker.service;

import com.learning.ExpenseTracker.dto.AuthResponse;
import com.learning.ExpenseTracker.dto.LoginRequest;
import com.learning.ExpenseTracker.dto.RegisterRequest;
import com.learning.ExpenseTracker.entity.User;
import com.learning.ExpenseTracker.exception.InvalidCredentialsException;
import com.learning.ExpenseTracker.exception.UserAlreadyExistsException;
import com.learning.ExpenseTracker.repository.UserRepository;
import com.learning.ExpenseTracker.security.CustomUserDetails;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class UserService {

    private static final Logger logger =
            LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public UserService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtService jwtService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    // Usernames are case-insensitive: stored and compared in lower case.
    static String normalizeUsername(String username) {
        return username == null ? null : username.trim().toLowerCase(Locale.ROOT);
    }

    // Register User
    public void register(RegisterRequest request) {

        String username = normalizeUsername(request.getUsername());

        logger.info("Registering user: {}", username);

        if (userRepository.findByUsername(username).isPresent()) {
            throw new UserAlreadyExistsException("Username already exists.");
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole("USER");

        try {
            // Flush now so a concurrent duplicate surfaces here, not at commit time.
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new UserAlreadyExistsException("Username already exists.");
        }

        logger.info("User '{}' registered successfully.", username);
    }

    // Login User
    public AuthResponse login(LoginRequest request) {

        String username = normalizeUsername(request.getUsername());

        logger.info("Login attempt for user: {}", username);

        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            username,
                            request.getPassword()
                    )
            );
        } catch (AuthenticationException e) {
            logger.warn("Invalid login attempt for user '{}'", username);
            throw new InvalidCredentialsException("Invalid username or password.");
        }

        User user = userRepository.findByUsername(username)
                .orElseThrow(() ->
                        new InvalidCredentialsException("Invalid username or password."));

        return new AuthResponse(jwtService.generateToken(new CustomUserDetails(user)));
    }
}
