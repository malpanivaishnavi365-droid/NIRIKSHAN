import React, { useEffect, useState } from 'react';
import {
  FolderKanban,
  ShieldAlert,
  Database,
  IndianRupee,
  TrendingUp,
  MapPin,
  ArrowRight,
  RefreshCw,
} from 'lucide-react';
import { MethodologyBanner } from '../components/MethodologyBanner';
import { PriorityBadge } from '../components/PriorityBadge';
import { CompletenessGauge } from '../components/CompletenessGauge';
import { formatINR } from '../components/cards/FinancialSummaryCard';
import { AnalyticsSummaryDto, ProjectSummaryDto } from '../types/project';
import { fetchAnalyticsSummary } from '../api/analytics';
import { fetchProjects } from '../api/projects';

interface DashboardPageProps {
  onSelectProject: (projectId: string) => void;
  onNavigateToProjects: () => void;
  onNavigateToMap: () => void;
}

export const DashboardPage: React.FC<DashboardPageProps> = ({
  onSelectProject,
  onNavigateToProjects,
  onNavigateToMap,
}) => {
  const [summary, setSummary] = useState<AnalyticsSummaryDto | null>(null);
  const [recentProjects, setRecentProjects] = useState<ProjectSummaryDto[]>([]);
  const [loading, setLoading] = useState(true);

  const loadData = async () => {
    setLoading(true);
    try {
      const sum = await fetchAnalyticsSummary();
      setSummary(sum);
    } catch {
      // Fallback synthetic baseline for resilient demo
      setSummary({
        totalProjects: 45,
        totalSanctionedAmount: 185000000,
        totalCumulativeExpenditure: 112000000,
        averagePhysicalProgressPct: 62.4,
        riskDistribution: {
          CRITICAL: 4,
          HIGH: 11,
          MODERATE: 18,
          LOW: 8,
          NOT_EVALUATED: 4,
        },
        completenessDistribution: {
          COMPLETE_EVALUATION: 28,
          INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED: 17,
        },
        workCategoryDistribution: {
          ROADS: 18,
          DRINKING_WATER: 12,
          EDUCATION: 9,
          HEALTH: 6,
        },
        districts: [
          {
            district: 'Varanasi',
            state: 'Uttar Pradesh',
            totalProjects: 24,
            totalSanctionedAmount: 98000000,
            totalExpenditure: 61000000,
            highRiskCount: 8,
            moderateRiskCount: 10,
            lowRiskCount: 4,
            unassessedCount: 2,
            averageCompletenessIndex: 0.885,
          },
          {
            district: 'Gorakhpur',
            state: 'Uttar Pradesh',
            totalProjects: 21,
            totalSanctionedAmount: 87000000,
            totalExpenditure: 51000000,
            highRiskCount: 7,
            moderateRiskCount: 8,
            lowRiskCount: 4,
            unassessedCount: 2,
            averageCompletenessIndex: 0.842,
          },
        ],
      });
    }

    try {
      const page = await fetchProjects({ size: 5 });
      setRecentProjects(page.content);
    } catch {
      setRecentProjects([
        {
          id: 'proj-001',
          workCode: 'MPLADS-2024-UP-001',
          title: 'Construction of Community Hall & Skill Center',
          workCategory: 'COMMUNITY_INFRASTRUCTURE',
          district: 'Varanasi',
          state: 'Uttar Pradesh',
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
      ]);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
    window.addEventListener('nirikshan_user_changed', loadData);
    return () => window.removeEventListener('nirikshan_user_changed', loadData);
  }, []);

  const highPriorityTotal =
    (summary?.riskDistribution?.CRITICAL || 0) + (summary?.riskDistribution?.HIGH || 0);

  return (
    <div className="space-y-6">
      {/* Mandatory Regulatory Transparency Banner */}
      <MethodologyBanner />

      {/* KPI Overview Cards */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
        {/* Total Projects */}
        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-[#5B635D] uppercase tracking-wider mb-2">
            <span>Portfolio Scope</span>
            <FolderKanban className="h-4 w-4 text-[#315B48]" />
          </div>
          <div className="flex items-baseline space-x-2">
            <span className="text-3xl font-extrabold text-[#343A35]">{summary?.totalProjects ?? 0}</span>
            <span className="text-xs text-[#5B635D]">Total Projects</span>
          </div>
          <div className="mt-3 text-xs text-[#5B635D] flex items-center justify-between border-t border-[#E5E1D7] pt-2">
            <span>Physical Avg Progress:</span>
            <span className="font-semibold text-[#315B48]">
              {summary?.averagePhysicalProgressPct?.toFixed(1) ?? 0}%
            </span>
          </div>
        </div>

        {/* High Verification Priority */}
        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-[#5B635D] uppercase tracking-wider mb-2">
            <span>Priority Queue</span>
            <ShieldAlert className="h-4 w-4 text-[#A65D48]" />
          </div>
          <div className="flex items-baseline space-x-2">
            <span className="text-3xl font-extrabold text-[#A65D48]">{highPriorityTotal}</span>
            <span className="text-xs font-semibold text-[#8C4D3B] bg-[#F7EEEB] px-2 py-0.5 rounded border border-[#E5CBC3]">
              High / Critical
            </span>
          </div>
          <div className="mt-3 text-xs text-[#5B635D] flex items-center justify-between border-t border-[#E5E1D7] pt-2">
            <span>Physical audit candidates:</span>
            <span className="font-semibold text-[#8C4D3B]">
              {summary?.totalProjects
                ? `${((highPriorityTotal / summary.totalProjects) * 100).toFixed(0)}%`
                : '0%'}
            </span>
          </div>
        </div>

        {/* Financial Utilization */}
        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-[#5B635D] uppercase tracking-wider mb-2">
            <span>Sanctioned Funds</span>
            <IndianRupee className="h-4 w-4 text-[#315B48]" />
          </div>
          <div className="flex items-baseline space-x-2">
            <span className="text-2xl font-extrabold text-[#343A35]">
              {formatINR(summary?.totalSanctionedAmount)}
            </span>
          </div>
          <div className="mt-3 text-xs text-[#5B635D] flex items-center justify-between border-t border-[#E5E1D7] pt-2">
            <span>Spent to date:</span>
            <span className="font-semibold text-[#315B48]">
              {formatINR(summary?.totalCumulativeExpenditure)}
            </span>
          </div>
        </div>

        {/* Data Completeness */}
        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-[#5B635D] uppercase tracking-wider mb-2">
            <span>Evidence Index (C_data)</span>
            <Database className="h-4 w-4 text-[#C18B45]" />
          </div>
          <div className="mt-1">
            <CompletenessGauge
              value={
                summary?.districts && summary.districts.length > 0
                  ? summary.districts[0].averageCompletenessIndex
                  : 0.85
              }
              status="COMPLETE_EVALUATION"
            />
          </div>
          <div className="mt-3 text-[11px] text-[#5B635D] border-t border-[#E5E1D7] pt-2">
            Based on MBs, vouchers & geotagged photos
          </div>
        </div>
      </div>

      {/* Priority Distribution Cards */}
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-4">
        <div className="flex items-center justify-between">
          <h3 className="text-sm font-bold text-[#343A35] flex items-center space-x-2">
            <TrendingUp className="h-4 w-4 text-[#315B48]" />
            <span>Verification Priority Distribution (0–100 Score Tiers)</span>
          </h3>
          <button
            onClick={loadData}
            className="flex items-center space-x-1 text-xs text-[#5B635D] hover:text-[#343A35]"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
            <span>Refresh</span>
          </button>
        </div>

        <div className="grid grid-cols-2 md:grid-cols-5 gap-3">
          <div className="bg-[#F7EEEB] border border-[#E5CBC3] rounded-lg p-3">
            <div className="text-[11px] font-semibold text-[#8C4D3B] uppercase">Critical (80–100)</div>
            <div className="text-2xl font-extrabold text-[#8C4D3B] mt-1">
              {summary?.riskDistribution?.CRITICAL ?? 0}
            </div>
            <div className="text-[10px] text-[#A65D48] mt-1">Immediate field audit</div>
          </div>

          <div className="bg-[#FAF4E8] border border-[#EAD7BC] rounded-lg p-3">
            <div className="text-[11px] font-semibold text-[#9E6E2D] uppercase">High (60–79)</div>
            <div className="text-2xl font-extrabold text-[#9E6E2D] mt-1">
              {summary?.riskDistribution?.HIGH ?? 0}
            </div>
            <div className="text-[10px] text-[#C18B45] mt-1">Priority queue</div>
          </div>

          <div className="bg-[#EFF4F8] border border-[#C6D8E3] rounded-lg p-3">
            <div className="text-[11px] font-semibold text-[#3B596F] uppercase">Moderate (35–59)</div>
            <div className="text-2xl font-extrabold text-[#3B596F] mt-1">
              {summary?.riskDistribution?.MODERATE ?? 0}
            </div>
            <div className="text-[10px] text-[#4A6B82] mt-1">Routine inspection</div>
          </div>

          <div className="bg-[#E8EFEA] border border-[#BCD2C4] rounded-lg p-3">
            <div className="text-[11px] font-semibold text-[#264839] uppercase">Low (0–34)</div>
            <div className="text-2xl font-extrabold text-[#264839] mt-1">
              {summary?.riskDistribution?.LOW ?? 0}
            </div>
            <div className="text-[10px] text-[#315B48] mt-1">Normal monitoring</div>
          </div>

          <div className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg p-3">
            <div className="text-[11px] font-semibold text-[#5B635D] uppercase">Not Evaluated</div>
            <div className="text-2xl font-extrabold text-[#343A35] mt-1">
              {summary?.riskDistribution?.NOT_EVALUATED ?? 0}
            </div>
            <div className="text-[10px] text-[#5B635D] mt-1">Pending first assessment</div>
          </div>
        </div>
      </div>

      {/* Two Column Layout: Recent Assessments & District Comparison */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Recent Priority Assessments */}
        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-3">
          <div className="flex items-center justify-between border-b border-[#E5E1D7] pb-3">
            <h3 className="text-sm font-bold text-[#343A35] flex items-center space-x-2">
              <ShieldAlert className="h-4 w-4 text-[#315B48]" />
              <span>Priority Inspection Queue</span>
            </h3>
            <button
              onClick={onNavigateToProjects}
              className="text-xs text-[#315B48] hover:text-[#264839] flex items-center space-x-1 font-medium"
            >
              <span>View All</span>
              <ArrowRight className="h-3 w-3" />
            </button>
          </div>

          <div className="space-y-2.5">
            {recentProjects.map((p) => (
              <div
                key={p.id}
                onClick={() => onSelectProject(p.id)}
                className="bg-[#FAF8F5] hover:bg-[#F2EFE9] p-3.5 rounded-lg border border-[#E5E1D7] transition cursor-pointer flex items-center justify-between group"
              >
                <div className="space-y-1 pr-2">
                  <div className="flex items-center space-x-2">
                    <span className="font-mono text-xs text-[#315B48] font-semibold">
                      {p.workCode}
                    </span>
                    <span className="text-[10px] text-[#5B635D]">• {p.district}, {p.state}</span>
                  </div>
                  <div className="text-xs font-medium text-[#343A35] line-clamp-1">
                    {p.title}
                  </div>
                  <div className="text-[11px] text-[#5B635D] flex items-center space-x-3">
                    <span>Sanction: {formatINR(p.sanctionedAmount)}</span>
                    <span>Progress: {p.reportedPhysicalProgressPct ?? 0}%</span>
                  </div>
                </div>

                <div className="flex items-center space-x-3 flex-shrink-0">
                  <PriorityBadge
                    level={p.latestAssessment?.priorityLevel}
                    score={p.latestAssessment?.verificationPriorityScore}
                  />
                  <ArrowRight className="h-4 w-4 text-[#858D86] group-hover:text-[#343A35] transition" />
                </div>
              </div>
            ))}
          </div>
        </div>

        {/* District Comparison Table */}
        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-3">
          <div className="flex items-center justify-between border-b border-[#E5E1D7] pb-3">
            <h3 className="text-sm font-bold text-[#343A35] flex items-center space-x-2">
              <MapPin className="h-4 w-4 text-[#315B48]" />
              <span>District Jurisdiction Overview</span>
            </h3>
            <button
              onClick={onNavigateToMap}
              className="text-xs text-[#315B48] hover:text-[#264839] flex items-center space-x-1 font-medium"
            >
              <span>Explore GIS Map</span>
              <ArrowRight className="h-3 w-3" />
            </button>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-[#FAF8F5] text-[#5B635D] uppercase tracking-wider text-[10px] border-b border-[#E5E1D7]">
                <tr>
                  <th className="py-2.5 px-3">District</th>
                  <th className="py-2.5 px-2">Projects</th>
                  <th className="py-2.5 px-2">High Priority</th>
                  <th className="py-2.5 px-2">Sanctioned</th>
                  <th className="py-2.5 px-2">C_data</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#E5E1D7]">
                {summary?.districts?.map((d) => (
                  <tr key={d.district} className="hover:bg-[#FAF8F5]">
                    <td className="py-2.5 px-3 font-semibold text-[#343A35]">
                      <div>{d.district}</div>
                      <div className="text-[10px] text-[#5B635D]">{d.state}</div>
                    </td>
                    <td className="py-2.5 px-2 font-mono text-[#343A35]">{d.totalProjects}</td>
                    <td className="py-2.5 px-2 font-mono text-[#8C4D3B] font-bold">{d.highRiskCount}</td>
                    <td className="py-2.5 px-2 text-[#343A35]">{formatINR(d.totalSanctionedAmount)}</td>
                    <td className="py-2.5 px-2 font-mono text-[#9E6E2D] font-bold">
                      {(d.averageCompletenessIndex * 100).toFixed(0)}%
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>
  );
};
