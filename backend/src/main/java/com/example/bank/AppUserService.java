package com.example.bank;

import java.util.HashSet;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

@Service
public class AppUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {

    private final OidcUserService google = new OidcUserService();
    private final AppUserRepository users;

    public AppUserService(AppUserRepository users) {
        this.users = users;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest request) {
        OidcUser user = google.loadUser(request);
        if (!Boolean.TRUE.equals(user.getEmailVerified())) {
            throw denied();
        }
        AppUser appUser = users.findByEmailIgnoreCase(user.getEmail())
                .filter(AppUser::isEnabled)
                .orElseThrow(this::denied);

        var authorities = new HashSet<GrantedAuthority>(user.getAuthorities());
        authorities.add(new SimpleGrantedAuthority("ROLE_" + appUser.getRole()));
        return new DefaultOidcUser(authorities, user.getIdToken(), user.getUserInfo(), "email");
    }

    private OAuth2AuthenticationException denied() {
        return new OAuth2AuthenticationException(new OAuth2Error("access_denied"));
    }
}