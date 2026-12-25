package pl.vistula.booking;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@OpenAPIDefinition(
        info = @Info(
                title = "Vistula Campus Room & Equipment Booking API",
                version = "1.0.0",
                description = "Team Project - IT Shared Semester Project (Students 74378 & 72564)"
        )
)
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT"
)
public class CampusBookingApplication {

    public static void main(String[] args) {
        SpringApplication.run(CampusBookingApplication.class, args);
    }
}
