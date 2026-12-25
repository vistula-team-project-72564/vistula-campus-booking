package pl.vistula.booking;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import pl.vistula.booking.auth.JwtService;
import pl.vistula.booking.user.AppUser;
import pl.vistula.booking.user.Role;

class JwtServiceTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void issuesAndVerifiesValidToken() throws Exception {
        JwtService jwt = new JwtService("test-secret-minimum-32-bytes-long-value", 3600, mapper);
        AppUser user = new AppUser("student74378", "hash", "Moemen", "74378", Role.STUDENT);

        String token = jwt.issueToken(user);
        var claims = jwt.parseAndVerify(token);

        assertThat(claims).isPresent();
        assertThat(claims.get().username()).isEqualTo("student74378");
        assertThat(claims.get().role()).isEqualTo(Role.STUDENT);
        assertThat(claims.get().studentId()).isEqualTo("74378");
    }

    @Test
    void rejectsTamperedOrExpiredTokens() {
        JwtService jwt = new JwtService("test-secret-minimum-32-bytes-long-value", 3600, mapper);
        AppUser user = new AppUser("admin", "hash", "Admin", "STAFF-01", Role.ADMIN);
        String valid = jwt.issueToken(user);
        String tampered = valid.substring(0, valid.length() - 4) + "AAAA";

        assertThat(jwt.parseAndVerify(tampered)).isEmpty();

        JwtService expiredJwt = new JwtService("test-secret-minimum-32-bytes-long-value", -10, mapper);
        String expired = expiredJwt.issueToken(user);
        assertThat(expiredJwt.parseAndVerify(expired)).isEmpty();
    }
}
