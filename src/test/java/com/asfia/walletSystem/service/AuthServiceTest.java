package com.asfia.walletSystem.service;

import com.asfia.walletSystem.entity.User;
import com.asfia.walletSystem.enums.Role;
import com.asfia.walletSystem.repository.UserRepository;
import com.asfia.walletSystem.repository.WalletRepository;
import com.asfia.walletSystem.security.CustomUserDetailsService;
import com.asfia.walletSystem.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private WalletRepository walletRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private CustomUserDetailsService userDetailsService;
    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    private UserDetails userDetails;

    @BeforeEach
    void setUp() {
        userDetails = mock(UserDetails.class);
    }

    private void stubTokenFor(String email) {
        when(userDetailsService.loadUserByUsername(email))
                .thenReturn(userDetails);
        when(jwtService.generateToken(userDetails))
                .thenReturn("jwt-token");
    }

    private User existingUser(String email, Role role) {

        User u = new com.asfia.walletSystem.entity.User();
        u.setName("Alice");
        u.setEmail(email);
        u.setPassword("ENCODED");
        u.setRole(role);
        return u;
    }
}
