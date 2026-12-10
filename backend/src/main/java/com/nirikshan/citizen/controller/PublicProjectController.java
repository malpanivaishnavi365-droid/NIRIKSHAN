package com.nirikshan.citizen.controller;

import com.nirikshan.citizen.dto.CitizenDtos.PublicProjectSummaryDto;
import com.nirikshan.citizen.service.PublicProjectService;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Public read-only transparency endpoints for MPLADS project information.
 * Never exposes internal VPS, DCI, AI alerts, or confidential reviewer remarks.
 */
@RestController
@RequestMapping("/public/projects")
public class PublicProjectController {

    private final PublicProjectService publicProjectService;

    public PublicProjectController(PublicProjectService publicProjectService) {
        this.publicProjectService = publicProjectService;
    }

    @GetMapping
    public ResponseEntity<Page<PublicProjectSummaryDto>> listPublicProjects(
            @RequestParam(required = false) String district,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return ResponseEntity.ok(
                publicProjectService.listPublicProjects(district, category, status, search, page, size)
        );
    }

    @GetMapping("/{projectId}")
    public ResponseEntity<PublicProjectSummaryDto> getPublicProject(@PathVariable UUID projectId) {
        return ResponseEntity.ok(publicProjectService.getPublicProject(projectId));
    }
}
