package com.korvia.backend.dashboard;

import com.korvia.backend.common.CurrentUser;
import com.korvia.backend.dashboard.dto.DashboardResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

/** Indicadores do dashboard. Filtros opcionais: projectId e o período (from/to, datas ISO). */
@RestController
public class DashboardController {

    private final DashboardService dashboard;

    public DashboardController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping("/api/dashboard")
    public DashboardResponse summary(@AuthenticationPrincipal Jwt jwt,
                                     @RequestParam(required = false) UUID projectId,
                                     @RequestParam(required = false)
                                     @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                     @RequestParam(required = false)
                                     @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return dashboard.summary(CurrentUser.from(jwt), projectId, from, to);
    }
}
