package com.grid07.service;

import com.grid07.dto.request.CreateUserRequest;
import com.grid07.dto.response.UserResponse;
import com.grid07.entity.User;
import com.grid07.exception.DuplicateResourceException;
import com.grid07.exception.ResourceNotFoundException;
import com.grid07.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;

    @Transactional
    public UserResponse createUser(CreateUserRequest req) {
        if (userRepository.existsByUsername(req.username())) {
            throw new DuplicateResourceException("Username '" + req.username() + "' is already taken.");
        }
        User user = User.builder()
                .username(req.username())
                .isPremium(req.isPremium() != null ? req.isPremium() : false)
                .build();
        user = userRepository.save(user);
        log.info("Created user id={} username={}", user.getId(), user.getUsername());
        return toResponse(user);
    }

    @Transactional(readOnly = true)
    public UserResponse getUser(Long id) {
        return toResponse(findOrThrow(id));
    }

    @Transactional(readOnly = true)
    public User findOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }

    private UserResponse toResponse(User u) {
        return new UserResponse(u.getId(), u.getUsername(), u.getIsPremium());
    }
}
