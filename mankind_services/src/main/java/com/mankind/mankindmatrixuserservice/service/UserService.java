package com.mankind.mankindmatrixuserservice.service;
import org.springframework.transaction.annotation.Transactional;

import com.mankind.api.user.dto.AuthRequest;
import com.mankind.api.user.dto.AuthResponse;
import com.mankind.api.user.dto.ResetPasswordRequest;
import com.mankind.api.user.dto.UpdateUserDTO;
import com.mankind.api.user.dto.UserDTO;
import com.mankind.api.user.dto.UserRegistrationDTO;
import com.mankind.mankindmatrixuserservice.exception.UserNotFoundException;
import com.mankind.mankindmatrixuserservice.mapper.UserMapper;
import com.mankind.mankindmatrixuserservice.mapper.UserRegistrationMapper;
import com.mankind.mankindmatrixuserservice.mapper.UserUpdateMapper;
import com.mankind.api.user.enums.Role;
import com.mankind.mankindmatrixuserservice.model.User;
import com.mankind.mankindmatrixuserservice.repository.UserRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Service
public class UserService {

    private static final Logger logger = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final UserRegistrationMapper userRegistrationMapper;
    private final UserUpdateMapper userUpdateMapper;
    private final KeycloakAdminClientService kcAdmin;
    private final KeycloakTokenService tokenService;
    private final PasswordValidationService passwordValidationService;
    private final UserContextService userContextService;

