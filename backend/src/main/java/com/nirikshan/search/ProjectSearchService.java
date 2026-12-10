package com.nirikshan.search;

import com.nirikshan.dto.ProjectPageResponse;
import com.nirikshan.dto.ProjectSummaryDto;
import com.nirikshan.service.ProjectDossierService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

/**
 * Service orchestrating advanced multi-criteria project search with strictly enforced
 * server-side geographic jurisdiction scoping.
 */
@Service
public class ProjectSearchService {

    private final ProjectDossierService projectDossierService;

    @Autowired
    public ProjectSearchService(ProjectDossierService projectDossierService) {
        this.projectDossierService = projectDossierService;
    }

    public record SearchCriteria(
            String keyword,
            String district,
            String state,
            String workCategory,
            String status,
            int page,
            int size
    ) {}

    public ProjectPageResponse<ProjectSummaryDto> searchProjects(SearchCriteria criteria, Authentication authentication) {
        return projectDossierService.listProjects(
                criteria.page(),
                criteria.size(),
                criteria.keyword(),
                criteria.district(),
                criteria.state(),
                criteria.status(),
                criteria.workCategory(),
                null,
                authentication
        );
    }
}
