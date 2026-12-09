package com.smartplan.backend.auth;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Zamienia token JWT zalogowanego użytkownika na konto z bazy. */
@Service
public class CurrentUserService {
    private final UserRepository users;

    public CurrentUserService(UserRepository users) {
        this.users = users;
    }

    public Long userId(Jwt jwt) {
        try {
            return Long.valueOf(jwt.getSubject());
        } catch (RuntimeException e) {
            // np. stary token z identyfikatorem UUID
            throw sessionExpired();
        }
    }

    public UserEntity user(Jwt jwt) {
        return users.findById(userId(jwt)).orElseThrow(this::sessionExpired);
    }

    private ResponseStatusException sessionExpired() {
        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED, "Sesja wygasła. Zaloguj się ponownie.");
    }
}
