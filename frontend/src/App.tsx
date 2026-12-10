import React, { useState, useEffect, Suspense, lazy } from 'react';
import { Navbar, NavigationTab } from './components/Navbar';
import { useActiveUser, getTabsForRole } from './hooks/useActiveUser';
import { GuestDashboard } from './pages/dashboards/GuestDashboard';
import { AdminDashboard } from './pages/dashboards/AdminDashboard';
import { AnalystDashboard } from './pages/dashboards/AnalystDashboard';
import { ReviewerDashboard } from './pages/dashboards/ReviewerDashboard';
import { InspectorDashboard } from './pages/dashboards/InspectorDashboard';

// Route-level code splitting for secondary heavy pages (Map / Analytics / Dossier)
const ProjectListPage = lazy(() =>
  import('./pages/ProjectListPage').then((m) => ({ default: m.ProjectListPage }))
);
const ProjectDetailPage = lazy(() =>
  import('./pages/ProjectDetailPage').then((m) => ({ default: m.ProjectDetailPage }))
);
const PublicProjectListPage = lazy(() =>
  import('./pages/PublicProjectListPage').then((m) => ({ default: m.PublicProjectListPage }))
);
const PublicProjectDetailPage = lazy(() =>
  import('./pages/PublicProjectDetailPage').then((m) => ({ default: m.PublicProjectDetailPage }))
);
const ProjectMapPage = lazy(() =>
  import('./pages/ProjectMapPage').then((m) => ({ default: m.ProjectMapPage }))
);
const AnalyticsPage = lazy(() =>
  import('./pages/AnalyticsPage').then((m) => ({ default: m.AnalyticsPage }))
);
const JanAavashyaktaPage = lazy(() =>
  import('./pages/JanAavashyaktaPage').then((m) => ({ default: m.JanAavashyaktaPage }))
);
const CitizenObservationsPage = lazy(() =>
  import('./pages/CitizenObservationsPage').then((m) => ({ default: m.CitizenObservationsPage }))
);
const ReviewerCitizenQueuePage = lazy(() =>
  import('./pages/ReviewerCitizenQueuePage').then((m) => ({ default: m.ReviewerCitizenQueuePage }))
);
const GovernmentLoginPage = lazy(() =>
  import('./pages/GovernmentLoginPage').then((m) => ({ default: m.GovernmentLoginPage }))
);
const ObservabilityPage = lazy(() =>
  import('./pages/ObservabilityPage').then((m) => ({ default: m.ObservabilityPage }))
);

const PageLoader: React.FC = () => (
  <div className="flex items-center justify-center py-20 text-xs text-[#5B635D]">
    <div className="animate-pulse flex items-center space-x-2">
      <div className="h-2.5 w-2.5 rounded-full bg-[#315B48]" />
      <span>Loading view...</span>
    </div>
  </div>
);

// Safe helper to synchronize URL query parameters without reloading
const updateUrlParams = (tab: NavigationTab, projId: string | null, cat?: string) => {
  try {
    const url = new URL(window.location.href);
    url.searchParams.set('tab', tab);
    if (projId) {
      url.searchParams.set('project', projId);
    } else {
      url.searchParams.delete('project');
    }
    if (cat && cat !== 'ALL') {
      url.searchParams.set('category', cat);
    } else {
      url.searchParams.delete('category');
    }
    window.history.replaceState({}, '', url.toString());
  } catch {
    // Ignore in non-browser or test environments
  }
};

