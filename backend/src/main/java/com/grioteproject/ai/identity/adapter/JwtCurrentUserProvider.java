package com.grioteproject.ai.identity.adapter;

import com.grioteproject.ai.identity.CurrentUser;
import com.grioteproject.ai.identity.CurrentUserProvider;
import com.grioteproject.ai.identity.UnauthenticatedException;
import com.grioteproject.ai.identity.port.UserDirectory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
class JwtCurrentUserProvider implements CurrentUserProvider {

    private final UserDirectory directory;

    JwtCurrentUserProvider(UserDirectory directory) {
        this.directory = directory;
    }

    @Override
    public CurrentUser current() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken token)) {
            throw new UnauthenticatedException();
        }
        String subject = token.getToken().getSubject();
        if (subject == null || subject.isBlank()) {
            throw new UnauthenticatedException();
        }
        return new CurrentUser(directory.idOf(subject), subject);
    }
}
