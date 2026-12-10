import React, { useEffect, useState, useMemo } from 'react';
import {
  Search,
  FolderKanban,
  MapPin,
  GraduationCap,
  HeartPulse,
  Droplets,
  Route,
  Layers,
  ArrowRight,
  IndianRupee,
  TrendingUp,
  Globe,
  ShieldCheck,
  Building2,
  CheckCircle2,
  RefreshCw,
  AlertCircle,
} from 'lucide-react';
import { formatINR } from '../../components/cards/FinancialSummaryCard';
import {
  PublicProjectDetailDto,
  calculateCategoryStats,
  fetchPublicProjectsList,
} from '../../data/publicProjects';

interface GuestDashboardProps {
  onNavigateToMap: () => void;
  onNavigateToListing: (category?: string, searchTerm?: string) => void;
  onSelectProject?: (projectId: string) => void;
}

interface DistrictStat {
  district: string;
  state: string;
  totalProjects: number;
  totalSanctionedAmount: number;
  totalExpenditure: number;
}

export const GuestDashboard: React.FC<GuestDashboardProps> = ({
  onNavigateToMap,
  onNavigateToListing,
}) => {
  const [projects, setProjects] = useState<PublicProjectDetailDto[]>([]);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);
  const [searchInput, setSearchInput] = useState('');

  const loadData = async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchPublicProjectsList();
      // Deduplicate by project id to guarantee zero double counting
      const uniqueMap = new Map<string, PublicProjectDetailDto>();
      data.forEach((p) => {
        if (p && p.id && !uniqueMap.has(p.id)) {
          uniqueMap.set(p.id, p);
        }
      });
      const uniqueList = Array.from(uniqueMap.values());
      setProjects(uniqueList);
    } catch (err: any) {
      setError('Unable to load public project records from the server. Please check your connection.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  // Compute category statistics strictly from actual loaded public project records
  const categoryStats = useMemo(() => calculateCategoryStats(projects), [projects]);

  // Aggregate totals calculated strictly from the actual unique project records
  const totalSanctioned = useMemo(
    () => projects.reduce((acc, p) => acc + (p.sanctionedAmount || 0), 0),
    [projects]
  );
  const totalExpenditure = useMemo(
    () => projects.reduce((acc, p) => acc + (p.cumulativeExpenditure || 0), 0),
    [projects]
  );
  const meanProgress = useMemo(
    () =>
      projects.length > 0
        ? projects.reduce((acc, p) => acc + (p.reportedPhysicalProgressPct || 0), 0) / projects.length
        : 0,
    [projects]
  );

  // Compute district statistics dynamically from actual loaded records
  const districtStats: DistrictStat[] = useMemo(() => {
    const map = new Map<string, DistrictStat>();
    projects.forEach((p) => {
      const dist = p.district || 'Unassigned';
      const st = p.state || 'Uttar Pradesh';
      const existing = map.get(dist);
      if (existing) {
        existing.totalProjects += 1;
        existing.totalSanctionedAmount += p.sanctionedAmount || 0;
        existing.totalExpenditure += p.cumulativeExpenditure || 0;
      } else {
        map.set(dist, {
          district: dist,
          state: st,
          totalProjects: 1,
          totalSanctionedAmount: p.sanctionedAmount || 0,
          totalExpenditure: p.cumulativeExpenditure || 0,
        });
      }
    });
    return Array.from(map.values()).sort((a, b) => b.totalProjects - a.totalProjects);
  }, [projects]);

  const handleSearchSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    onNavigateToListing(undefined, searchInput.trim());
  };

  const categories = [
    {
      id: 'EDUCATION',
      name: 'Education',
      count: categoryStats.EDUCATION,
      icon: <GraduationCap className="h-6 w-6 text-[#315B48]" />,
      badgeBg: 'bg-[#E8EFEA] text-[#264839] border-[#BCD2C4]',
      description: 'Schools, additional classrooms, digital libraries & educational infrastructure',
    },
    {
      id: 'HEALTH',
      name: 'Health',
      count: categoryStats.HEALTH,
      icon: <HeartPulse className="h-6 w-6 text-[#A65D48]" />,
      badgeBg: 'bg-[#F7EEEB] text-[#8C4D3B] border-[#E5CBC3]',
      description: 'Hospitals, medical gas piping, oxygen manifolds & healthcare facilities',
    },
    {
      id: 'DRINKING_WATER',
      name: 'Drinking Water',
      count: categoryStats.DRINKING_WATER,
      icon: <Droplets className="h-6 w-6 text-[#3B596F]" />,
      badgeBg: 'bg-[#EFF4F8] text-[#3B596F] border-[#C6D8E3]',
      description: 'Deep tube wells, solar piped drinking water supply & community tanks',
    },
    {
      id: 'ROADS',
      name: 'Roads',
      count: categoryStats.ROADS,
      icon: <Route className="h-6 w-6 text-[#C18B45]" />,
      badgeBg: 'bg-[#FAF4E8] text-[#9E6E2D] border-[#EAD7BC]',
      description: 'CC roads, interlocking pavement, side drains & rural link connectivity',
    },
    {
      id: 'OTHER',
      name: 'Other',
      count: categoryStats.OTHER,
      icon: <Layers className="h-6 w-6 text-[#5B635D]" />,
      badgeBg: 'bg-[#FAF8F5] text-[#5B635D] border-[#E5E1D7]',
      description: 'Community halls, public lighting, sanitation, irrigation & other eligible works',
    },
  ];

  if (loading) {
    return (
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-16 text-center space-y-3 shadow-sm my-6">
        <RefreshCw className="h-8 w-8 text-[#315B48] animate-spin mx-auto" />
        <h3 className="text-base font-bold text-[#343A35]">Loading Public Development Works...</h3>
        <p className="text-xs text-[#5B635D]">Connecting to authentic public project records</p>
      </div>
    );
  }

  if (error && projects.length === 0) {
    return (
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-16 text-center space-y-4 shadow-sm my-6">
        <AlertCircle className="h-10 w-10 text-[#A65D48] mx-auto" />
        <h3 className="text-base font-bold text-[#343A35]">Public Records Unavailable</h3>
        <p className="text-xs text-[#5B635D] max-w-md mx-auto">{error}</p>
        <button
          onClick={loadData}
          className="inline-flex items-center gap-1.5 px-4 py-2 bg-[#315B48] hover:bg-[#264839] text-white rounded-lg text-xs font-semibold transition"
        >
          <RefreshCw className="h-3.5 w-3.5" />
          <span>Retry Loading</span>
        </button>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* 1. Main Hero Section — Public Development Works */}
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-6 md:p-8 shadow-sm space-y-6">
        <div className="max-w-3xl space-y-3">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-[#E8EFEA] text-[#264839] border border-[#BCD2C4] text-xs font-semibold">
            <ShieldCheck className="h-3.5 w-3.5 text-[#315B48]" />
            <span>Government Transparency & Citizen Access Portal</span>
          </div>
          <h1 className="text-2xl md:text-3xl font-extrabold text-[#343A35] tracking-tight">
            Public Development Works
          </h1>
          <p className="text-sm md:text-base text-[#5B635D] leading-relaxed">
            Explore development works undertaken under the Members of Parliament Local Area Development Scheme (MPLADS). Search projects, view publicly available project information and explore their locations.
          </p>
        </div>

        {/* Prominent Project Search Bar */}
        <form onSubmit={handleSearchSubmit} className="relative max-w-2xl">
          <div className="relative flex items-center">
            <Search className="absolute left-4 h-5 w-5 text-[#858D86]" />
            <input
              type="text"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              placeholder="Search by project name, district, block, village, location or ID (e.g. MPLADS-2024-VNS)..."
              className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-xl pl-12 pr-28 py-3 text-sm text-[#343A35] placeholder-[#858D86] focus:outline-none focus:border-[#315B48] focus:bg-[#FFFFFF] transition-colors shadow-inner"
            />
            <button
              type="submit"
              className="absolute right-2 px-4 py-2 bg-[#315B48] hover:bg-[#264839] text-white rounded-lg text-xs font-semibold transition-colors shadow-sm"
            >
              Search
            </button>
          </div>
          <div className="flex flex-wrap items-center gap-2 mt-2 text-[11px] text-[#858D86]">
            <span>Try searching:</span>
            <button
              type="button"
              onClick={() => onNavigateToListing(undefined, 'Varanasi')}
              className="hover:text-[#315B48] underline decoration-dotted"
            >
              Varanasi
            </button>
            <span>•</span>
            <button
              type="button"
              onClick={() => onNavigateToListing(undefined, 'Community Hall')}
              className="hover:text-[#315B48] underline decoration-dotted"
            >
              Community Hall
            </button>
            <span>•</span>
            <button
              type="button"
              onClick={() => onNavigateToListing(undefined, 'Sewapuri')}
              className="hover:text-[#315B48] underline decoration-dotted"
            >
              Sewapuri School
            </button>
            <span>•</span>
            <button
              type="button"
              onClick={() => onNavigateToListing(undefined, 'Drinking Water')}
              className="hover:text-[#315B48] underline decoration-dotted"
            >
              Drinking Water
            </button>
          </div>
        </form>
      </div>

      {/* 2. Mandatory Five Category Options Grid */}
      <div className="space-y-3">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-base font-bold text-[#343A35]">Browse Works by Category</h2>
            <p className="text-xs text-[#5B635D]">
              Explore development sectors sanctioned under the MPLADS framework.
            </p>
          </div>
          <button
            onClick={() => onNavigateToListing()}
            className="text-xs font-semibold text-[#315B48] hover:text-[#264839] flex items-center space-x-1"
          >
            <span>View All Public Works ({categoryStats.TOTAL})</span>
            <ArrowRight className="h-3.5 w-3.5" />
          </button>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3.5">
          {categories.map((cat) => (
            <div
              key={cat.id}
              onClick={() => onNavigateToListing(cat.id)}
              className="bg-[#FFFFFF] hover:bg-[#FAF8F5] border border-[#E5E1D7] hover:border-[#D4CEBF] p-4 rounded-xl transition cursor-pointer shadow-sm flex flex-col justify-between group space-y-3"
            >
              <div className="space-y-2">
                <div className="flex items-center justify-between">
                  <div className="p-2 rounded-lg bg-[#FAF8F5] group-hover:bg-[#FFFFFF] border border-[#E5E1D7] transition">
                    {cat.icon}
                  </div>
                  <span className={`text-[11px] font-bold px-2 py-0.5 rounded border ${cat.badgeBg}`}>
                    {cat.count === 0 ? '0 Projects' : cat.count === 1 ? '1 Project' : `${cat.count} Projects`}
                  </span>
                </div>
                <div className="font-bold text-sm text-[#343A35] group-hover:text-[#315B48] transition">
                  {cat.name}
                </div>
                <p className="text-[11px] text-[#5B635D] leading-relaxed line-clamp-2">
                  {cat.description}
                </p>
              </div>

              <div className="pt-2 border-t border-[#E5E1D7] flex items-center justify-between text-xs font-semibold text-[#315B48]">
                <span>{cat.count === 0 ? 'No Active Works' : 'Explore Works'}</span>
                <ArrowRight className="h-3.5 w-3.5 transform group-hover:translate-x-1 transition" />
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* 3. High-Level Public Aggregate Statistics (Directly Reconciled with Unique Project Records) */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-[#5B635D] uppercase tracking-wider mb-2">
            <span>Cataloged Public Works</span>
            <FolderKanban className="h-4 w-4 text-[#315B48]" />
          </div>
          <div className="text-3xl font-extrabold text-[#343A35]">{categoryStats.TOTAL}</div>
          <div className="text-xs text-[#5B635D] mt-1">Unique verified public development works</div>
        </div>

        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-[#5B635D] uppercase tracking-wider mb-2">
            <span>Total Sanctioned Allocation</span>
            <IndianRupee className="h-4 w-4 text-[#315B48]" />
          </div>
          <div className="text-2xl font-extrabold text-[#343A35]">{formatINR(totalSanctioned)}</div>
          <div className="text-xs text-[#5B635D] mt-1">Total public funds sanctioned</div>
        </div>

        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-[#5B635D] uppercase tracking-wider mb-2">
            <span>Cumulative Reported Spend</span>
            <TrendingUp className="h-4 w-4 text-[#C18B45]" />
          </div>
          <div className="text-2xl font-extrabold text-[#315B48]">{formatINR(totalExpenditure)}</div>
          <div className="text-xs text-[#5B635D] mt-1">Milestone disbursements released</div>
        </div>

        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-[#5B635D] uppercase tracking-wider mb-2">
            <span>Mean Physical Progress</span>
            <Globe className="h-4 w-4 text-[#315B48]" />
          </div>
          <div className="text-3xl font-extrabold text-[#343A35]">{meanProgress.toFixed(1)}%</div>
          <div className="text-xs text-[#5B635D] mt-1">Reported execution completion rate</div>
        </div>
      </div>

      {/* 4. District Summary & GIS Map Navigation Banner */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-stretch">
        {/* District Statistics Table */}
        <div className="lg:col-span-7 bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-3 flex flex-col justify-between">
          <div>
            <div className="flex items-center justify-between border-b border-[#E5E1D7] pb-3 mb-3">
              <h3 className="text-sm font-bold text-[#343A35] flex items-center space-x-2">
                <Building2 className="h-4 w-4 text-[#315B48]" />
                <span>District-Wise Development Statistics</span>
              </h3>
              <span className="text-[11px] text-[#5B635D]">Official Administrative Data</span>
            </div>

            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="bg-[#FAF8F5] text-[#5B635D] uppercase tracking-wider text-[10px] border-b border-[#E5E1D7]">
                  <tr>
                    <th className="py-2.5 px-3">District</th>
                    <th className="py-2.5 px-2">State</th>
                    <th className="py-2.5 px-2">Works</th>
                    <th className="py-2.5 px-2">Sanctioned</th>
                    <th className="py-2.5 px-2">Reported Spend</th>
                    <th className="py-2.5 px-2 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[#E5E1D7]">
                  {districtStats.map((d) => (
                    <tr key={d.district} className="hover:bg-[#FAF8F5] transition-colors">
                      <td className="py-2.5 px-3 font-semibold text-[#343A35]">{d.district}</td>
                      <td className="py-2.5 px-2 text-[#5B635D]">{d.state}</td>
                      <td className="py-2.5 px-2 font-mono font-bold text-[#343A35]">{d.totalProjects}</td>
                      <td className="py-2.5 px-2 text-[#5B635D]">{formatINR(d.totalSanctionedAmount)}</td>
                      <td className="py-2.5 px-2 font-semibold text-[#315B48]">{formatINR(d.totalExpenditure)}</td>
                      <td className="py-2.5 px-2 text-right">
                        <button
                          onClick={() => onNavigateToListing(undefined, d.district)}
                          className="text-[11px] font-semibold text-[#315B48] hover:underline"
                        >
                          View Works →
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          <div className="pt-3 border-t border-[#E5E1D7] flex items-center justify-between text-xs text-[#5B635D]">
            <span>Data reconciled with District Authority &amp; Treasury records</span>
            <button
              onClick={() => onNavigateToListing()}
              className="text-[#315B48] font-semibold hover:underline"
            >
              Browse Complete Directory →
            </button>
          </div>
        </div>

        {/* GIS Map Promo Banner */}
        <div className="lg:col-span-5 bg-[#FAF8F5] border border-[#E5E1D7] rounded-xl p-5 shadow-sm flex flex-col justify-between space-y-4">
          <div className="space-y-2.5">
            <div className="h-10 w-10 rounded-lg bg-[#E8EFEA] border border-[#BCD2C4] flex items-center justify-center text-[#315B48]">
              <MapPin className="h-5 w-5" />
            </div>
            <h3 className="text-base font-bold text-[#343A35]">
              Interactive GIS Evidence Explorer
            </h3>
            <p className="text-xs text-[#5B635D] leading-relaxed">
              Explore geotagged project sites on the GIS map with verified GPS coordinates, proximity buffer rings (50m / 100m / 250m), and photographic evidence.
            </p>
            <div className="space-y-1.5 pt-1 text-xs text-[#5B635D]">
              <div className="flex items-center space-x-2">
                <CheckCircle2 className="h-3.5 w-3.5 text-[#315B48]" />
                <span>Satellite and OpenStreetMap geographic layers</span>
              </div>
              <div className="flex items-center space-x-2">
                <CheckCircle2 className="h-3.5 w-3.5 text-[#315B48]" />
                <span>Geotagged camera photos with verified EXIF</span>
              </div>
              <div className="flex items-center space-x-2">
                <CheckCircle2 className="h-3.5 w-3.5 text-[#315B48]" />
                <span>Proximity analysis for co-located public assets</span>
              </div>
            </div>
          </div>

          <button
            onClick={onNavigateToMap}
            className="w-full py-2.5 bg-[#315B48] hover:bg-[#264839] text-white rounded-lg text-xs font-semibold shadow-sm transition flex items-center justify-center space-x-2"
          >
            <span>Launch Public GIS Map Explorer</span>
            <ArrowRight className="h-4 w-4" />
          </button>
        </div>
      </div>

      {/* 5. Citizen Information Section */}
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-3">
        <h3 className="text-sm font-bold text-[#343A35] flex items-center space-x-2 border-b border-[#E5E1D7] pb-3">
          <ShieldCheck className="h-4 w-4 text-[#315B48]" />
          <span>About Public Development Works (MPLADS)</span>
        </h3>
        <div className="text-xs text-[#5B635D] leading-relaxed space-y-2">
          <p>
            Under the Members of Parliament Local Area Development Scheme (MPLADS), Members of Parliament recommend development works of developmental nature with emphasis on the creation of durable community assets based on local felt needs.
          </p>
          <div className="grid grid-cols-1 md:grid-cols-3 gap-3 pt-1">
            <div className="bg-[#FAF8F5] p-3 rounded-lg border border-[#E5E1D7] space-y-1">
              <div className="font-semibold text-[#343A35]">1. Recommendation</div>
              <p className="text-[11px] text-[#5B635D]">
                Hon'ble Members of Parliament recommend eligible local development works to the District Authority.
              </p>
            </div>
            <div className="bg-[#FAF8F5] p-3 rounded-lg border border-[#E5E1D7] space-y-1">
              <div className="font-semibold text-[#343A35]">2. Administrative Sanction</div>
              <p className="text-[11px] text-[#5B635D]">
                District Administration examines feasibility, issues formal sanction orders, and appoints implementing agencies.
              </p>
            </div>
            <div className="bg-[#FAF8F5] p-3 rounded-lg border border-[#E5E1D7] space-y-1">
              <div className="font-semibold text-[#343A35]">3. Field Verification & Handover</div>
              <p className="text-[11px] text-[#5B635D]">
                Engineers conduct physical site inspections, upload photographic evidence, and hand over completed assets for community use.
              </p>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default GuestDashboard;
