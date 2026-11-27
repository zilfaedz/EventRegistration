package com.cubetech.eventregistration.service;

import com.cubetech.eventregistration.dto.ApiDtos.*;
import com.cubetech.eventregistration.entity.StaffUser;
import com.cubetech.eventregistration.repository.StaffRepository;
import com.cubetech.eventregistration.security.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StaffService {
    private final StaffRepository staff;
    private final PasswordEncoder passwords;
    private final StaffTokens tokens;
    private final String unknownUserHash;

    public StaffService(StaffRepository staff, PasswordEncoder passwords, StaffTokens tokens) {
        this.staff = staff;
        this.passwords = passwords;
        this.tokens = tokens;
        this.unknownUserHash = passwords.encode(UUID.randomUUID().toString());
    }

    public LoginResponse login(LoginRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw invalidLogin();
        }
        var match = staff.findByUsername(request.username().strip().toLowerCase(Locale.ROOT));
        String hash = match.map(StaffUser::getPasswordHash).orElse(unknownUserHash);
        if (!passwords.matches(request.password(), hash) || match.isEmpty()) {
            throw invalidLogin();
        }
        StaffUser user = match.get();
        return new LoginResponse(tokens.issue(new StaffPrincipal(user.getId(), user.getUsername())), identity(user));
    }

    public StaffIdentity identity(StaffPrincipal principal) {
        return staff.findById(principal.id()).map(StaffService::identity).orElseThrow(StaffService::invalidLogin);
    }

    private static StaffIdentity identity(StaffUser user) {
        return new StaffIdentity(user.getId(), user.getName(), user.getUsername());
    }

    private static RequestFailure invalidLogin() {
        return new RequestFailure(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Username or password is incorrect.");
    }
}