export const App: React.FC = () => {
  const user = useActiveUser();
  const allowedTabs = getTabsForRole(user.role);

  // Initialize navigation state from URL query parameters if present
  const [currentTab, setCurrentTab] = useState<NavigationTab>(() => {
    try {
      const params = new URLSearchParams(window.location.search);
      const tabParam = params.get('tab') as NavigationTab;
      if (tabParam && ['dashboard', 'projects', 'map', 'analytics', 'detail', 'jan_aavashyakta', 'observations', 'citizen_queue', 'gov_login', 'observability'].includes(tabParam)) {
        return tabParam;
      }
    } catch {
      // ignore
    }
    return 'dashboard';
  });

  const [selectedProjectId, setSelectedProjectId] = useState<string | null>(() => {
    try {
      const params = new URLSearchParams(window.location.search);
      return params.get('project') || null;
    } catch {
      return null;
    }
  });

  const [publicCategory, setPublicCategory] = useState<string>(() => {
    try {
      const params = new URLSearchParams(window.location.search);
      return (params.get('category') || 'ALL').toUpperCase();
    } catch {
      return 'ALL';
    }
  });

  const [publicSearch, setPublicSearch] = useState<string>('');

  // Handle browser popstate events (Back / Forward buttons)
  useEffect(() => {
    const handlePopState = () => {
      try {
        const params = new URLSearchParams(window.location.search);
        const tabParam = (params.get('tab') as NavigationTab) || 'dashboard';
        const projParam = params.get('project') || null;
        const catParam = (params.get('category') || 'ALL').toUpperCase();
        setCurrentTab(tabParam);
        setSelectedProjectId(projParam);
        setPublicCategory(catParam);
      } catch {
        // ignore
      }
    };
    window.addEventListener('popstate', handlePopState);
    return () => window.removeEventListener('popstate', handlePopState);
  }, []);

  // Enforce fail-closed UI navigation: if role switches to one without access to currentTab, redirect to dashboard
  useEffect(() => {
    if (currentTab === 'detail' && !allowedTabs.includes('projects')) {
      setCurrentTab('dashboard');
      setSelectedProjectId(null);
      updateUrlParams('dashboard', null, publicCategory);
    } else if (currentTab !== 'detail' && !allowedTabs.includes(currentTab)) {
      setCurrentTab('dashboard');
      updateUrlParams('dashboard', null, publicCategory);
    }
  }, [user.role, currentTab, allowedTabs, publicCategory]);

  const handleSelectTab = (tab: NavigationTab) => {
    setCurrentTab(tab);
    const activeProj = tab === 'map' || tab === 'detail' ? selectedProjectId : null;
    updateUrlParams(tab, activeProj, publicCategory);
  };

  const handleSelectProject = (projectId: string) => {
    if (!allowedTabs.includes('projects')) {
      return;
    }
    setSelectedProjectId(projectId);
    setCurrentTab('detail');
    updateUrlParams('detail', projectId, publicCategory);
  };

  const handleBackToProjects = () => {
    const targetTab = allowedTabs.includes('projects') ? 'projects' : 'dashboard';
    setCurrentTab(targetTab);
    updateUrlParams(targetTab, null, publicCategory);
  };

  const handleNavigateToListing = (category?: string, searchTerm?: string) => {
    const cat = category ? category.toUpperCase() : 'ALL';
    setPublicCategory(cat);
    if (searchTerm !== undefined) setPublicSearch(searchTerm);
    setCurrentTab('projects');
    updateUrlParams('projects', null, cat);
  };

  const handleNavigateToMap = (projectId?: string) => {
    const targetProject = projectId || selectedProjectId;
    if (targetProject) {
      setSelectedProjectId(targetProject);
    }
    setCurrentTab('map');
    updateUrlParams('map', targetProject, publicCategory);
  };

  const renderRoleDashboard = () => {
    switch (user.role) {
      case 'GUEST':
        return (
          <GuestDashboard
            onNavigateToMap={() => handleNavigateToMap()}
            onNavigateToListing={handleNavigateToListing}
            onSelectProject={handleSelectProject}
          />
        );
      case 'NIRIKSHAN_ADMIN':
        return (
          <AdminDashboard
            onSelectProject={handleSelectProject}
            onNavigateToProjects={() => handleSelectTab('projects')}
            onNavigateToMap={() => handleSelectTab('map')}
            onNavigateToAnalytics={() => handleSelectTab('analytics')}
          />
        );
      case 'RISK_ANALYST':
        return (
          <AnalystDashboard
            onSelectProject={handleSelectProject}
            onNavigateToProjects={() => handleSelectTab('projects')}
            onNavigateToAnalytics={() => handleSelectTab('analytics')}
          />
        );
      case 'DISTRICT_REVIEWER':
        return (
          <ReviewerDashboard
            onSelectProject={handleSelectProject}
            onNavigateToProjects={() => handleSelectTab('projects')}
            onNavigateToMap={() => handleSelectTab('map')}
          />
        );
      case 'FIELD_INSPECTOR':
        return <InspectorDashboard onNavigateToMap={() => handleSelectTab('map')} />;
      default:
        return (
          <GuestDashboard
            onNavigateToMap={() => handleNavigateToMap()}
            onNavigateToListing={handleNavigateToListing}
            onSelectProject={handleSelectProject}
          />
        );
    }
  };

  return (
    <div className="min-h-screen bg-[#F5F3ED] text-[#343A35] flex flex-col font-sans selection:bg-[#315B48] selection:text-white">
      {/* Navigation Header */}
      <Navbar
        currentTab={currentTab}
        onSelectTab={handleSelectTab}
        selectedProjectCode={selectedProjectId ? 'Active Dossier' : null}
      />

      {/* Main Content Area */}
      <main className="flex-1 max-w-7xl w-full mx-auto p-4 md:p-6">
        {currentTab === 'dashboard' && renderRoleDashboard()}

        <Suspense fallback={<PageLoader />}>
          {currentTab === 'projects' && allowedTabs.includes('projects') && (
            user.role === 'GUEST' ? (
              <PublicProjectListPage
                onSelectProject={handleSelectProject}
                onNavigateToMap={handleNavigateToMap}
                initialCategory={publicCategory}
                initialSearch={publicSearch}
              />
            ) : (
              <ProjectListPage onSelectProject={handleSelectProject} />
            )
          )}

          {currentTab === 'map' && allowedTabs.includes('map') && (
            <ProjectMapPage
              onSelectProject={handleSelectProject}
              initialProjectId={selectedProjectId || undefined}
              initialCategory={publicCategory}
              initialSearch={publicSearch}
            />
          )}

          {currentTab === 'analytics' && allowedTabs.includes('analytics') && (
            <AnalyticsPage />
          )}

          {currentTab === 'jan_aavashyakta' && allowedTabs.includes('jan_aavashyakta') && (
            <JanAavashyaktaPage />
          )}

          {currentTab === 'observations' && allowedTabs.includes('observations') && (
            <CitizenObservationsPage initialProjectId={selectedProjectId || undefined} />
          )}

          {currentTab === 'citizen_queue' && allowedTabs.includes('citizen_queue') && (
            <ReviewerCitizenQueuePage />
          )}

          {currentTab === 'gov_login' && user.role === 'GUEST' && (
            <GovernmentLoginPage
              onSuccessLogin={() => handleSelectTab('dashboard')}
              onBackToPublic={() => handleSelectTab('dashboard')}
            />
          )}

          {currentTab === 'observability' && allowedTabs.includes('observability') && (
            <ObservabilityPage />
          )}

          {currentTab === 'detail' && selectedProjectId && allowedTabs.includes('projects') && (
            user.role === 'GUEST' ? (
              <PublicProjectDetailPage
                projectId={selectedProjectId}
                onBack={handleBackToProjects}
                onNavigateToMap={handleNavigateToMap}
                onNavigateToHome={() => handleSelectTab('dashboard')}
                onNavigateToObservation={(projId) => {
                  setSelectedProjectId(projId);
                  handleSelectTab('observations');
                }}
              />
            ) : (
              <ProjectDetailPage
                projectId={selectedProjectId}
                onBack={handleBackToProjects}
              />
            )
          )}
        </Suspense>
      </main>

      {/* Footer */}
      <footer className="border-t border-[#E5E1D7] bg-[#FAF8F5] py-4 px-6 text-center text-xs text-[#5B635D]">
        <div className="max-w-7xl mx-auto flex flex-col md:flex-row items-center justify-between gap-2">
          <div>
            <strong className="text-[#343A35]">NIRIKSHAN (निरीक्षण)</strong> • Ministry of Statistics and Programme Implementation (MoSPI)
          </div>
          <div className="text-[11px] text-[#5B635D] flex items-center gap-3">
            <span>Decision-Support Evidence Intelligence System • Release Candidate RC-1 • Fail-Closed RBAC Active</span>
            {allowedTabs.includes('observability') && (
              <button
                onClick={() => handleSelectTab('observability')}
                className="text-[#315B48] font-semibold hover:underline"
              >
                Agent Observability
              </button>
            )}
          </div>
        </div>
      </footer>
    </div>
  );
};

export default App;
