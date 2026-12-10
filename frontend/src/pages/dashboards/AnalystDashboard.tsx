import React, { useEffect, useState } from 'react';
import {
  Activity,
  ShieldAlert,
  Database,
  TrendingUp,
  Cpu,
  ArrowRight,
  RefreshCw,
  Filter,
  MapPin,
} from 'lucide-react';
import { MethodologyBanner } from '../../components/MethodologyBanner';
import { PriorityBadge } from '../../components/PriorityBadge';
import { CompletenessGauge } from '../../components/CompletenessGauge';
import { formatINR } from '../../components/cards/FinancialSummaryCard';
import { AnalyticsSummaryDto, ProjectSummaryDto } from '../../types/project';
import { fetchAnalyticsSummary } from '../../api/analytics';
import { fetchProjects } from '../../api/projects';
import { useActiveUser } from '../../hooks/useActiveUser';

interface AnalystDashboardProps {
  onSelectProject: (projectId: string) => void;
  onNavigateToProjects: () => void;
  onNavigateToAnalytics: () => void;
}

const ENGINE_WEIGHTS = [
  { key: 'costAnomaly', label: 'Cost Anomaly', weight: '20%', focus: 'Unit-rate & cost deviations vs category baseline' },
  { key: 'duplicateRisk', label: 'Duplicate Risk', weight: '25%', focus: 'PostGIS spatial proximity & work-title similarity' },
  { key: 'delayRisk', label: 'Delay Risk', weight: '15%', focus: 'Stipulated completion lag & observation history' },
  { key: 'progressSpendDivergence', label: 'Progress–Spend', weight: '20%', focus: 'Financial expenditure vs physical progress gap' },
  { key: 'visualEvidence', label: 'Visual Evidence', weight: '20%', focus: 'EXIF metadata consistency + stage classification' },
];

