package pl.vistula.booking.analytics;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.vistula.booking.analytics.AnalyticsService.UtilizationReport;

@RestController
@RequestMapping("/api/analytics")
@SecurityRequirement(name = "bearerAuth")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/utilization")
    public UtilizationReport utilization(
            @RequestParam(required = false, defaultValue = "1") int minUnits) {
        return analyticsService.getUtilizationReport(minUnits);
    }
}
