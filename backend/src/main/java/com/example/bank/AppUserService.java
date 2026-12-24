package com.example.bank;

import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;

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
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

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
                .map(existing -> {
                    if (!existing.isEnabled()) {
                        throw denied();
                    }
                    return existing;
                })
                .orElseGet(() -> registerCustomer(user.getEmail()));

        var authorities = new HashSet<GrantedAuthority>(user.getAuthorities());
        authorities.add(new SimpleGrantedAuthority("ROLE_" + appUser.getRole()));
        return new DefaultOidcUser(authorities, user.getIdToken(), user.getUserInfo(), "email");
    }

    private AppUser registerCustomer(String email) {
        AppUser customer = new AppUser();
        customer.setEmail(email);
        customer.setRole(AppUser.Role.CUSTOMER);
        customer.setEnabled(true);
        return users.save(customer);
    }

    public List<AppUser> listUsers() {
        return users.findAll();
    }

    public AppUser createEmployee(String email, AppUser.Role role) {
        if (role == AppUser.Role.ADMIN || role == AppUser.Role.CUSTOMER) {
            throw new IllegalArgumentException("Only TELLER and MANAGER can be created through this endpoint");
        }
        if (users.findByEmailIgnoreCase(email).isPresent()) {
            throw new IllegalArgumentException("A user with this email already exists");
        }
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setRole(role);
        user.setEnabled(true);
        return users.save(user);
    }

    public AppUser updateRole(Long id, AppUser.Role role) {
        if (role == AppUser.Role.ADMIN || role == AppUser.Role.CUSTOMER) {
            throw new IllegalArgumentException("ADMIN and CUSTOMER roles are not assignable through this endpoint");
        }
        AppUser user = users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        user.setRole(role);
        return users.save(user);
    }

    public AppUser updateEnabled(Long id, boolean enabled) {
        AppUser user = users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        user.setEnabled(enabled);
        return users.save(user);
    }

    private OAuth2AuthenticationException denied() {
        return new OAuth2AuthenticationException(new OAuth2Error("access_denied"));
    }
}
