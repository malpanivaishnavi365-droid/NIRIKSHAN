import React, { useEffect, useState } from 'react';
import {
  ClipboardCheck,
  IndianRupee,
  MapPin,
  Camera,
  ArrowRight,
  RefreshCw,
  FileSpreadsheet,
  AlertCircle,
} from 'lucide-react';
import { MethodologyBanner } from '../../components/MethodologyBanner';
import { PriorityBadge } from '../../components/PriorityBadge';
import { CompletenessGauge } from '../../components/CompletenessGauge';
import { formatINR } from '../../components/cards/FinancialSummaryCard';
import { AnalyticsSummaryDto, ProjectSummaryDto } from '../../types/project';
import { fetchAnalyticsSummary } from '../../api/analytics';
import { fetchProjects } from '../../api/projects';
import { useActiveUser } from '../../hooks/useActiveUser';

interface ReviewerDashboardProps {
  onSelectProject: (projectId: string) => void;
  onNavigateToProjects: () => void;
  onNavigateToMap: () => void;
}

export const ReviewerDashboard: React.FC<ReviewerDashboardProps> = ({
  onSelectProject,
  onNavigateToProjects,
  onNavigateToMap,
}) => {
  const user = useActiveUser();
  const activeDistrict = user.district || 'Varanasi';
  const activeState = user.state || 'Uttar Pradesh';

  const [summary, setSummary] = useState<AnalyticsSummaryDto | null>(null);
  const [districtProjects, setDistrictProjects] = useState<ProjectSummaryDto[]>([]);
  const [loading, setLoading] = useState(true);

  const loadData = async () => {
    setLoading(true);
    try {
      const sum = await fetchAnalyticsSummary();
      setSummary(sum);
    } catch {
      setSummary({
        totalProjects: 24,
        totalSanctionedAmount: 98000000,
        totalCumulativeExpenditure: 61000000,
        averagePhysicalProgressPct: 65.5,
        riskDistribution: { CRITICAL: 2, HIGH: 6, MODERATE: 10, LOW: 4, NOT_EVALUATED: 2 },
        completenessDistribution: {
          COMPLETE_EVALUATION: 16,
          INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED: 8,
        },
        workCategoryDistribution: { ROADS: 10, DRINKING_WATER: 6, EDUCATION: 5, HEALTH: 3 },
        districts: [
          {
            district: activeDistrict,
            state: activeState,
            totalProjects: 24,
            totalSanctionedAmount: 98000000,
            totalExpenditure: 61000000,
            highRiskCount: 8,
            moderateRiskCount: 10,
            lowRiskCount: 4,
            unassessedCount: 2,
            averageCompletenessIndex: 0.885,
          },
        ],
      });
    }

    try {
      const page = await fetchProjects({ size: 10, district: activeDistrict });
      setDistrictProjects(page.content);
    } catch {
      setDistrictProjects([
        {
          id: 'proj-001',
          workCode: 'MPLADS-2024-UP-001',
          title: 'Construction of Community Hall & Skill Center',
          workCategory: 'COMMUNITY_INFRASTRUCTURE',
          district: activeDistrict,
          state: activeState,
          estimatedCost: 5000000,
          sanctionedAmount: 5000000,
          cumulativeExpenditure: 4200000,
          reportedPhysicalProgressPct: 40.0,
          status: 'IN_PROGRESS',
          latitude: 25.3176,
          longitude: 82.9739,
          latestAssessment: {
            verificationPriorityScore: 78.5,
            priorityLevel: 'HIGH',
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
          district: activeDistrict,
          state: activeState,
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
            dataCompletenessIndex: 0.74,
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
  }, [activeDistrict]);

  const districtStats = summary?.districts?.find(
    (d) => d.district.toLowerCase() === activeDistrict.toLowerCase()
  ) || summary?.districts?.[0];

  const spendUtilizationPct =
    summary && summary.totalSanctionedAmount > 0
      ? (summary.totalCumulativeExpenditure / summary.totalSanctionedAmount) * 100
      : 0;

  return (
    <div className="space-y-6">
      <MethodologyBanner />

      {/* District Reviewer Jurisdiction Header */}
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="flex items-center space-x-3">
          <ClipboardCheck className="h-6 w-6 text-[#315B48] flex-shrink-0" />
          <div>
            <h2 className="text-base font-bold text-[#343A35]">
              District Verification Workspace — {activeDistrict}, {activeState}
            </h2>
            <p className="text-[11px] text-[#5B635D]">
              Jurisdiction-locked review queue, MB &amp; bill reconciliation status, and evidence completeness tracking
            </p>
          </div>
        </div>
        <button
          onClick={loadData}
          className="flex items-center space-x-1.5 text-xs text-[#343A35] hover:text-[#264839] bg-[#FAF8F5] hover:bg-[#F2EFE9] px-3 py-1.5 rounded-lg border border-[#E5E1D7] self-start sm:self-auto transition-colors"
        >
          <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
          <span>Refresh</span>
        </button>
      </div>

      {/* District KPIs */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-[#5B635D] uppercase mb-1">
            <span>District Works</span>
            <MapPin className="h-4 w-4 text-[#315B48]" />
          </div>
          <div className="text-3xl font-extrabold text-[#343A35]">{districtStats?.totalProjects ?? summary?.totalProjects ?? 0}</div>
          <div className="text-[11px] text-[#5B635D] mt-1">
            Pending Priority Audits: <span className="text-[#A65D48] font-bold">{districtStats?.highRiskCount ?? 0}</span>
          </div>
        </div>

        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-[#5B635D] uppercase mb-1">
            <span>Financial Utilization</span>
            <IndianRupee className="h-4 w-4 text-[#315B48]" />
          </div>
          <div className="text-2xl font-extrabold text-[#343A35]">{formatINR(summary?.totalCumulativeExpenditure)}</div>
          <div className="text-[11px] text-[#5B635D] mt-1">
            {spendUtilizationPct.toFixed(1)}% of {formatINR(summary?.totalSanctionedAmount)} sanctioned
          </div>
        </div>

        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-[#8A5A1B] uppercase mb-1">
            <span>Evidence Readiness</span>
            <Camera className="h-4 w-4 text-[#C18B45]" />
          </div>
          <div className="mt-2">
            <CompletenessGauge
              value={districtStats?.averageCompletenessIndex ?? 0.85}
              status={(districtStats?.averageCompletenessIndex ?? 0.85) >= 0.8 ? 'COMPLETE_EVALUATION' : 'INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED'}
            />
          </div>
        </div>

        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-[#5B635D] uppercase mb-1">
            <span>Unassessed Works</span>
            <FileSpreadsheet className="h-4 w-4 text-[#C18B45]" />
          </div>
          <div className="text-3xl font-extrabold text-[#C18B45]">{districtStats?.unassessedCount ?? 0}</div>
          <div className="text-[11px] text-[#767E77] mt-1">Open dossier to trigger first AI assessment</div>
        </div>
      </div>

      {/* Pending Verification Priorities in District */}
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-3">
        <div className="flex items-center justify-between border-b border-[#E5E1D7] pb-3">
          <h3 className="text-sm font-bold text-[#343A35] flex items-center space-x-2">
            <AlertCircle className="h-4 w-4 text-[#C18B45]" />
            <span>{activeDistrict} Verification Queue (Click to Inspect Dossier, MBs &amp; Bills)</span>
          </h3>
          <div className="flex items-center gap-3">
            <button onClick={onNavigateToMap} className="text-xs text-[#315B48] hover:text-[#264839] font-medium transition-colors">
              District Map
            </button>
            <button onClick={onNavigateToProjects} className="text-xs text-[#315B48] hover:text-[#264839] flex items-center gap-1 font-medium transition-colors">
              <span>All District Works</span> <ArrowRight className="h-3 w-3" />
            </button>
          </div>
        </div>

        <div className="space-y-2.5">
          {districtProjects.map((p) => {
            const cData = p.latestAssessment?.dataCompletenessIndex;
            return (
              <div
                key={p.id}
                onClick={() => onSelectProject(p.id)}
                className="bg-[#FAF8F5] hover:bg-[#F2EFE9] p-4 rounded-lg border border-[#E5E1D7] hover:border-[#D4CEBF] transition cursor-pointer flex flex-col sm:flex-row sm:items-center justify-between gap-3"
              >
                <div className="space-y-1">
                  <div className="flex items-center space-x-2">
                    <span className="font-mono text-xs text-[#315B48] font-semibold">{p.workCode}</span>
                    <span className="text-[10px] px-1.5 py-0.5 rounded bg-[#FFFFFF] text-[#5B635D] border border-[#E5E1D7]">
                      {p.status}
                    </span>
                  </div>
                  <div className="text-xs font-medium text-[#343A35]">{p.title}</div>
                  <div className="text-[11px] text-[#5B635D] flex flex-wrap gap-x-4 gap-y-1">
                    <span>Sanctioned: {formatINR(p.sanctionedAmount)}</span>
                    <span>Spent: {formatINR(p.cumulativeExpenditure)}</span>
                    <span>Physical: {p.reportedPhysicalProgressPct ?? 0}%</span>
                    {cData !== null && cData !== undefined && (
                      <span className={cData < 0.8 ? 'text-[#8A5A1B] font-semibold' : 'text-[#264839] font-semibold'}>
                        Evidence C_data: {(cData * 100).toFixed(0)}%
                      </span>
                    )}
                  </div>
                </div>
                <div className="flex items-center space-x-3 flex-shrink-0">
                  <PriorityBadge
                    level={p.latestAssessment?.priorityLevel}
                    score={p.latestAssessment?.verificationPriorityScore}
                  />
                  <ArrowRight className="h-4 w-4 text-[#858D86]" />
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
};
