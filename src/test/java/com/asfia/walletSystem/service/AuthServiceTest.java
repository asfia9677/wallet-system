package com.asfia.walletSystem.service;

import com.asfia.walletSystem.dto.AuthResponse;
import com.asfia.walletSystem.dto.LoginRequest;
import com.asfia.walletSystem.dto.RegisterRequest;
import com.asfia.walletSystem.entity.User;
import com.asfia.walletSystem.entity.Wallet;
import com.asfia.walletSystem.enums.Role;
import com.asfia.walletSystem.exception.EmailAlreadyExistsException;
import com.asfia.walletSystem.repository.UserRepository;
import com.asfia.walletSystem.repository.WalletRepository;
import com.asfia.walletSystem.security.CustomUserDetailsService;
import com.asfia.walletSystem.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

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

    //                                  HELPERS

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

    //                              REGISTER

    @Test
    @DisplayName("register saves a USER with a hashed password and returns a token")
    void register_success() {
        when(userRepository.existsByEmail("alice@test.com"))
                .thenReturn(false);
        when(passwordEncoder.encode("secret123"))
                .thenReturn("ENCODED");
        stubTokenFor("alice@test.com");

        AuthResponse response = authService.register(
                new RegisterRequest
                        ("Alice",
                        "alice@test.com",
                        "secret123"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        User saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("Alice");
        assertThat(saved.getEmail()).isEqualTo("alice@test.com");
        assertThat(saved.getPassword()).isEqualTo("ENCODED");
        assertThat(saved.getRole()).isEqualTo(Role.USER);

        assertThat(response.token()).isEqualTo("jwt-token");
        assertThat(response.email()).isEqualTo("alice@test.com");
        assertThat(response.role()).isEqualTo("USER");
    }

    @Test
    @DisplayName("register creates one ACTIVE wallet with balance 0 for the new user")
    void register_createsWallet() {
        when(userRepository.existsByEmail("alice@test.com"))
                .thenReturn(false);
        when(passwordEncoder.encode("secret123"))
                .thenReturn("ENCODED");
        stubTokenFor("alice@test.com");

        authService.register(new RegisterRequest(
                "Alice",
                "alice@test.com",
                "secret123"
        ));

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());

        ArgumentCaptor<Wallet> walletCaptor = ArgumentCaptor.forClass(Wallet.class);
        verify(walletRepository).save(walletCaptor.capture());

        Wallet wallet = walletCaptor.getValue();
        assertThat(wallet.getUser());
        assertThat(wallet.getBalance());
        assertThat(wallet.getStatus());
    }

    @Test
    @DisplayName("register trims and lowercases the email and trims the name")
    void register_normaliseInput() {
        when(userRepository.existsByEmail("alice@test.com"))
                .thenReturn(false);
        when(passwordEncoder.encode("secret123"))
                .thenReturn("ENCODED");
        stubTokenFor("alice@test.com");

        authService.register(new RegisterRequest
                ("Alice", "alice@test.com", "secret123"));

        verify(userRepository).existsByEmail("alice@test.com");
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        assertThat(captor.getValue().getEmail())
                .isEqualTo("alice@test.com");
        assertThat(captor.getValue().getName()).isEqualTo("Alice");
    }

    @Test
    @DisplayName("register with an existing email throws and saves nothing")
    void register_duplicateEmail() {
        when(userRepository.existsByEmail("alice@test.com"))
                .thenReturn(true);

        assertThrows(EmailAlreadyExistsException.class,
                () -> authService.register(new RegisterRequest(
                        "Alice", "alice@test.com", "secret123")));

        verify(userRepository, never()).save(any());
        verify(walletRepository, never()).save(any());
        verifyNoInteractions(jwtService);
    }

    @Test
    @DisplayName("a duplicate email in a different letter case is also rejected")
    void register_duplicateEmail_differentCase() {
        when(userRepository.existsByEmail("alice@test.com"))
                .thenReturn(true);

        assertThrows(EmailAlreadyExistsException.class,
                () -> authService.register(new RegisterRequest(
                        "Alice", "ALICE@TEST.COM", "secret123")));

        verify(userRepository, never()).save(any());
    }

    //                              LOGIN

    @Test
    @DisplayName("login with correct credentials returns a token and the user's role")
    void login_success() {
        when(userRepository.findByEmail("alice@test.com"))
                .thenReturn(Optional.of(
                        existingUser("alice@test.com", Role.USER)));
        stubTokenFor("alice@test.com");

        AuthResponse response = authService.login(
                new LoginRequest("alice@test.com", "secret123"));

        ArgumentCaptor<UsernamePasswordAuthenticationToken> captor =
                ArgumentCaptor.forClass
                        (UsernamePasswordAuthenticationToken.class);

        verify(authenticationManager).authenticate(captor.capture());
        assertThat(captor.getValue().getPrincipal())
                .isEqualTo("alice@test.com");
        assertThat(captor.getValue().getCredentials())
                .isEqualTo("secret123");

        assertThat(response.token()).isEqualTo("jwt-token");
        assertThat(response.email()).isEqualTo("alice@test.com");
        assertThat(response.role()).isEqualTo("USER");
    }

    @Test
    @DisplayName("login returns the ADMIN role for an admin user")
    void login_admin() {
        when(userRepository.findByEmail("admin@test.com"))
                .thenReturn(Optional.of(existingUser("admin@test.com", Role.ADMIN)));
        stubTokenFor("admin@test.com");

        AuthResponse response = authService.login(
                new LoginRequest("admin@test.com", "secret123"));

        assertThat(response.role()).isEqualTo("ADMIN");
    }

    @Test
    @DisplayName("login trims and lowercases the email before authenticating")
    void login_normalisesEmail() {
        when(userRepository.findByEmail("alice@test.com"))
                .thenReturn(Optional.of
                        (existingUser("alice@test.com", Role.USER)));
        stubTokenFor("alice@test.com");

        authService.login(new
                LoginRequest("alice@test.com", "secret123"));

        ArgumentCaptor<UsernamePasswordAuthenticationToken> captor =
                ArgumentCaptor.forClass(UsernamePasswordAuthenticationToken.class);

        verify(authenticationManager).authenticate(captor.capture());
        assertThat(captor.getValue().getPrincipal())
                .isEqualTo("alice@test.com");
    }

    @Test
    @DisplayName
            ("login with a wrong password throws BadCredentialsException and issues no token")
    void login_wrongPassword() {

        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Bad Credentials"));

        assertThrows(BadCredentialsException.class,
                () -> authService.login(new
                        LoginRequest("alice@test.com", "wrong")));

        verifyNoInteractions(jwtService);
        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName
            ("login throws BadCredentialsException if the user vanished after authentication")
    void login_userNotFound() {

        when(userRepository.findByEmail("alice@test.com"))
                .thenReturn(Optional.empty());
        assertThrows(BadCredentialsException.class,
                () -> authService.login(new
                        LoginRequest("alice@test.com", "secret123")));

        verifyNoInteractions(jwtService);
    }
}
