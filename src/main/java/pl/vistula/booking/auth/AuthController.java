package pl.vistula.booking.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.vistula.booking.error.ConflictException;
import pl.vistula.booking.user.AppUser;
import pl.vistula.booking.user.AppUserRepository;
import pl.vistula.booking.user.Role;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthController(
            AppUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        AppUser user = userRepository.findByUsernameIgnoreCase(request.username().trim())
                .orElseThrow(() -> new BadCredentialsException("Invalid username or password"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid username or password");
        }
        return new AuthResponse(jwtService.issueToken(user), UserSummary.from(user));
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        String username = request.username().trim().toLowerCase();
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new ConflictException("Username already exists: " + username);
        }
        AppUser saved = userRepository.save(new AppUser(
                username,
                passwordEncoder.encode(request.password()),
                request.fullName().trim(),
                request.studentId().trim(),
                Role.STUDENT
        ));
        return new AuthResponse(jwtService.issueToken(saved), UserSummary.from(saved));
    }

    @GetMapping("/me")
    public UserSummary me(@AuthenticationPrincipal JwtService.JwtClaims claims) {
        AppUser user = userRepository.findById(claims.userId())
                .orElseThrow(() -> new BadCredentialsException("Account no longer exists"));
        return UserSummary.from(user);
    }

    public record LoginRequest(
            @NotBlank(message = "Username is required") String username,
            @NotBlank(message = "Password is required") String password
    ) {
    }

    public record RegisterRequest(
            @NotBlank @Size(min = 3, max = 60) String username,
            @NotBlank @Size(min = 6, max = 80) String password,
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Size(max = 30) String studentId
    ) {
    }

    public record UserSummary(Long id, String username, String fullName, String studentId, Role role) {
        public static UserSummary from(AppUser u) {
            return new UserSummary(u.getId(), u.getUsername(), u.getFullName(), u.getStudentId(), u.getRole());
        }
    }

    public record AuthResponse(String token, UserSummary user) {
    }
}
