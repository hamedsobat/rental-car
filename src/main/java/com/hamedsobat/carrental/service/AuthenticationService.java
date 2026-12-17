package com.hamedsobat.carrental.service;

import com.hamedsobat.carrental.dto.request.LoginRequest;
import com.hamedsobat.carrental.dto.response.LoginResponse;
import com.hamedsobat.carrental.dto.response.UserResponse;
import com.hamedsobat.carrental.exception.InvalidCredentialsException;
import com.hamedsobat.carrental.repository.UserAccountRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name = "app.auth.mode", havingValue = "password")
public class AuthenticationService {
    @Autowired
    private UserAccountRepository userAccountRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtEncoder jwtEncoder;
    @Autowired
    private Clock clock;
    @Value("${app.auth.issuer}")
    private String issuer;

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest login) {
        var user = userAccountRepository.findByEmail(login.email().toLowerCase(Locale.ROOT))
                .orElseThrow(InvalidCredentialsException::new);
        if (!passwordEncoder.matches(login.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        Instant now = clock.instant();
        var claims = JwtClaimsSet.builder().issuer(issuer).subject(user.getId())
                .issuedAt(now).expiresAt(now.plus(2, ChronoUnit.HOURS))
                .claim("name", user.getName()).claim("roles", List.of(user.getRole())).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new LoginResponse(token, new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole()));
    }
}
