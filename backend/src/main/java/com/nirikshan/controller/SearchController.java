package com.nirikshan.controller;

import com.nirikshan.dto.ProjectPageResponse;
import com.nirikshan.dto.ProjectSummaryDto;
import com.nirikshan.search.ProjectSearchService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST Endpoint for advanced project search with server-side jurisdiction protection.
 */
@RestController
@RequestMapping("/projects/search")
public class SearchController {

    private final ProjectSearchService searchService;

    @Autowired
    public SearchController(ProjectSearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER')")
    public ResponseEntity<ProjectPageResponse<ProjectSummaryDto>> searchProjects(
            Authentication authentication,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String district,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String workCategory,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        ProjectSearchService.SearchCriteria criteria = new ProjectSearchService.SearchCriteria(
                keyword, district, state, workCategory, status, page, size
        );

        ProjectPageResponse<ProjectSummaryDto> results = searchService.searchProjects(criteria, authentication);
        return ResponseEntity.ok(results);
    }
}
