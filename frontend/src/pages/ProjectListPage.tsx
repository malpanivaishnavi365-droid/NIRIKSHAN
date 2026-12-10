import React, { useEffect, useState } from 'react';
import {
  Search,
  ChevronLeft,
  ChevronRight,
  AlertCircle,
  RefreshCw,
} from 'lucide-react';
import { PriorityBadge } from '../components/PriorityBadge';
import { formatINR } from '../components/cards/FinancialSummaryCard';
import { ProjectSummaryDto, ProjectPageResponse } from '../types/project';
import { fetchProjects } from '../api/projects';
import { getActiveUser } from '../api/client';

interface ProjectListPageProps {
  onSelectProject: (projectId: string) => void;
}

export const ProjectListPage: React.FC<ProjectListPageProps> = ({ onSelectProject }) => {
  const [projects, setProjects] = useState<ProjectSummaryDto[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);
  const [search, setSearch] = useState('');
  const [districtFilter, setDistrictFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [priorityFilter, setPriorityFilter] = useState('');
  const [loading, setLoading] = useState(false);
  const [accessError, setAccessError] = useState<string | null>(null);

  const activeUser = getActiveUser();

  const loadProjects = async (targetPage = page) => {
    setLoading(true);
    setAccessError(null);
    try {
      const response: ProjectPageResponse<ProjectSummaryDto> = await fetchProjects({
        page: targetPage,
        size: 10,
        search: search.trim() || undefined,
        district: districtFilter.trim() || undefined,
        status: statusFilter || undefined,
        priorityLevel: priorityFilter || undefined,
      });

      setProjects(response.content);
      setTotalPages(response.totalPages);
      setTotalElements(response.totalElements);
      setPage(response.page);
    } catch (err: any) {
      if (err.response?.status === 403) {
        setAccessError(
          `Security Notice: Access Denied. The active profile '${activeUser.name}' is restricted to jurisdiction (${
            activeUser.district || activeUser.state || 'None'
          }) and cannot query requested district '${districtFilter}'. Fail-closed enforcement active.`
        );
      } else {
        // Fallback demo data if backend is offline
        setProjects([
          {
            id: 'proj-001',
            workCode: 'MPLADS-2024-UP-001',
            title: 'Construction of Community Hall & Skill Center',
            workCategory: 'COMMUNITY_INFRASTRUCTURE',
            district: 'Varanasi',
            state: 'Uttar Pradesh',
            villageTown: 'Kashi',
            blockTehsil: 'Sadar',
            estimatedCost: 5000000,
            sanctionedAmount: 5000000,
            cumulativeExpenditure: 4200000,
            reportedPhysicalProgressPct: 40.0,
            status: 'IN_PROGRESS',
            latitude: 25.3176,
            longitude: 82.9739,
            latestAssessment: {
              verificationPriorityScore: 78.5,
              priorityLevel: 'CRITICAL',
              dataCompletenessIndex: 0.92,
              completenessStatus: 'COMPLETE_EVALUATION',
              assessmentTimestamp: new Date().toISOString(),
              modelVersion: '1.0.0-rc',
            },
          },
          {
            id: 'proj-002',
            workCode: 'MPLADS-2024-UP-002',
            title: 'Solar High-Mast Lighting System Installation',
            workCategory: 'ENERGY',
            district: 'Varanasi',
            state: 'Uttar Pradesh',
            villageTown: 'Shivpur',
            blockTehsil: 'Harahua',
            estimatedCost: 2500000,
            sanctionedAmount: 2500000,
            cumulativeExpenditure: 1200000,
            reportedPhysicalProgressPct: 60.0,
            status: 'IN_PROGRESS',
            latitude: 25.321,
            longitude: 82.981,
            latestAssessment: {
              verificationPriorityScore: 48.0,
              priorityLevel: 'MODERATE',
              dataCompletenessIndex: 0.85,
              completenessStatus: 'COMPLETE_EVALUATION',
              assessmentTimestamp: new Date().toISOString(),
              modelVersion: '1.0.0-rc',
            },
          },
          {
            id: 'proj-003',
            workCode: 'MPLADS-2024-UP-003',
            title: 'Rural Link Road Widening and Interlocking',
            workCategory: 'ROADS',
            district: 'Gorakhpur',
            state: 'Uttar Pradesh',
            villageTown: 'Pipraich',
            blockTehsil: 'Pipraich',
            estimatedCost: 7500000,
            sanctionedAmount: 7500000,
            cumulativeExpenditure: 6800000,
            reportedPhysicalProgressPct: 90.0,
            status: 'IN_PROGRESS',
            latitude: 26.7606,
            longitude: 83.3732,
            latestAssessment: {
              verificationPriorityScore: 66.2,
              priorityLevel: 'HIGH',
              dataCompletenessIndex: 0.78,
              completenessStatus: 'INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED',
              assessmentTimestamp: new Date().toISOString(),
              modelVersion: '1.0.0-rc',
            },
          },
          {
            id: 'proj-004',
            workCode: 'MPLADS-2024-UP-004',
            title: 'Sub-District Hospital Oxygen Pipeline & Manifold',
            workCategory: 'HEALTH',
            district: 'Varanasi',
            state: 'Uttar Pradesh',
            villageTown: 'Pandeypur',
            blockTehsil: 'Sadar',
            estimatedCost: 3500000,
            sanctionedAmount: 3500000,
            cumulativeExpenditure: 3200000,
            reportedPhysicalProgressPct: 95.0,
            status: 'COMPLETED',
            latitude: 25.334,
            longitude: 82.991,
            latestAssessment: {
              verificationPriorityScore: 24.0,
              priorityLevel: 'LOW',
              dataCompletenessIndex: 0.98,
              completenessStatus: 'COMPLETE_EVALUATION',
              assessmentTimestamp: new Date().toISOString(),
              modelVersion: '1.0.0-rc',
            },
          },
        ]);
        setTotalPages(1);
        setTotalElements(4);
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadProjects(0);
    const handleUserChanged = () => loadProjects(0);
    window.addEventListener('nirikshan_user_changed', handleUserChanged);
    return () => window.removeEventListener('nirikshan_user_changed', handleUserChanged);
  }, [districtFilter, statusFilter, priorityFilter]);

  const handleSearchSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    loadProjects(0);
  };

  return (
    <div className="space-y-5">
      {/* Search & Filter Bar */}
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm space-y-3">
        <div className="flex flex-col md:flex-row gap-3">
          {/* Search Input */}
          <form onSubmit={handleSearchSubmit} className="flex-1 relative">
            <Search className="absolute left-3 top-2.5 h-4 w-4 text-[#858D86]" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search by Work Code (e.g. MPLADS-2024-UP) or Title..."
              className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg pl-9 pr-4 py-2 text-xs text-[#343A35] placeholder-[#858D86] focus:outline-none focus:border-[#315B48]"
            />
          </form>

          {/* Quick Filters */}
          <div className="flex flex-wrap items-center gap-2">
            {/* District Filter */}
            <select
              value={districtFilter}
              onChange={(e) => setDistrictFilter(e.target.value)}
              className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2 text-xs text-[#343A35] focus:outline-none focus:border-[#315B48]"
            >
              <option value="">All Permitted Districts</option>
              <option value="Varanasi">Varanasi</option>
              <option value="Gorakhpur">Gorakhpur</option>
              <option value="Lucknow">Lucknow (Out of scope for test)</option>
            </select>

            {/* Priority Filter */}
            <select
              value={priorityFilter}
              onChange={(e) => setPriorityFilter(e.target.value)}
              className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2 text-xs text-[#343A35] focus:outline-none focus:border-[#315B48]"
            >
              <option value="">All Priorities</option>
              <option value="CRITICAL">Critical Priority</option>
              <option value="HIGH">High Priority</option>
              <option value="MODERATE">Moderate Priority</option>
              <option value="LOW">Low Priority</option>
              <option value="NOT_EVALUATED">Not Evaluated</option>
            </select>

            {/* Status Filter */}
            <select
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
              className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2 text-xs text-[#343A35] focus:outline-none focus:border-[#315B48]"
            >
              <option value="">All Statuses</option>
              <option value="IN_PROGRESS">In Progress</option>
              <option value="SANCTIONED">Sanctioned</option>
              <option value="COMPLETED">Completed</option>
            </select>

            <button
              onClick={() => loadProjects(page)}
              className="bg-[#315B48] hover:bg-[#264839] text-white px-3 py-2 rounded-lg text-xs font-semibold flex items-center space-x-1 shadow-sm transition"
            >
              <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
              <span>Query</span>
            </button>
          </div>
        </div>

        {/* Security / Access Denied Notification Banner */}
        {accessError && (
          <div className="bg-[#F7EEEB] border border-[#E5CBC3] rounded-lg p-3 flex items-start space-x-2 text-[#8C4D3B] text-xs">
            <AlertCircle className="h-4 w-4 text-[#A65D48] flex-shrink-0 mt-0.5" />
            <div>{accessError}</div>
          </div>
        )}
      </div>

      {/* Projects Table */}
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl overflow-hidden shadow-sm">
        <div className="px-5 py-3 border-b border-[#E5E1D7] flex items-center justify-between text-xs">
          <span className="font-semibold text-[#343A35]">
            Matching Projects ({totalElements} found)
          </span>
          <span className="text-[#5B635D] text-[11px]">
            Page {page + 1} of {Math.max(1, totalPages)}
          </span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-[#FAF8F5] text-[#5B635D] uppercase tracking-wider text-[10px] border-b border-[#E5E1D7]">
              <tr>
                <th className="py-3 px-4">Work Code & Title</th>
                <th className="py-3 px-3">District / State</th>
                <th className="py-3 px-3">Category</th>
                <th className="py-3 px-3">Sanction / Spent</th>
                <th className="py-3 px-3">Progress</th>
                <th className="py-3 px-3">Verification Priority</th>
                <th className="py-3 px-4 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#E5E1D7]">
              {projects.length === 0 ? (
                <tr>
                  <td colSpan={7} className="py-8 text-center text-[#5B635D]">
                    No projects found matching the filter criteria.
                  </td>
                </tr>
              ) : (
                projects.map((p) => (
                  <tr
                    key={p.id}
                    className="hover:bg-[#FAF8F5] transition cursor-pointer"
                    onClick={() => onSelectProject(p.id)}
                  >
                    <td className="py-3 px-4">
                      <div className="font-mono text-xs font-bold text-[#315B48]">{p.workCode}</div>
                      <div className="font-medium text-[#343A35] line-clamp-1 max-w-sm mt-0.5">
                        {p.title}
                      </div>
                    </td>

                    <td className="py-3 px-3">
                      <div className="text-[#343A35] font-medium">{p.district}</div>
                      <div className="text-[10px] text-[#5B635D]">{p.state}</div>
                    </td>

                    <td className="py-3 px-3">
                      <span className="text-[11px] text-[#5B635D] bg-[#FAF8F5] px-2 py-0.5 rounded border border-[#E5E1D7] font-medium">
                        {p.workCategory}
                      </span>
                    </td>

                    <td className="py-3 px-3">
                      <div className="font-semibold text-[#343A35]">{formatINR(p.sanctionedAmount)}</div>
                      <div className="text-[10px] text-[#315B48]">
                        Spent: {formatINR(p.cumulativeExpenditure)}
                      </div>
                    </td>

                    <td className="py-3 px-3">
                      <div className="font-mono text-[#343A35] font-medium">
                        {p.reportedPhysicalProgressPct ?? 0}%
                      </div>
                      <div className="text-[10px] text-[#5B635D]">{p.status}</div>
                    </td>

                    <td className="py-3 px-3">
                      <PriorityBadge
                        level={p.latestAssessment?.priorityLevel}
                        score={p.latestAssessment?.verificationPriorityScore}
                      />
                    </td>

                    <td className="py-3 px-4 text-right">
                      <button
                        onClick={(e) => {
                          e.stopPropagation();
                          onSelectProject(p.id);
                        }}
                        className="bg-[#315B48] hover:bg-[#264839] text-white px-2.5 py-1 rounded text-xs font-semibold shadow-sm transition"
                      >
                        Dossier →
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {/* Pagination Controls */}
        <div className="px-5 py-3 border-t border-[#E5E1D7] flex items-center justify-between text-xs bg-[#FAF8F5]">
          <button
            disabled={page <= 0}
            onClick={() => loadProjects(page - 1)}
            className="flex items-center space-x-1 px-3 py-1.5 rounded bg-[#FFFFFF] border border-[#E5E1D7] text-[#343A35] disabled:opacity-40 disabled:cursor-not-allowed hover:bg-[#F2EFE9]"
          >
            <ChevronLeft className="h-4 w-4" />
            <span>Previous</span>
          </button>

          <span className="text-[#5B635D]">
            Showing page {page + 1} of {Math.max(1, totalPages)}
          </span>

          <button
            disabled={page >= totalPages - 1}
            onClick={() => loadProjects(page + 1)}
            className="flex items-center space-x-1 px-3 py-1.5 rounded bg-[#FFFFFF] border border-[#E5E1D7] text-[#343A35] disabled:opacity-40 disabled:cursor-not-allowed hover:bg-[#F2EFE9]"
          >
            <span>Next</span>
            <ChevronRight className="h-4 w-4" />
          </button>
        </div>
      </div>
    </div>
  );
};
