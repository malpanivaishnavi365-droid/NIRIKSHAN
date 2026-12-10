import React, { useEffect, useState } from 'react';
import {
  BarChart3,
  MapPin,
  Database,
  PieChart,
  RefreshCw,
} from 'lucide-react';
import { MethodologyBanner } from '../components/MethodologyBanner';
import { formatINR } from '../components/cards/FinancialSummaryCard';
import { AnalyticsSummaryDto } from '../types/project';
import { fetchAnalyticsSummary } from '../api/analytics';

export const AnalyticsPage: React.FC = () => {
  const [summary, setSummary] = useState<AnalyticsSummaryDto | null>(null);
  const [loading, setLoading] = useState(true);

  const loadData = async () => {
    setLoading(true);
    try {
      const data = await fetchAnalyticsSummary();
      setSummary(data);
    } catch {
      // Mock analytics data for interactive demonstration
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
          COMMUNITY_INFRASTRUCTURE: 9,
          EDUCATION: 6,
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
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
    window.addEventListener('nirikshan_user_changed', loadData);
    return () => window.removeEventListener('nirikshan_user_changed', loadData);
  }, []);

  return (
    <div className="space-y-6">
      <MethodologyBanner />

      {/* Top Header */}
      <div className="flex items-center justify-between">
        <div>
          <h2 className="text-lg font-bold text-[#343A35] flex items-center space-x-2">
            <BarChart3 className="h-5 w-5 text-[#315B48]" />
            <span>District & Portfolio Verification Intelligence</span>
          </h2>
          <p className="text-xs text-[#5B635D]">
            Multi-district verification queue prioritization, expenditure tracking, and data completeness metrics.
          </p>
        </div>

        <button
          onClick={loadData}
          className="bg-[#FAF8F5] hover:bg-[#F2EFE9] border border-[#E5E1D7] text-[#343A35] px-3 py-1.5 rounded-lg text-xs font-semibold flex items-center space-x-1.5 transition shadow-sm"
        >
          <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
          <span>Refresh Analytics</span>
        </button>
      </div>

      {/* District Comparison Table */}
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl overflow-hidden shadow-sm">
        <div className="px-5 py-3 border-b border-[#E5E1D7] flex items-center justify-between text-xs">
          <span className="font-bold text-[#343A35] flex items-center space-x-2">
            <MapPin className="h-4 w-4 text-[#315B48]" />
            <span>District Verification Prioritization Table</span>
          </span>
          <span className="text-[11px] text-[#5B635D]">
            {summary?.districts.length} Authorized Districts
          </span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-[#FAF8F5] text-[#5B635D] uppercase tracking-wider text-[10px] border-b border-[#E5E1D7]">
              <tr>
                <th className="py-3 px-4">District / State</th>
                <th className="py-3 px-3">Total Works</th>
                <th className="py-3 px-3">Critical / High</th>
                <th className="py-3 px-3">Moderate</th>
                <th className="py-3 px-3">Low</th>
                <th className="py-3 px-3">Unassessed</th>
                <th className="py-3 px-3">Sanctioned Cost</th>
                <th className="py-3 px-3">Spent to Date</th>
                <th className="py-3 px-4">Avg C_data</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#E5E1D7]">
              {summary?.districts.map((d) => (
                <tr key={d.district} className="hover:bg-[#FAF8F5]">
                  <td className="py-3 px-4">
                    <div className="font-bold text-[#343A35]">{d.district}</div>
                    <div className="text-[10px] text-[#5B635D]">{d.state}</div>
                  </td>
                  <td className="py-3 px-3 font-mono font-bold text-[#343A35]">{d.totalProjects}</td>
                  <td className="py-3 px-3 font-mono font-bold text-[#8C4D3B]">
                    <span className="px-2 py-0.5 rounded bg-[#F7EEEB] border border-[#E5CBC3]">
                      {d.highRiskCount}
                    </span>
                  </td>
                  <td className="py-3 px-3 font-mono text-[#9E6E2D] font-bold">{d.moderateRiskCount}</td>
                  <td className="py-3 px-3 font-mono text-[#264839] font-bold">{d.lowRiskCount}</td>
                  <td className="py-3 px-3 font-mono text-[#5B635D]">{d.unassessedCount}</td>
                  <td className="py-3 px-3 text-[#343A35] font-semibold">
                    {formatINR(d.totalSanctionedAmount)}
                  </td>
                  <td className="py-3 px-3 text-[#315B48] font-semibold">
                    {formatINR(d.totalExpenditure)}
                  </td>
                  <td className="py-3 px-4 font-mono font-bold text-[#315B48]">
                    {(d.averageCompletenessIndex * 100).toFixed(1)}%
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* Two Column Cards: Category Distribution & Completeness Status */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
        {/* Work Category Breakdown */}
        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 space-y-4 shadow-sm">
          <h3 className="text-xs font-bold text-[#343A35] uppercase tracking-wider flex items-center space-x-2">
            <PieChart className="h-4 w-4 text-[#315B48]" />
            <span>Distribution by Work Category</span>
          </h3>

          <div className="space-y-3">
            {summary &&
              Object.entries(summary.workCategoryDistribution || {}).map(([cat, count]) => {
                const pct = summary.totalProjects > 0 ? (count / summary.totalProjects) * 100 : 0;
                return (
                  <div key={cat} className="space-y-1 text-xs">
                    <div className="flex justify-between text-[#343A35]">
                      <span className="font-medium">{cat.replace(/_/g, ' ')}</span>
                      <span className="font-mono text-[#5B635D]">
                        {count} ({pct.toFixed(0)}%)
                      </span>
                    </div>
                    <div className="w-full bg-[#E5E1D7] rounded-full h-2 overflow-hidden border border-[#D4CEBF]">
                      <div
                        className="bg-[#315B48] h-full rounded-full"
                        style={{ width: `${pct}%` }}
                      />
                    </div>
                  </div>
                );
              })}
          </div>
        </div>

        {/* Data Completeness Evaluation */}
        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 space-y-4 shadow-sm">
          <h3 className="text-xs font-bold text-[#343A35] uppercase tracking-wider flex items-center space-x-2">
            <Database className="h-4 w-4 text-[#C18B45]" />
            <span>Evidence Completeness Breakdown</span>
          </h3>

          <div className="space-y-3">
            <div className="bg-[#FAF8F5] p-3.5 rounded-lg border border-[#BCD2C4] space-y-1">
              <div className="flex justify-between text-xs font-semibold">
                <span className="text-[#264839]">Complete Evidence Available</span>
                <span className="font-mono text-[#315B48] font-bold">
                  {summary?.completenessDistribution?.COMPLETE_EVALUATION ?? 0}
                </span>
              </div>
              <p className="text-[11px] text-[#5B635D] leading-relaxed">
                Projects with validated Measurement Books, PFMS vouchers, and geotagged photographic records.
              </p>
            </div>

            <div className="bg-[#FAF8F5] p-3.5 rounded-lg border border-[#EAD7BC] space-y-1">
              <div className="flex justify-between text-xs font-semibold">
                <span className="text-[#9E6E2D]">Field Verification Recommended</span>
                <span className="font-mono text-[#C18B45] font-bold">
                  {summary?.completenessDistribution
                    ?.INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED ?? 0}
                </span>
              </div>
              <p className="text-[11px] text-[#5B635D] leading-relaxed">
                Projects lacking recent measurement entries or stage photographs. Inspection teams prioritized to gather physical ground evidence.
              </p>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
