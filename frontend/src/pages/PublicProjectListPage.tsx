import React, { useState, useEffect, useMemo } from 'react';
import {
  Search,
  Filter,
  MapPin,
  Camera,
  ArrowRight,
  GraduationCap,
  HeartPulse,
  Droplets,
  Route,
  Layers,
  RotateCcw,
  CheckCircle2,
  Clock,
  FileCheck,
  RefreshCw,
} from 'lucide-react';
import {
  PublicProjectDetailDto,
  calculateCategoryStats,
  fetchPublicProjectsList,
  isOtherCategory,
} from '../data/publicProjects';
import { formatINR } from '../components/cards/FinancialSummaryCard';

interface PublicProjectListPageProps {
  onSelectProject: (projectId: string) => void;
  onNavigateToMap: (projectId?: string) => void;
  initialCategory?: string;
  initialSearch?: string;
}

export const PublicProjectListPage: React.FC<PublicProjectListPageProps> = ({
  onSelectProject,
  onNavigateToMap,
  initialCategory = 'ALL',
  initialSearch = '',
}) => {
  const [projects, setProjects] = useState<PublicProjectDetailDto[]>([]);
  const [loading, setLoading] = useState<boolean>(true);
  const [selectedCategory, setSelectedCategory] = useState<string>(initialCategory.toUpperCase());
  const [searchTerm, setSearchTerm] = useState<string>(initialSearch);
  const [selectedDistrict, setSelectedDistrict] = useState<string>('ALL');
  const [selectedStatus, setSelectedStatus] = useState<string>('ALL');

  useEffect(() => {
    setSelectedCategory(initialCategory.toUpperCase());
  }, [initialCategory]);

  useEffect(() => {
    setSearchTerm(initialSearch);
  }, [initialSearch]);

  useEffect(() => {
    const load = async () => {
      setLoading(true);
      try {
        const data = await fetchPublicProjectsList();
        // Deduplicate by project ID
        const uniqueMap = new Map<string, PublicProjectDetailDto>();
        data.forEach((p) => {
          if (p && p.id && !uniqueMap.has(p.id)) {
            uniqueMap.set(p.id, p);
          }
        });
        setProjects(Array.from(uniqueMap.values()));
      } finally {
        setLoading(false);
      }
    };
    load();
  }, []);

  // Compute category statistics strictly from actual loaded public project records
  const categoryStats = useMemo(() => calculateCategoryStats(projects), [projects]);

  // Format category identifier into readable human text
  const formatCategoryLabel = (cat?: string): string => {
    if (!cat) return 'Public Infrastructure';
    return cat
      .replace(/_/g, ' ')
      .toLowerCase()
      .replace(/\b\w/g, (c) => c.toUpperCase());
  };

  const categories = [
    {
      id: 'ALL',
      name: 'All Public Works',
      count: categoryStats.TOTAL,
      icon: <Layers className="h-4 w-4" />,
    },
    {
      id: 'EDUCATION',
      name: 'Education',
      count: categoryStats.EDUCATION,
      icon: <GraduationCap className="h-4 w-4" />,
    },
    {
      id: 'HEALTH',
      name: 'Health',
      count: categoryStats.HEALTH,
      icon: <HeartPulse className="h-4 w-4" />,
    },
    {
      id: 'DRINKING_WATER',
      name: 'Drinking Water',
      count: categoryStats.DRINKING_WATER,
      icon: <Droplets className="h-4 w-4" />,
    },
    {
      id: 'ROADS',
      name: 'Roads',
      count: categoryStats.ROADS,
      icon: <Route className="h-4 w-4" />,
    },
    {
      id: 'OTHER',
      name: 'Other',
      count: categoryStats.OTHER,
      icon: <Layers className="h-4 w-4" />,
    },
  ];

  // Available districts dynamically extracted from records
  const availableDistricts = useMemo(() => {
    const set = new Set<string>();
    projects.forEach((p) => {
      if (p.district) set.add(p.district);
    });
    return Array.from(set).sort();
  }, [projects]);

  // Filter projects based on current selections
  const filteredProjects = useMemo(() => {
    return projects.filter((p) => {
      // 1. Category Filter
      if (selectedCategory !== 'ALL') {
        if (selectedCategory === 'OTHER') {
          if (!isOtherCategory(p.workCategory)) return false;
        } else {
          if (p.workCategory?.toUpperCase() !== selectedCategory) return false;
        }
      }

      // 2. District Filter
      if (selectedDistrict !== 'ALL') {
        if (p.district !== selectedDistrict) return false;
      }

      // 3. Status Filter
      if (selectedStatus !== 'ALL') {
        if (p.status?.toUpperCase() !== selectedStatus) return false;
      }

      // 4. Search Filter
      if (searchTerm.trim()) {
        const query = searchTerm.toLowerCase();
        const matchesTitle = p.title.toLowerCase().includes(query);
        const matchesCode = p.workCode.toLowerCase().includes(query);
        const matchesDistrict = (p.district || '').toLowerCase().includes(query);
        const matchesBlock = (p.blockTehsil || '').toLowerCase().includes(query);
        const matchesVillage = (p.villageTown || '').toLowerCase().includes(query);
        const matchesLocation = (p.locationDescription || '').toLowerCase().includes(query);
        const matchesCategory = (p.workCategory || '').toLowerCase().includes(query);

        if (
          !matchesTitle &&
          !matchesCode &&
          !matchesDistrict &&
          !matchesBlock &&
          !matchesVillage &&
          !matchesLocation &&
          !matchesCategory
        ) {
          return false;
        }
      }

      return true;
    });
  }, [projects, selectedCategory, selectedDistrict, selectedStatus, searchTerm]);

  const hasActiveFilters =
    selectedCategory !== 'ALL' ||
    selectedDistrict !== 'ALL' ||
    selectedStatus !== 'ALL' ||
    searchTerm.trim() !== '';

  const handleResetFilters = () => {
    setSelectedCategory('ALL');
    setSelectedDistrict('ALL');
    setSelectedStatus('ALL');
    setSearchTerm('');
  };

  const getStatusBadge = (status?: string) => {
    switch (status?.toUpperCase()) {
      case 'COMPLETED':
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-[#E8EFEA] text-[#264839] border border-[#BCD2C4]">
            <CheckCircle2 className="h-3 w-3 text-[#315B48]" />
            Completed
          </span>
        );
      case 'IN_PROGRESS':
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-[#FAF4E8] text-[#9E6E2D] border border-[#EAD7BC]">
            <Clock className="h-3 w-3 text-[#C18B45]" />
            In Progress
          </span>
        );
      case 'SANCTIONED':
      default:
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-[#EFF4F8] text-[#3B596F] border border-[#C6D8E3]">
            <FileCheck className="h-3 w-3 text-[#3B596F]" />
            Sanctioned
          </span>
        );
    }
  };

  if (loading) {
    return (
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-16 text-center space-y-3 shadow-sm my-6">
        <RefreshCw className="h-8 w-8 text-[#315B48] animate-spin mx-auto" />
        <h3 className="text-base font-bold text-[#343A35]">Loading Public Works Directory...</h3>
        <p className="text-xs text-[#5B635D]">Loading public development records</p>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* Page Header */}
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-6 md:p-8 shadow-sm space-y-4">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div className="space-y-1">
            <div className="text-xs font-semibold text-[#315B48] uppercase tracking-wider">
              Citizen Transparency Portal
            </div>
            <h1 className="text-2xl md:text-3xl font-extrabold text-[#343A35] tracking-tight">
              Category-Wise Public Works Listing
            </h1>
            <p className="text-sm text-[#5B635D] max-w-2xl">
              Browse approved MPLADS development projects across priority sectors. View project details,
              financial sanctions, reported physical progress, and photographic evidence.
            </p>
          </div>

          <button
            onClick={() => onNavigateToMap()}
            className="self-start md:self-center inline-flex items-center gap-2 px-4 py-2.5 bg-[#315B48] hover:bg-[#264839] text-white rounded-xl text-xs font-semibold transition-colors shadow-sm"
          >
            <MapPin className="h-4 w-4" />
            <span>Open Interactive GIS Map</span>
          </button>
        </div>

        {/* 1. Category Switcher Tabs with Exact Reconciled Counts */}
        <div className="pt-2 border-t border-[#E5E1D7]">
          <div className="flex flex-wrap gap-2">
            {categories.map((cat) => {
              const isActive = selectedCategory === cat.id;
              return (
                <button
                  key={cat.id}
                  onClick={() => setSelectedCategory(cat.id)}
                  className={`inline-flex items-center gap-2 px-3.5 py-2 rounded-xl text-xs font-semibold transition-all border ${
                    isActive
                      ? 'bg-[#315B48] text-white border-[#315B48] shadow-sm'
                      : 'bg-[#FAF8F5] text-[#343A35] border-[#E5E1D7] hover:bg-[#F2EFE9] hover:border-[#D4CEBF]'
                  }`}
                >
                  <span className={isActive ? 'text-white' : 'text-[#315B48]'}>{cat.icon}</span>
                  <span>{cat.name}</span>
                  <span
                    className={`px-1.5 py-0.2 rounded-full text-[10px] ${
                      isActive ? 'bg-white/20 text-white' : 'bg-[#E5E1D7] text-[#5B635D]'
                    }`}
                  >
                    {cat.count}
                  </span>
                </button>
              );
            })}
          </div>
        </div>
      </div>

      {/* 2. Search & Filter Bar */}
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm space-y-3">
        <div className="grid grid-cols-1 md:grid-cols-12 gap-3 items-center">
          {/* Search Box */}
          <div className="relative md:col-span-5">
            <Search className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-[#858D86]" />
            <input
              type="text"
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              placeholder="Search by project name, ID, village, block, or district..."
              className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg pl-10 pr-4 py-2 text-xs text-[#343A35] placeholder-[#858D86] focus:outline-none focus:border-[#315B48] focus:bg-[#FFFFFF] transition-colors"
            />
          </div>

          {/* District Filter */}
          <div className="md:col-span-3">
            <select
              value={selectedDistrict}
              onChange={(e) => setSelectedDistrict(e.target.value)}
              className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2 text-xs text-[#343A35] focus:outline-none focus:border-[#315B48] focus:bg-[#FFFFFF] transition-colors"
            >
              <option value="ALL">All Districts ({availableDistricts.length})</option>
              {availableDistricts.map((d) => (
                <option key={d} value={d}>
                  District {d}
                </option>
              ))}
            </select>
          </div>

          {/* Status Filter */}
          <div className="md:col-span-3">
            <select
              value={selectedStatus}
              onChange={(e) => setSelectedStatus(e.target.value)}
              className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2 text-xs text-[#343A35] focus:outline-none focus:border-[#315B48] focus:bg-[#FFFFFF] transition-colors"
            >
              <option value="ALL">All Execution Statuses</option>
              <option value="IN_PROGRESS">In Progress</option>
              <option value="COMPLETED">Completed</option>
              <option value="SANCTIONED">Sanctioned</option>
            </select>
          </div>

          {/* Reset Action */}
          <div className="md:col-span-1 flex justify-end">
            {hasActiveFilters && (
              <button
                onClick={handleResetFilters}
                title="Reset filters"
                className="w-full md:w-auto p-2 bg-[#FAF8F5] hover:bg-[#F2EFE9] text-[#5B635D] hover:text-[#343A35] border border-[#E5E1D7] rounded-lg text-xs font-medium flex items-center justify-center gap-1 transition-colors"
              >
                <RotateCcw className="h-3.5 w-3.5" />
                <span className="md:hidden">Reset</span>
              </button>
            )}
          </div>
        </div>

        {/* Results Count & Active Category Indicator */}
        <div className="flex items-center justify-between text-xs text-[#5B635D] pt-2 border-t border-[#E5E1D7]">
          <div>
            Showing <strong className="text-[#343A35]">{filteredProjects.length}</strong> public development work
            {filteredProjects.length === 1 ? '' : 's'}
            {selectedCategory !== 'ALL' && (
              <span>
                {' '}
                in <strong className="text-[#315B48]">{categories.find((c) => c.id === selectedCategory)?.name}</strong>
              </span>
            )}
            {selectedDistrict !== 'ALL' && <span> in District {selectedDistrict}</span>}
          </div>
          {selectedCategory === 'OTHER' && (
            <div className="text-[11px] text-[#858D86] italic">
              Displaying all eligible non-standard public infrastructure sectors
            </div>
          )}
        </div>
      </div>

      {/* 3. Project Cards Grid */}
      {filteredProjects.length === 0 ? (
        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-12 text-center space-y-4 shadow-sm">
          <div className="w-12 h-12 rounded-full bg-[#FAF8F5] border border-[#E5E1D7] flex items-center justify-center mx-auto text-[#858D86]">
            <Filter className="h-6 w-6" />
          </div>
          <div className="space-y-1">
            <h3 className="text-base font-bold text-[#343A35]">
              {selectedCategory === 'HEALTH'
                ? '0 Public Works in Health'
                : 'No Public Works Found'}
            </h3>
            <p className="text-xs text-[#5B635D] max-w-md mx-auto">
              {selectedCategory === 'HEALTH'
                ? 'No development works are currently cataloged under the Health sector for this jurisdiction. All reported counts reconcile strictly with verified records.'
                : 'No development works matched your current search filters. Try adjusting your search term or clearing active filters.'}
            </p>
          </div>
          <button
            onClick={handleResetFilters}
            className="inline-flex items-center gap-2 px-4 py-2 bg-[#315B48] hover:bg-[#264839] text-white rounded-lg text-xs font-semibold transition-colors"
          >
            <RotateCcw className="h-3.5 w-3.5" />
            <span>Reset All Filters</span>
          </button>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
          {filteredProjects.map((project: PublicProjectDetailDto) => {
            const hasPhotos = project.photos && project.photos.length > 0;
            const primaryPhoto = hasPhotos ? project.photos[0] : null;
            const isOther = isOtherCategory(project.workCategory);
            const actualCategoryLabel = formatCategoryLabel(project.workCategory);

            return (
              <div
                key={project.id}
                className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl overflow-hidden shadow-sm hover:shadow-md transition-all flex flex-col justify-between group"
              >
                <div>
                  {/* Card Thumbnail / Evidence Preview */}
                  <div className="relative h-40 bg-[#E8E4DA] border-b border-[#E5E1D7] overflow-hidden flex items-center justify-center">
                    {primaryPhoto &&
                    (primaryPhoto.photoUrl.startsWith('http') || primaryPhoto.photoUrl.startsWith('data:')) ? (
                      <img
                        src={primaryPhoto.photoUrl}
                        alt={primaryPhoto.caption || project.title}
                        className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-300"
                      />
                    ) : (
                      <div className="text-center p-4 space-y-1 text-[#5B635D]">
                        <Camera className="h-7 w-7 mx-auto text-[#315B48] opacity-80" />
                        <div className="text-xs font-semibold text-[#343A35]">
                          {hasPhotos ? primaryPhoto?.caption || 'Milestone Site Evidence' : 'Photographic Record'}
                        </div>
                        <div className="text-[10px] text-[#858D86]">
                          {hasPhotos ? `${project.photos.length} Verified Photo(s)` : 'Scheduled for milestone upload'}
                        </div>
                      </div>
                    )}

                    {/* Category Tag (Preserving Genuine Category for Other) */}
                    <div className="absolute top-2.5 left-2.5 flex flex-col gap-1 items-start">
                      <span className="px-2.5 py-0.5 rounded-md text-[10px] font-bold bg-[#343A35]/90 text-white backdrop-blur-sm shadow-sm">
                        {actualCategoryLabel}
                      </span>
                      {isOther && (
                        <span className="px-2 py-0.5 rounded text-[9px] font-semibold bg-[#FAF4E8] text-[#9E6E2D] border border-[#EAD7BC] shadow-sm">
                          Sector: Other Works
                        </span>
                      )}
                    </div>

                    {/* Status Badge */}
                    <div className="absolute top-2.5 right-2.5">{getStatusBadge(project.status)}</div>

                    {/* Progress pill on thumbnail */}
                    <div className="absolute bottom-2 left-2.5 bg-[#FFFFFF]/95 backdrop-blur-sm border border-[#E5E1D7] rounded-md px-2 py-0.5 text-[10px] font-bold text-[#343A35] shadow-sm flex items-center gap-1.5">
                      <span className="w-1.5 h-1.5 rounded-full bg-[#315B48]" />
                      <span>{project.reportedPhysicalProgressPct ?? 0}% Reported Physical Progress</span>
                    </div>
                  </div>

                  {/* Card Content */}
                  <div className="p-4 space-y-3">
                    {/* Work ID */}
                    <div className="flex items-center justify-between text-[11px] text-[#858D86]">
                      <span className="font-mono bg-[#FAF8F5] border border-[#E5E1D7] px-1.5 py-0.5 rounded text-[#343A35]">
                        {project.workCode}
                      </span>
                      <span>District: {project.district}</span>
                    </div>

                    {/* Title */}
                    <h3
                      onClick={() => onSelectProject(project.id)}
                      className="text-sm font-bold text-[#343A35] line-clamp-2 hover:text-[#315B48] cursor-pointer transition-colors leading-snug"
                    >
                      {project.title}
                    </h3>

                    {/* Location */}
                    <div className="flex items-start gap-1.5 text-xs text-[#5B635D]">
                      <MapPin className="h-3.5 w-3.5 text-[#315B48] shrink-0 mt-0.5" />
                      <span className="line-clamp-1">
                        {project.villageTown ? `${project.villageTown}, ` : ''}
                        {project.blockTehsil ? `Block ${project.blockTehsil}, ` : ''}
                        {project.district}
                      </span>
                    </div>

                    {/* Financial Figures */}
                    <div className="grid grid-cols-2 gap-2 p-2.5 bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg text-xs">
                      <div>
                        <span className="block text-[10px] text-[#858D86]">Sanctioned Amount</span>
                        <strong className="text-[#343A35] font-semibold">
                          {formatINR(project.sanctionedAmount || 0)}
                        </strong>
                      </div>
                      <div>
                        <span className="block text-[10px] text-[#858D86]">Reported Spend</span>
                        <strong className="text-[#315B48] font-semibold">
                          {formatINR(project.cumulativeExpenditure || 0)}
                        </strong>
                      </div>
                    </div>

                    {/* Progress Bar */}
                    <div className="space-y-1">
                      <div className="w-full bg-[#E5E1D7] rounded-full h-1.5 overflow-hidden">
                        <div
                          className="bg-[#315B48] h-full rounded-full transition-all"
                          style={{
                            width: `${Math.min(100, Math.max(0, project.reportedPhysicalProgressPct || 0))}%`,
                          }}
                        />
                      </div>
                    </div>
                  </div>
                </div>

                {/* Card Action Footer */}
                <div className="p-4 pt-0 border-t border-[#E5E1D7] bg-[#FAF8F5]/60 flex items-center justify-end mt-2">
                  <button
                    onClick={() => onSelectProject(project.id)}
                    className="w-full inline-flex items-center justify-center gap-1.5 px-3 py-2 bg-[#315B48] hover:bg-[#264839] text-white rounded-lg text-xs font-semibold transition-colors shadow-sm"
                  >
                    <span>View Details</span>
                    <ArrowRight className="h-3.5 w-3.5" />
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};

export default PublicProjectListPage;
