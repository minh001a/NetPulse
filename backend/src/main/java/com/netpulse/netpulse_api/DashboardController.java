
package com.netpulse.netpulse_api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.netpulse.netpulse_api.dto.DashboardSummaryResponse;
import com.netpulse.netpulse_api.service.DashboardService;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    // Inject the dashboard service.
    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    // GET: Retrieve dashboard statistics.
    @GetMapping("/summary")
    public DashboardSummaryResponse getDashboardSummary() {

        // Calculate and return dashboard statistics.
        return dashboardService.getDashboardSummary();
    }
}












