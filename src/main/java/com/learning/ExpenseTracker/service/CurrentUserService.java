package com.learning.ExpenseTracker.service;

import com.learning.ExpenseTracker.entity.User;
import com.learning.ExpenseTracker.exception.UserNotFoundException;
import com.learning.ExpenseTracker.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Resolves the authenticated user for the income, budget and dashboard services. */
@Component
public class CurrentUserService {

    private final UserRepository userRepository;

    public CurrentUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User getCurrentUser() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new UserNotFoundException("Authentication required.");
        }

        return userRepository.findByUsername(authentication.getName())
                .orElseThrow(() ->
                        new UserNotFoundException("Authenticated user no longer exists."));
    }
}
