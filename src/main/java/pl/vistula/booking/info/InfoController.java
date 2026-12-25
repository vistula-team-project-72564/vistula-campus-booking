package pl.vistula.booking.info;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class InfoController {

    private final String version;

    public InfoController(@Value("${app.version:1.0.0}") String version) {
        this.version = version;
    }

    @GetMapping("/api/info")
    public Map<String, Object> info() {
        return Map.of(
                "applicationName", "Vistula Campus Room & Equipment Booking Portal",
                "course", "Team Project - IT",
                "teamStudentIds", new String[]{"74378", "72564"},
                "version", version,
                "status", "UP"
        );
    }
}