    @Autowired
    public UserService(UserRepository userRepository, UserMapper userMapper, UserRegistrationMapper userRegistrationMapper, UserUpdateMapper userUpdateMapper, KeycloakAdminClientService kcAdmin, KeycloakTokenService tokenService, PasswordValidationService passwordValidationService, UserContextService userContextService) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
        this.userRegistrationMapper = userRegistrationMapper;
        this.userUpdateMapper = userUpdateMapper;
        this.kcAdmin = kcAdmin;
        this.tokenService = tokenService;
        this.passwordValidationService = passwordValidationService;
        this.userContextService = userContextService;
    }

    @Transactional
    public UserDTO register(UserRegistrationDTO registrationDTO) {
        // Validate password strength
        passwordValidationService.validatePassword(registrationDTO.getPassword());

        if (userRepository.existsByUsername(registrationDTO.getUsername())) {
            throw new DataIntegrityViolationException("Username already in use");
        }
        if (userRepository.existsByEmail(registrationDTO.getEmail())) {
            throw new DataIntegrityViolationException("Email already in use");
        }

        // Create user in Keycloak first
        String keycloakId = kcAdmin.createUser(
                registrationDTO.getUsername(),
                registrationDTO.getEmail(),
                registrationDTO.getPassword(),
                registrationDTO.getFirstName(),
                registrationDTO.getLastName(),
                registrationDTO.getCustomAttributes()
        );

        // Create user in local database (without password)
        User user = userRegistrationMapper.toEntity(registrationDTO);
        user.setKeycloakId(keycloakId);
        user.setRole(Role.USER); // default role
        user.setActive(true);
        
        return userMapper.toDto(userRepository.save(user));
    }

    public Mono<AuthResponse> authenticate(AuthRequest creds) {
        return tokenService.getToken(creds.getUsername(), creds.getPassword())
            .map(tokenResponse -> {
                if (tokenResponse == null || tokenResponse.getAccessToken() == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
                }
                return new AuthResponse(
                    tokenResponse.getAccessToken(),
                    tokenResponse.getRefreshToken(),
                    tokenResponse.getExpiresIn()
                );
            });
    }

    /**
     * Revoke the refresh token at Keycloak (logout)
     */
    public Mono<Void> logout(String refreshToken) {
        return tokenService.revokeRefreshToken(refreshToken);
    }

    /**
     * Reset a user's password in Keycloak.
     *
     * @param request reset password request containing username, new password, and optional temporary flag
     */
    public void resetPassword(ResetPasswordRequest request) {
        if (request.getUsername() == null || request.getUsername().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username is required");
        }
        passwordValidationService.validatePassword(request.getNewPassword());
        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new UserNotFoundException("User with username " + request.getUsername() + " not found"));
        boolean temporary = request.getTemporary() != null && request.getTemporary();
        kcAdmin.resetPassword(user.getKeycloakId(), request.getNewPassword(), temporary);
    }

    @Transactional(readOnly = true)
    public UserDTO getUserById(Long id) {
        return userRepository.findById(id)
                .map(userMapper::toDto)
                .orElseThrow(() -> new UserNotFoundException("User with ID " + id + " not found"));
    }

    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Page<UserDTO> getAllUsers(Pageable pageable) {
        return userRepository.findAll(pageable)
                .map(userMapper::toDto);
    }

    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public List<UserDTO> getUsersByIds(List<Long> userIds) {
        return userRepository.findAllById(userIds).stream()
                .map(userMapper::toDto)
                .toList();
    }

    /**
     * Update user with UpdateUserDTO (used by API)
     */
    @Transactional
    public UpdateUserDTO updateUser(Long id, UpdateUserDTO updateUserDTO) {
        User existingUser = userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException("User with ID " + id + " not found"));

        boolean updateKeycloak = false;
        String newFirstName = existingUser.getFirstName();
        String newLastName = existingUser.getLastName();
        String newEmail = existingUser.getEmail();

        // Update fields that are allowed to be updated via API
        if (updateUserDTO.getFirstName() != null) {
            existingUser.setFirstName(updateUserDTO.getFirstName());
            newFirstName = updateUserDTO.getFirstName();
            updateKeycloak = true;
        }
        if (updateUserDTO.getLastName() != null) {
            existingUser.setLastName(updateUserDTO.getLastName());
            newLastName = updateUserDTO.getLastName();
            updateKeycloak = true;
        }
        if (updateUserDTO.getEmail() != null && !updateUserDTO.getEmail().equals(existingUser.getEmail())) {
            if (userRepository.existsByEmail(updateUserDTO.getEmail())) {
                throw new DataIntegrityViolationException("Email already in use");
            }
            existingUser.setEmail(updateUserDTO.getEmail());
            newEmail = updateUserDTO.getEmail();
            updateKeycloak = true;
        }

        // Update username if provided and different
        if (updateUserDTO.getUsername() != null && !updateUserDTO.getUsername().equals(existingUser.getUsername())) {
            if (userRepository.existsByUsername(updateUserDTO.getUsername())) {
                throw new DataIntegrityViolationException("Username already in use");
            }
            existingUser.setUsername(updateUserDTO.getUsername());
            updateKeycloak = true;
        }

        // Only administrators may change user roles.
        if (updateUserDTO.getRole() != null
                && updateUserDTO.getRole() != existingUser.getRole()) {
            if (!userContextService.isAdmin()) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Only administrators can change user roles"
                );
            }
            existingUser.setRole(updateUserDTO.getRole());
            updateKeycloak = true;
        }

        // Update custom attributes if provided
        if (updateUserDTO.getCustomAttributes() != null && !updateUserDTO.getCustomAttributes().isEmpty()) {
            existingUser.setCustomAttributes(updateUserDTO.getCustomAttributes());
            updateKeycloak = true;
        }

        // Only update profilePictureUrl if present in the DTO
        if (updateUserDTO.getProfilePictureUrl() != null) {
            existingUser.setProfilePictureUrl(updateUserDTO.getProfilePictureUrl());
        }

        User savedUser = userRepository.save(existingUser);

        // Update Keycloak if needed
        if (updateKeycloak) {
            kcAdmin.updateUserProfile(existingUser.getKeycloakId(), newFirstName, newLastName, newEmail);
        }

        return userUpdateMapper.toDto(savedUser);
    }
}