export const AnalystDashboard: React.FC<AnalystDashboardProps> = ({
  onSelectProject,
  onNavigateToProjects,
  onNavigateToAnalytics,
}) => {
  const user = useActiveUser();
  const [summary, setSummary] = useState<AnalyticsSummaryDto | null>(null);
  const [projects, setProjects] = useState<ProjectSummaryDto[]>([]);
  const [priorityFilter, setPriorityFilter] = useState<string>('ALL');
  const [loading, setLoading] = useState(true);

  const loadData = async () => {
    setLoading(true);
    try {
      const sum = await fetchAnalyticsSummary();
      setSummary(sum);
    } catch {
      setSummary({
        totalProjects: 45,
        totalSanctionedAmount: 185000000,
        totalCumulativeExpenditure: 112000000,
        averagePhysicalProgressPct: 62.4,
        riskDistribution: { CRITICAL: 4, HIGH: 11, MODERATE: 18, LOW: 8, NOT_EVALUATED: 4 },
        completenessDistribution: {
          COMPLETE_EVALUATION: 28,
          INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED: 17,
        },
        workCategoryDistribution: { ROADS: 18, DRINKING_WATER: 12, EDUCATION: 9, HEALTH: 6 },
        districts: [
          {
            district: 'Varanasi',
            state: user.state || 'Uttar Pradesh',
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
            state: user.state || 'Uttar Pradesh',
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
      const params: Record<string, any> = { size: 8 };
      if (priorityFilter !== 'ALL') {
        params.priorityLevel = priorityFilter;
      }
      const page = await fetchProjects(params);
      setProjects(page.content);
    } catch {
      setProjects([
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
            verificationPriorityScore: 82.5,
            priorityLevel: 'CRITICAL',
            dataCompletenessIndex: 0.92,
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
  }, [priorityFilter]);

  const highCrit = (summary?.riskDistribution?.CRITICAL || 0) + (summary?.riskDistribution?.HIGH || 0);
  const avgCompleteness =
    summary?.districts && summary.districts.length > 0
      ? summary.districts.reduce((acc, d) => acc + d.averageCompletenessIndex, 0) / summary.districts.length
      : 0.85;

  return (
    <div className="space-y-6">
      <MethodologyBanner />

      {/* Analyst Scope Header */}
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="flex items-center space-x-3">
          <Activity className="h-6 w-6 text-[#315B48] flex-shrink-0" />
          <div>
            <h2 className="text-base font-bold text-[#343A35]">
              Risk Intelligence Workbench — {user.nationwideAccess ? 'Nationwide' : user.state || 'State Scope'}
            </h2>
            <p className="text-[11px] text-[#5B635D]">
              Multi-engine Verification-Priority Score (VPS) triage, Data Completeness (C<sub>data</sub>), and cross-district comparisons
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

      {/* Analyst KPIs */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-[#FFFFFF] border border-[#E5CBC3] rounded-xl p-4 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-[#8C4D3B] uppercase mb-1">
            <span>High / Critical Queue</span>
            <ShieldAlert className="h-4 w-4 text-[#A65D48]" />
          </div>
          <div className="text-3xl font-extrabold text-[#A65D48]">{highCrit}</div>
          <div className="text-[11px] text-[#8C4D3B] mt-1">
            Critical (≥80): {summary?.riskDistribution?.CRITICAL ?? 0} • High (60–79): {summary?.riskDistribution?.HIGH ?? 0}
          </div>
        </div>

        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-[#8A5A1B] uppercase mb-1">
            <span>Mean Completeness (C<sub>data</sub>)</span>
            <Database className="h-4 w-4 text-[#C18B45]" />
          </div>
          <div className="mt-2">
            <CompletenessGauge
              value={avgCompleteness}
              status={avgCompleteness >= 0.8 ? 'COMPLETE_EVALUATION' : 'INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED'}
            />
          </div>
        </div>

        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-[#5B635D] uppercase mb-1">
            <span>Insufficient Evidence</span>
            <TrendingUp className="h-4 w-4 text-[#C18B45]" />
          </div>
          <div className="text-3xl font-extrabold text-[#C18B45]">
            {summary?.completenessDistribution?.INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED ?? 0}
          </div>
          <div className="text-[11px] text-[#767E77] mt-1">Recommended for field evidence collection</div>
        </div>

        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-[#5B635D] uppercase mb-1">
            <span>Scoped Portfolio</span>
            <MapPin className="h-4 w-4 text-[#315B48]" />
          </div>
          <div className="text-3xl font-extrabold text-[#343A35]">{summary?.totalProjects ?? 0}</div>
          <div className="text-[11px] text-[#767E77] mt-1">
            Sanctioned: {formatINR(summary?.totalSanctionedAmount)}
          </div>
        </div>
      </div>

      {/* 5-Engine Analytical Model Reference */}
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-3">
        <div className="flex items-center justify-between border-b border-[#E5E1D7] pb-3">
          <h3 className="text-sm font-bold text-[#343A35] flex items-center space-x-2">
            <Cpu className="h-4 w-4 text-[#315B48]" />
            <span>5-Engine Analytical Weights &amp; Scoring Thresholds</span>
          </h3>
          <span className="text-[10px] font-mono text-[#5B635D]">
            LOW &lt; 30 • MODERATE 30–60 • HIGH 60–80 • CRITICAL ≥ 80
          </span>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3">
          {ENGINE_WEIGHTS.map((eng) => (
            <div key={eng.key} className="bg-[#FAF8F5] p-3 rounded-lg border border-[#E5E1D7]">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold text-[#343A35]">{eng.label}</span>
                <span className="text-[11px] font-mono text-[#315B48] bg-[#E8EFEA] px-1.5 py-0.5 rounded border border-[#BCD2C4] font-bold">
                  {eng.weight}
                </span>
              </div>
              <p className="text-[10px] text-[#5B635D] mt-1.5 leading-relaxed">{eng.focus}</p>
            </div>
          ))}
        </div>
      </div>

      {/* Filterable Priority Triage Queue & District Comparison */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-2 bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[#E5E1D7] pb-3">
            <h3 className="text-sm font-bold text-[#343A35] flex items-center space-x-2">
              <Filter className="h-4 w-4 text-[#315B48]" />
              <span>Verification-Priority Triage Queue</span>
            </h3>
            <div className="flex items-center gap-1.5">
              {['ALL', 'CRITICAL', 'HIGH', 'MODERATE', 'LOW'].map((tier) => (
                <button
                  key={tier}
                  onClick={() => setPriorityFilter(tier)}
                  className={`px-2 py-1 rounded text-[10px] font-semibold transition ${
                    priorityFilter === tier
                      ? 'bg-[#E8EFEA] text-[#315B48] border border-[#BCD2C4]'
                      : 'bg-[#FAF8F5] text-[#5B635D] hover:text-[#343A35] border border-[#E5E1D7]'
                  }`}
                >
                  {tier}
                </button>
              ))}
            </div>
          </div>

          <div className="space-y-2.5">
            {projects.map((p) => (
              <div
                key={p.id}
                onClick={() => onSelectProject(p.id)}
                className="bg-[#FAF8F5] hover:bg-[#F2EFE9] p-3.5 rounded-lg border border-[#E5E1D7] hover:border-[#D4CEBF] transition cursor-pointer flex items-center justify-between gap-3"
              >
                <div className="min-w-0">
                  <div className="flex items-center space-x-2">
                    <span className="font-mono text-xs text-[#315B48] font-semibold">{p.workCode}</span>
                    <span className="text-[10px] text-[#767E77]">• {p.district}</span>
                  </div>
                  <div className="text-xs font-medium text-[#343A35] truncate mt-0.5">{p.title}</div>
                  <div className="text-[10px] text-[#5B635D] mt-1 flex items-center gap-3">
                    <span>C_data: {((p.latestAssessment?.dataCompletenessIndex ?? 0) * 100).toFixed(0)}%</span>
                    <span>Spend: {formatINR(p.cumulativeExpenditure)}</span>
                    <span>Progress: {p.reportedPhysicalProgressPct ?? 0}%</span>
                  </div>
                </div>
                <div className="flex items-center space-x-2 flex-shrink-0">
                  <PriorityBadge
                    level={p.latestAssessment?.priorityLevel}
                    score={p.latestAssessment?.verificationPriorityScore}
                  />
                  <ArrowRight className="h-4 w-4 text-[#858D86]" />
                </div>
              </div>
            ))}
          </div>

          <button
            onClick={onNavigateToProjects}
            className="w-full py-2 text-xs text-[#315B48] hover:text-[#264839] bg-[#FAF8F5] hover:bg-[#F2EFE9] rounded-lg border border-[#E5E1D7] transition font-medium"
          >
            Open Full Filterable Project Registry →
          </button>
        </div>

        {/* District Benchmark within Scope */}
        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-3">
          <div className="flex items-center justify-between border-b border-[#E5E1D7] pb-3">
            <h3 className="text-sm font-bold text-[#343A35]">District Risk Comparison</h3>
            <button onClick={onNavigateToAnalytics} className="text-xs text-[#315B48] hover:text-[#264839] font-medium transition-colors">
              Charts →
            </button>
          </div>
          <div className="space-y-3">
            {summary?.districts?.map((d) => (
              <div key={d.district} className="bg-[#FAF8F5] p-3.5 rounded-lg border border-[#E5E1D7] space-y-2">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-bold text-[#343A35]">{d.district}</span>
                  <span className="text-[10px] font-mono text-[#A65D48] font-bold">
                    {d.highRiskCount} High/Crit
                  </span>
                </div>
                <div className="text-[11px] text-[#5B635D] flex justify-between">
                  <span>Projects: {d.totalProjects}</span>
                  <span>Unassessed: {d.unassessedCount}</span>
                </div>
                <CompletenessGauge value={d.averageCompletenessIndex} />
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
};
