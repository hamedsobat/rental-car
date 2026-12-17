package com.hamedsobat.carrental.controller;

import com.hamedsobat.carrental.dto.response.AuditEventResponse;
import com.hamedsobat.carrental.service.AuditService;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/audit")
@PreAuthorize("hasRole('OPERATOR')")
public class AuditController {
    @Autowired
    private AuditService auditService;

    @GetMapping
    public List<AuditEventResponse> listRecent() {
        return auditService.listRecent();
    }
}
