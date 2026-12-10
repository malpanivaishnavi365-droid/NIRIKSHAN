import React, { useEffect, useState, useMemo } from 'react';
import { MapContainer, TileLayer, CircleMarker, Popup, Circle, Polyline, useMap } from 'react-leaflet';
import 'leaflet/dist/leaflet.css';
import {
  Layers,
  MapPin,
  Camera,
  Calendar,
  AlertCircle,
  RefreshCw,
  Navigation,
  ShieldCheck,
  Building,
  ChevronRight,
  AlertTriangle,
  ArrowLeft,
} from 'lucide-react';
import { ProjectSummaryDto, PhotoEvidenceDto } from '../types/project';
import { formatINR } from '../components/cards/FinancialSummaryCard';
import { fetchProjects, fetchProjectEvidence } from '../api/projects';
import { fetchPublicProjectsApi } from '../api/citizen';
import { useActiveUser } from '../hooks/useActiveUser';
import {
  CANONICAL_PUBLIC_PROJECTS,
  isOtherCategory,
} from '../data/publicProjects';

interface ProjectMapPageProps {
  onSelectProject?: (projectId: string) => void;
  initialProjectId?: string;
  initialCategory?: string;
  initialSearch?: string;
}

const hasValidCoordinates = (p: ProjectSummaryDto): boolean =>
  typeof p.latitude === 'number' &&
  typeof p.longitude === 'number' &&
  Number.isFinite(p.latitude) &&
  Number.isFinite(p.longitude) &&
  Math.abs(p.latitude) <= 90 &&
  Math.abs(p.longitude) <= 180 &&
  !(p.latitude === 0 && p.longitude === 0);

// Haversine formula to compute geodesic distance in meters between two coordinates
export const calculateDistanceMeters = (lat1: number, lon1: number, lat2: number, lon2: number): number => {
  const R = 6371e3; // Earth radius in meters
  const phi1 = (lat1 * Math.PI) / 180;
  const phi2 = (lat2 * Math.PI) / 180;
  const deltaPhi = ((lat2 - lat1) * Math.PI) / 180;
  const deltaLambda = ((lon2 - lon1) * Math.PI) / 180;
  const a =
    Math.sin(deltaPhi / 2) * Math.sin(deltaPhi / 2) +
    Math.cos(phi1) * Math.cos(phi2) * Math.sin(deltaLambda / 2) * Math.sin(deltaLambda / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  return Math.round(R * c);
};

// Ground-truth fallback evidence repository derived from canonical project dataset
const FIXTURE_EVIDENCE: Record<string, PhotoEvidenceDto[]> = CANONICAL_PUBLIC_PROJECTS.reduce(
  (acc, p) => {
    acc[p.id] = p.photos || [];
    return acc;
  },
  {} as Record<string, PhotoEvidenceDto[]>
);

// MapController to handle container resize invalidation and camera view animation
const MapResizeController: React.FC<{
  districtCenter: [number, number];
  targetPosition: [number, number] | null;
  targetZoom?: number;
}> = ({ districtCenter, targetPosition, targetZoom }) => {
  const map = useMap();

  useEffect(() => {
    // Invalidate container size across layout settle windows
    map.invalidateSize();
    const timers = [
      setTimeout(() => map.invalidateSize(), 50),
      setTimeout(() => map.invalidateSize(), 150),
      setTimeout(() => map.invalidateSize(), 350),
      setTimeout(() => map.invalidateSize(), 700),
    ];

    const onResize = () => map.invalidateSize();
    window.addEventListener('resize', onResize);
    return () => {
      timers.forEach(clearTimeout);
      window.removeEventListener('resize', onResize);
    };
  }, [map]);

  useEffect(() => {
    if (targetPosition) {
      map.flyTo(targetPosition, targetZoom || 15, { duration: 0.8 });
    } else {
      map.setView(districtCenter, 12, { animate: true });
    }
  }, [districtCenter, targetPosition, targetZoom, map]);

  return null;
};

export const ProjectMapPage: React.FC<ProjectMapPageProps> = ({
  onSelectProject,
  initialProjectId,
  initialCategory = 'ALL',
  initialSearch = '',
}) => {
  const activeUser = useActiveUser();
  const isPrivilegedUser = activeUser.role !== 'GUEST' && activeUser.role !== 'FIELD_INSPECTOR';

  // Read target project ID from prop OR URL search parameter
  const queryProjectId = useMemo(() => {
    if (initialProjectId) return initialProjectId;
    try {
      const params = new URLSearchParams(window.location.search);
      return params.get('project') || undefined;
    } catch {
      return undefined;
    }
  }, [initialProjectId]);

  const [projects, setProjects] = useState<ProjectSummaryDto[]>([]);
  const [districtFilter, setDistrictFilter] = useState<string>(() => {
    if (queryProjectId) {
      const match = CANONICAL_PUBLIC_PROJECTS.find(
        (p) => p.id === queryProjectId || p.workCode === queryProjectId
      );
      if (match?.district) return match.district;
    }
    return 'Varanasi';
  });
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [categoryFilter, setCategoryFilter] = useState<string>(() =>
    initialProjectId ? 'ALL' : (initialCategory || 'ALL').toUpperCase()
  );
  const [searchQuery, setSearchQuery] = useState<string>(initialSearch || '');
  const [selectedBufferRadius, setSelectedBufferRadius] = useState<number>(50); // meters
  const [mapTileProvider, setMapTileProvider] = useState<'voyager' | 'osm'>('osm');

  const [selectedProject, setSelectedProject] = useState<ProjectSummaryDto | null>(() => {
    if (queryProjectId) {
      const match = CANONICAL_PUBLIC_PROJECTS.find(
        (p) => p.id === queryProjectId || p.workCode === queryProjectId
      );
      if (match) return match;
    }
    return null;
  });
  const [photos, setPhotos] = useState<PhotoEvidenceDto[]>([]);
  const [selectedPhoto, setSelectedPhoto] = useState<PhotoEvidenceDto | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [photosLoading, setPhotosLoading] = useState<boolean>(false);

  // Sync when queryProjectId or initialProjectId changes
  useEffect(() => {
    if (queryProjectId) {
      setCategoryFilter('ALL');
      setStatusFilter('ALL');
      setSearchQuery('');
      const match = CANONICAL_PUBLIC_PROJECTS.find(
        (p) => p.id === queryProjectId || p.workCode === queryProjectId
      );
      if (match) {
        if (match.district && match.district !== districtFilter) {
          setDistrictFilter(match.district);
        }
        setSelectedProject(match);
        setSelectedPhoto(null);
      }
    }
  }, [queryProjectId]);

  useEffect(() => {
    if (!initialProjectId) {
      setCategoryFilter((initialCategory || 'ALL').toUpperCase());
    }
  }, [initialCategory, initialProjectId]);

  useEffect(() => {
    if (!initialProjectId) {
      setSearchQuery(initialSearch || '');
    }
  }, [initialSearch, initialProjectId]);

  // Default coordinate center by district
  const districtCenter: [number, number] = useMemo(() => {
    return districtFilter === 'Gorakhpur' ? [26.7606, 83.3732] : [25.3176, 82.9739];
  }, [districtFilter]);

  // Load project markers
  useEffect(() => {
    const load = async () => {
      setLoading(true);
      try {
        const res =
          activeUser.role === 'GUEST'
            ? await fetchPublicProjectsApi({ district: districtFilter, size: 50 })
            : await fetchProjects({ district: districtFilter, size: 50 });
        if (res.content && res.content.length > 0) {
          const uniqueMap = new Map<string, ProjectSummaryDto>();
          res.content.forEach((item) => {
            if (item && item.id && !uniqueMap.has(item.id)) {
              uniqueMap.set(item.id, item);
            }
          });
          setProjects(Array.from(uniqueMap.values()));
        } else {
          // If response empty, fall back to verified canonical dataset for district
          const districtMatches = CANONICAL_PUBLIC_PROJECTS.filter((p) => p.district === districtFilter);
          setProjects(districtMatches);
        }
      } catch {
        // Guest user or offline: load verified public baseline projects
        const districtMatches = CANONICAL_PUBLIC_PROJECTS.filter((p) => p.district === districtFilter);
        setProjects(districtMatches);
      } finally {
        setLoading(false);
      }
    };

    load();
  }, [districtFilter]);

  // Preserve selected project on load without overwriting with projects[0]
  useEffect(() => {
    if (projects.length > 0) {
      if (selectedProject) {
        const matchInCurrent = projects.find(
          (p) => p.id === selectedProject.id || p.workCode === selectedProject.workCode
        );
        if (matchInCurrent) {
          setSelectedProject(matchInCurrent);
          return;
        }
      }

      if (queryProjectId) {
        const targetMatch = projects.find(
          (p) => p.id === queryProjectId || p.workCode === queryProjectId
        );
        if (targetMatch) {
          setSelectedProject(targetMatch);
          return;
        }
      }

      // Only default to first project if NO specific project was targeted
      if (!queryProjectId && !selectedProject) {
        setSelectedProject(projects[0]);
        setSelectedPhoto(null);
      }
    }
  }, [projects, queryProjectId]);

  // Load photographs for the selected project
  useEffect(() => {
    if (!selectedProject) {
      setPhotos([]);
      setSelectedPhoto(null);
      return;
    }

    const loadEvidence = async () => {
      setPhotosLoading(true);
      setSelectedPhoto(null);
      try {
        const evidence = await fetchProjectEvidence(selectedProject.id);
        if (evidence && evidence.photos && evidence.photos.length > 0) {
          setPhotos(evidence.photos);
        } else if (FIXTURE_EVIDENCE[selectedProject.id]) {
          setPhotos(FIXTURE_EVIDENCE[selectedProject.id]);
        } else {
          setPhotos([]);
        }
      } catch {
        // Guest user or offline: resolve from fixture repository
        const fallback = FIXTURE_EVIDENCE[selectedProject.id] || [];
        setPhotos(fallback);
      } finally {
        setPhotosLoading(false);
      }
    };

    loadEvidence();
  }, [selectedProject]);

  // Filter projects strictly from actual loaded records by category, status, and search query
  const filteredProjects = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return projects.filter((p) => {
      if (categoryFilter !== 'ALL') {
        if (categoryFilter === 'OTHER') {
          if (!isOtherCategory(p.workCategory)) return false;
        } else if ((p.workCategory || '').trim().toUpperCase() !== categoryFilter) {
          return false;
        }
      }

      if (statusFilter !== 'ALL' && p.status?.toUpperCase() !== statusFilter) {
        return false;
      }

      if (q) {
        const matches =
          (p.title || '').toLowerCase().includes(q) ||
          (p.workCode || '').toLowerCase().includes(q) ||
          (p.villageTown || '').toLowerCase().includes(q) ||
          (p.blockTehsil || '').toLowerCase().includes(q) ||
          (p.district || '').toLowerCase().includes(q) ||
          (p.workCategory || '').toLowerCase().includes(q);
        if (!matches) return false;
      }

      return true;
    });
  }, [projects, categoryFilter, statusFilter, searchQuery]);

  // Only projects with valid GPS coordinates may produce map markers
  const mappableProjects = useMemo(
    () => filteredProjects.filter(hasValidCoordinates),
    [filteredProjects]
  );

  // Keep selectedProject synchronized with filteredProjects
  useEffect(() => {
    if (loading) return;
    if (filteredProjects.length === 0) {
      if (selectedProject !== null) {
        setSelectedProject(null);
        setSelectedPhoto(null);
      }
      return;
    }
    if (selectedProject && !filteredProjects.some((p) => p.id === selectedProject.id)) {
      setSelectedProject(filteredProjects[0]);
      setSelectedPhoto(null);
    }
  }, [filteredProjects, loading, selectedProject]);

  // Check if selected project has valid coordinates
  const isSelectedProjectGeoValid = useMemo(() => {
    return (
      selectedProject !== null &&
      selectedProject.latitude !== null &&
      selectedProject.latitude !== undefined &&
      selectedProject.longitude !== null &&
      selectedProject.longitude !== undefined &&
      !isNaN(selectedProject.latitude) &&
      !isNaN(selectedProject.longitude)
    );
  }, [selectedProject]);

  // Target coordinates for map camera navigation
  const targetMapPosition: [number, number] | null = useMemo(() => {
    if (selectedPhoto && selectedPhoto.latitude && selectedPhoto.longitude) {
      return [selectedPhoto.latitude, selectedPhoto.longitude];
    }
    if (isSelectedProjectGeoValid && selectedProject?.latitude && selectedProject?.longitude) {
      return [selectedProject.latitude, selectedProject.longitude];
    }
    return null;
  }, [selectedProject, selectedPhoto, isSelectedProjectGeoValid]);

  // Update URL search parameters when a project is selected
  const handleSelectProjectAndSyncUrl = (p: ProjectSummaryDto) => {
    setSelectedProject(p);
    setSelectedPhoto(null);
    try {
      const url = new URL(window.location.href);
      url.searchParams.set('tab', 'map');
      url.searchParams.set('project', p.id);
      window.history.replaceState({}, '', url.toString());
    } catch {
      // ignore
    }
  };

  // Public project category badge and color configuration
  const getCategoryConfig = (category: string | undefined) => {
    const norm = (category || '').toUpperCase();
    if (norm.includes('EDUCATION')) {
      return {
        key: 'EDUCATION',
        label: 'Education',
        color: '#315B48', // forest green
        bg: 'bg-[#E8EFEA]',
        text: 'text-[#264839]',
        border: 'border-[#BCD2C4]',
      };
    }
    if (norm.includes('WATER')) {
      return {
        key: 'DRINKING_WATER',
        label: 'Drinking Water',
        color: '#1E6B7B', // deep teal / ocean blue
        bg: 'bg-[#E6F3F5]',
        text: 'text-[#16515D]',
        border: 'border-[#BDDEE3]',
      };
    }
    if (norm.includes('ROAD')) {
      return {
        key: 'ROADS',
        label: 'Roads & Infrastructure',
        color: '#C18B45', // warm ochre
        bg: 'bg-[#FAF4E8]',
        text: 'text-[#9E6E2D]',
        border: 'border-[#EAD7BC]',
      };
    }
    if (norm.includes('HEALTH')) {
      return {
        key: 'HEALTH',
        label: 'Health & Family Welfare',
        color: '#A65D48', // terracotta
        bg: 'bg-[#F9ECE8]',
        text: 'text-[#874532]',
        border: 'border-[#E2C5BD]',
      };
    }
    return {
      key: 'OTHER',
      label: 'Other Community Works',
      color: '#5B635D', // institutional slate
      bg: 'bg-[#EFF0EF]',
      text: 'text-[#3E4540]',
      border: 'border-[#D1D5D2]',
    };
  };

  // Internal AI Verification Priority Alert configuration
  const getPriorityAlertConfig = (priorityLevel: string | undefined) => {
    switch (priorityLevel?.toUpperCase()) {
      case 'CRITICAL':
        return {
          label: 'Critical Verification Priority',
          color: '#A65D48', // terracotta
          fillColor: '#A65D48',
          bg: 'bg-[#F9ECE8]',
          text: 'text-[#874532]',
          border: 'border-[#E2C5BD]',
        };
      case 'HIGH':
        return {
          label: 'High Verification Priority',
          color: '#DC2626', // crimson red
          fillColor: '#EF4444',
          bg: 'bg-[#FEE2E2]',
          text: 'text-[#991B1B]',
          border: 'border-[#FCA5A5]',
        };
      case 'MODERATE':
      case 'MEDIUM':
        return {
          label: 'Moderate Verification Priority',
          color: '#D97706', // amber / ochre
          fillColor: '#F59E0B',
          bg: 'bg-[#FEF3C7]',
          text: 'text-[#92400E]',
          border: 'border-[#FCD34D]',
        };
      case 'LOW':
        return {
          label: 'Low Verification Priority',
          color: '#16A34A', // green
          fillColor: '#22C55E',
          bg: 'bg-[#DCFCE7]',
          text: 'text-[#166534]',
          border: 'border-[#86EFAC]',
        };
      case 'NOT_EVALUATED':
      default:
        return {
          label: 'Not Evaluated / Insufficient Evidence',
          color: '#6B736D', // neutral slate
          fillColor: '#9CA3AF',
          bg: 'bg-[#F3F4F6]',
          text: 'text-[#4B5563]',
          border: 'border-[#D1D5DB]',
        };
    }
  };

  // Project status badge and color configuration
  const getStatusConfig = (status: string | undefined) => {
    switch (status?.toUpperCase()) {
      case 'COMPLETED':
        return {
          label: 'Completed',
          color: '#315B48', // forest green
          bg: 'bg-[#E8EFEA]',
          text: 'text-[#264839]',
          border: 'border-[#BCD2C4]',
        };
      case 'IN_PROGRESS':
        return {
          label: 'In Progress',
          color: '#C18B45', // muted ochre
          bg: 'bg-[#FAF4E8]',
          text: 'text-[#9E6E2D]',
          border: 'border-[#EAD7BC]',
        };
      case 'SANCTIONED':
      default:
        return {
          label: 'Sanctioned',
          color: '#4A6B82', // institutional slate blue
          bg: 'bg-[#EFF4F8]',
          text: 'text-[#3B596F]',
          border: 'border-[#C6D8E3]',
        };
    }
  };

  const photoOffsetMeters = useMemo(() => {
    if (
      selectedProject &&
      selectedProject.latitude &&
      selectedProject.longitude &&
      selectedPhoto &&
      selectedPhoto.latitude &&
      selectedPhoto.longitude
    ) {
      return calculateDistanceMeters(
        selectedProject.latitude,
        selectedProject.longitude,
        selectedPhoto.latitude,
        selectedPhoto.longitude
      );
    }
    return null;
  }, [selectedProject, selectedPhoto]);

  return (
    <div className="space-y-6">
      {/* Page Header */}
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-6 md:p-8 shadow-sm space-y-2">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div>
            <div className="text-xs font-semibold text-[#315B48] uppercase tracking-wider">
              Citizen GIS Transparency System
            </div>
            <h1 className="text-2xl md:text-3xl font-extrabold text-[#343A35] tracking-tight">
              Public GIS Map &amp; Evidence Explorer
            </h1>
            <p className="text-xs md:text-sm text-[#5B635D] max-w-2xl mt-1">
              Interactive geospatial visualization of sanctioned MPLADS development assets. Inspect official
              GPS locations, proximity boundary buffers, and field photographic evidence.
            </p>
          </div>

          {/* District & Status Filters Toolbar */}
          <div className="flex flex-wrap items-center gap-2.5">
            {/* District Selector */}
            <div className="flex items-center space-x-1.5 bg-[#FAF8F5] border border-[#E5E1D7] rounded-xl px-3 py-1.5 text-xs">
              <MapPin className="h-3.5 w-3.5 text-[#315B48]" />
              <label className="text-[#5B635D] font-medium">District:</label>
              <select
                value={districtFilter}
                onChange={(e) => setDistrictFilter(e.target.value)}
                className="bg-transparent font-bold text-[#343A35] focus:outline-none cursor-pointer"
              >
                <option value="Varanasi">Varanasi, UP</option>
                <option value="Gorakhpur">Gorakhpur, UP</option>
              </select>
            </div>

            {/* Category Filter */}
            <div className="flex items-center space-x-1.5 bg-[#FAF8F5] border border-[#E5E1D7] rounded-xl px-3 py-1.5 text-xs">
              <Layers className="h-3.5 w-3.5 text-[#315B48]" />
              <label className="text-[#5B635D] font-medium">Category:</label>
              <select
                aria-label="Category filter"
                value={categoryFilter}
                onChange={(e) => setCategoryFilter(e.target.value)}
                className="bg-transparent font-bold text-[#343A35] focus:outline-none cursor-pointer"
              >
                <option value="ALL">All Categories</option>
                <option value="EDUCATION">Education</option>
                <option value="HEALTH">Health</option>
                <option value="DRINKING_WATER">Drinking Water</option>
                <option value="ROADS">Roads</option>
                <option value="OTHER">Other</option>
              </select>
            </div>

            {/* Search Filter */}
            <div className="flex items-center space-x-1.5 bg-[#FAF8F5] border border-[#E5E1D7] rounded-xl px-3 py-1.5 text-xs">
              <input
                type="text"
                aria-label="Search map projects"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Search work code, village..."
                className="bg-transparent text-[#343A35] placeholder-[#858D86] focus:outline-none w-40"
              />
            </div>

            {/* Execution Status Filter */}
            <div className="flex items-center space-x-1.5 bg-[#FAF8F5] border border-[#E5E1D7] rounded-xl px-3 py-1.5 text-xs">
              <Layers className="h-3.5 w-3.5 text-[#C18B45]" />
              <label className="text-[#5B635D] font-medium">Status:</label>
              <select
                value={statusFilter}
                onChange={(e) => setStatusFilter(e.target.value)}
                className="bg-transparent font-bold text-[#343A35] focus:outline-none cursor-pointer"
              >
                <option value="ALL">All ({projects.length})</option>
                <option value="IN_PROGRESS">In Progress</option>
                <option value="COMPLETED">Completed</option>
                <option value="SANCTIONED">Sanctioned</option>
              </select>
            </div>

            {/* Buffer Selector */}
            <div className="flex items-center space-x-1 bg-[#FAF8F5] border border-[#E5E1D7] rounded-xl p-1 text-xs">
              <span className="text-[10px] text-[#5B635D] px-1.5 font-medium">Buffer:</span>
              {[50, 100, 250].map((radius) => (
                <button
                  key={radius}
                  onClick={() => setSelectedBufferRadius(radius)}
                  className={`px-2 py-0.5 rounded-lg text-[10px] font-bold transition ${
                    selectedBufferRadius === radius
                      ? 'bg-[#315B48] text-white'
                      : 'text-[#5B635D] hover:text-[#343A35] hover:bg-[#F2EFE9]'
                  }`}
                >
                  {radius}m
                </button>
              ))}
            </div>

            {/* Map Tile Layer Selector */}
            <div className="flex items-center space-x-1 bg-[#FAF8F5] border border-[#E5E1D7] rounded-xl p-1 text-xs">
              <span className="text-[10px] text-[#5B635D] px-1.5 font-medium">Basemap:</span>
              <button
                onClick={() => setMapTileProvider('voyager')}
                className={`px-2 py-0.5 rounded-lg text-[10px] font-bold transition ${
                  mapTileProvider === 'voyager'
                    ? 'bg-[#315B48] text-white shadow-xs'
                    : 'text-[#5B635D] hover:text-[#343A35] hover:bg-[#F2EFE9]'
                }`}
                title="CartoDB Voyager: Crisp high-detail road networks, village settlements & landmarks"
              >
                Detailed Roads
              </button>
              <button
                onClick={() => setMapTileProvider('osm')}
                className={`px-2 py-0.5 rounded-lg text-[10px] font-bold transition ${
                  mapTileProvider === 'osm'
                    ? 'bg-[#315B48] text-white shadow-xs'
                    : 'text-[#5B635D] hover:text-[#343A35] hover:bg-[#F2EFE9]'
                }`}
                title="Standard OpenStreetMap basemap"
              >
                Standard OSM
              </button>
            </div>
          </div>
        </div>
      </div>

      {/* Main Two-Panel Responsive Layout */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* LEFT PANEL: Leaflet Map Container (Col 7 / 58%) */}
        <div className="lg:col-span-7 space-y-3">
          <div className="relative h-[600px] w-full rounded-2xl overflow-hidden border border-[#E5E1D7] shadow-sm bg-[#E8E4DA]">
            {loading && (
              <div className="absolute inset-0 bg-[#FFFFFF]/80 z-30 flex items-center justify-center text-xs text-[#5B635D] backdrop-blur-sm">
                <RefreshCw className="h-5 w-5 animate-spin mr-2 text-[#315B48]" />
                <span>Loading geospatial asset coordinates...</span>
              </div>
            )}

            {/* Missing GPS Notice Banner across the Map Container */}
            {selectedProject && !isSelectedProjectGeoValid && (
              <div className="absolute top-3 left-1/2 -translate-x-1/2 z-20 bg-[#FAF4E8] border border-[#EAD7BC] px-4 py-2 rounded-xl shadow-md text-xs flex items-center gap-2 text-[#9E6E2D] max-w-md text-center">
                <AlertTriangle className="h-4 w-4 text-[#C18B45] shrink-0" />
                <span className="font-medium">
                  Exact map location is not available for this project ({selectedProject.workCode}).
                </span>
                {onSelectProject && (
                  <button
                    onClick={() => onSelectProject(selectedProject.id)}
                    className="underline font-bold text-[#315B48] shrink-0 ml-1"
                  >
                    Details →
                  </button>
                )}
              </div>
            )}

            <MapContainer
              center={districtCenter}
              zoom={13}
              scrollWheelZoom={true}
              className="h-full w-full"
              style={{ background: '#F5F3ED' }}
            >
              {/* Detailed Real-World Basemap Tile Layer */}
              {mapTileProvider === 'voyager' ? (
                <TileLayer
                  attribution='&copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap</a> contributors &copy; <a href="https://carto.com/attributions" target="_blank" rel="noopener">CARTO</a>'
                  url="https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}{r}.png"
                  subdomains={['a', 'b', 'c', 'd']}
                  maxZoom={20}
                />
              ) : (
                <TileLayer
                  attribution='&copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap</a> contributors'
                  url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
                  subdomains={['a', 'b', 'c']}
                  maxZoom={19}
                />
              )}

              {/* Dynamic Camera & Resize Invalidator Controller */}
              <MapResizeController
                districtCenter={districtCenter}
                targetPosition={targetMapPosition}
                targetZoom={selectedPhoto ? 16 : 15}
              />

              {/* Render verified markers only for filtered projects with valid coordinates */}
              {mappableProjects.map((p) => {

                const isSelected = selectedProject?.id === p.id;
                const catConfig = getCategoryConfig(p.workCategory);
                const statusConfig = getStatusConfig(p.status);
                const priorityConfig = getPriorityAlertConfig(p.latestAssessment?.priorityLevel);
                const pos: [number, number] = [p.latitude as number, p.longitude as number];

                return (
                  <React.Fragment key={p.id}>
                    {/* Proximity Buffer Circle */}
                    {isSelected && (
                      <Circle
                        center={pos}
                        radius={selectedBufferRadius}
                        pathOptions={{
                          color: catConfig.color,
                          fillColor: catConfig.color,
                          fillOpacity: 0.12,
                          weight: 1.5,
                          dashArray: '4, 4',
                        }}
                      />
                    )}

                    {/* Outer Selection Highlight Ring */}
                    {isSelected && (
                      <CircleMarker
                        center={pos}
                        radius={14}
                        pathOptions={{
                          color: '#315B48',
                          fillColor: 'transparent',
                          weight: 2,
                          dashArray: '3, 3',
                        }}
                      />
                    )}

                    {/* Internal AI Verification Priority Alert Halo (Rendered ONLY for Authorized Internal Roles) */}
                    {isPrivilegedUser && p.latestAssessment && (
                      <CircleMarker
                        center={pos}
                        radius={isSelected ? 18 : 13}
                        pathOptions={{
                          color: priorityConfig.color,
                          fillColor: priorityConfig.fillColor,
                          fillOpacity: 0.22,
                          weight: 2,
                          dashArray: '2, 3',
                        }}
                      />
                    )}

                    {/* Official Public Project Coordinate Marker Pin (Color-coded by Public Category) */}
                    <CircleMarker
                      center={pos}
                      radius={isSelected ? 9 : 7}
                      eventHandlers={{
                        click: () => {
                          handleSelectProjectAndSyncUrl(p);
                        },
                      }}
                      pathOptions={{
                        color: '#FFFFFF',
                        fillColor: catConfig.color,
                        fillOpacity: 1,
                        weight: 2,
                      }}
                    >
                      <Popup className="custom-leaflet-popup">
                        <div className="p-1 space-y-1.5 text-[#343A35] max-w-xs font-sans">
                          <div className="flex items-center justify-between gap-2 border-b border-[#E5E1D7] pb-1">
                            <span className="font-mono text-xs font-bold text-[#315B48]">{p.workCode}</span>
                            <div className="flex items-center gap-1">
                              <span className={`text-[10px] font-semibold px-1.5 py-0.5 rounded ${catConfig.bg} ${catConfig.text}`}>
                                {catConfig.label}
                              </span>
                              <span className={`text-[10px] font-semibold px-1.5 py-0.5 rounded ${statusConfig.bg} ${statusConfig.text}`}>
                                {statusConfig.label}
                              </span>
                            </div>
                          </div>

                          {/* Internal AI Verification Priority Alert Badge (Visible ONLY to Authorized Internal Roles) */}
                          {isPrivilegedUser && p.latestAssessment && (
                            <div className={`p-1.5 rounded ${priorityConfig.bg} border ${priorityConfig.border} flex items-center justify-between text-[10px]`}>
                              <span className={`font-bold ${priorityConfig.text}`}>
                                AI Priority: {p.latestAssessment.priorityLevel}
                              </span>
                              {p.latestAssessment.verificationPriorityScore != null && (
                                <span className="font-mono font-semibold text-[#343A35]">
                                  VPS: {p.latestAssessment.verificationPriorityScore.toFixed(1)}
                                </span>
                              )}
                            </div>
                          )}

                          <div className="text-xs font-semibold text-[#343A35] line-clamp-2 leading-tight">
                            {p.title}
                          </div>
                          <div className="text-[11px] text-[#5B635D] space-y-0.5">
                            <div>
                              Location: <span className="text-[#343A35] font-medium">{p.villageTown || 'N/A'}, {p.blockTehsil || p.district}</span>
                            </div>
                            <div>
                              Sanctioned: <span className="text-[#343A35] font-semibold">{formatINR(p.sanctionedAmount)}</span> • Progress: <span className="text-[#315B48] font-semibold">{p.reportedPhysicalProgressPct ?? 0}%</span>
                            </div>
                          </div>
                          <div className="pt-1 flex items-center justify-between border-t border-[#E5E1D7]">
                            <button
                              onClick={() => {
                                handleSelectProjectAndSyncUrl(p);
                              }}
                              className="bg-[#315B48] hover:bg-[#264839] text-white text-[10px] font-semibold px-2 py-1 rounded transition"
                            >
                              Explore Evidence →
                            </button>
                            {onSelectProject && activeUser.role !== 'FIELD_INSPECTOR' && (
                              <button
                                onClick={() => onSelectProject(p.id)}
                                className="text-[10px] font-semibold text-[#315B48] hover:underline"
                              >
                                View Details →
                              </button>
                            )}
                          </div>
                        </div>
                      </Popup>
                    </CircleMarker>
                  </React.Fragment>
                );
              })}

              {/* Active Photograph Location Pin & Geodesic Offset Line */}
              {selectedPhoto && selectedPhoto.latitude && selectedPhoto.longitude && selectedProject?.latitude && selectedProject?.longitude && (
                <>
                  {/* Offset Line connecting official project location to photograph location */}
                  <Polyline
                    positions={[
                      [selectedProject.latitude, selectedProject.longitude],
                      [selectedPhoto.latitude, selectedPhoto.longitude],
                    ]}
                    pathOptions={{
                      color: '#A65D48',
                      weight: 2,
                      dashArray: '4, 4',
                      opacity: 0.9,
                    }}
                  />

                  {/* Photo EXIF Pin */}
                  <CircleMarker
                    center={[selectedPhoto.latitude, selectedPhoto.longitude]}
                    radius={9}
                    pathOptions={{
                      color: '#FFFFFF',
                      fillColor: '#A65D48', // terracotta
                      fillOpacity: 1,
                      weight: 2.5,
                    }}
                  >
                    <Popup className="custom-leaflet-popup">
                      <div className="p-1 space-y-1 text-[#343A35] max-w-xs font-sans text-xs">
                        <div className="font-bold text-[#A65D48] flex items-center gap-1.5">
                          <Camera className="h-3.5 w-3.5" />
                          <span>Photo Capture Location</span>
                        </div>
                        <div className="text-[11px] text-[#5B635D]">
                          Stage: <strong className="text-[#343A35]">{selectedPhoto.stageName || 'Field'}</strong>
                        </div>
                        <div className="text-[11px] text-[#5B635D]">
                          GPS: {selectedPhoto.latitude.toFixed(4)}° N, {selectedPhoto.longitude.toFixed(4)}° E
                        </div>
                        {photoOffsetMeters !== null && (
                          <div className="text-[11px] font-mono text-[#315B48] pt-1 border-t border-[#E5E1D7]">
                            Offset: {photoOffsetMeters}m from official site coordinate
                          </div>
                        )}
                      </div>
                    </Popup>
                  </CircleMarker>
                </>
              )}
            </MapContainer>

            {/* Dynamic Map Legend based on User Role */}
            <div className="absolute bottom-3 right-3 z-20 bg-[#FFFFFF]/95 border border-[#E5E1D7] p-2.5 rounded-xl shadow-md text-xs space-y-2 max-w-[230px] backdrop-blur-sm">
              {/* Category Pins Key (Public & Internal) */}
              <div className="space-y-1">
                <div className="font-bold text-[#343A35] text-[10px] uppercase tracking-wider">
                  Project Category Key
                </div>
                <div className="space-y-1 text-[11px]">
                  <div className="flex items-center space-x-1.5">
                    <span className="h-2.5 w-2.5 rounded-full bg-[#315B48] border border-white shadow-xs" />
                    <span className="text-[#343A35]">Education</span>
                  </div>
                  <div className="flex items-center space-x-1.5">
                    <span className="h-2.5 w-2.5 rounded-full bg-[#1E6B7B] border border-white shadow-xs" />
                    <span className="text-[#343A35]">Drinking Water</span>
                  </div>
                  <div className="flex items-center space-x-1.5">
                    <span className="h-2.5 w-2.5 rounded-full bg-[#C18B45] border border-white shadow-xs" />
                    <span className="text-[#343A35]">Roads &amp; Infrastructure</span>
                  </div>
                  <div className="flex items-center space-x-1.5">
                    <span className="h-2.5 w-2.5 rounded-full bg-[#5B635D] border border-white shadow-xs" />
                    <span className="text-[#343A35]">Other Community Works</span>
                  </div>
                </div>
              </div>

              {/* Internal AI Alert Key (Rendered ONLY for Authorized Internal Roles) */}
              {isPrivilegedUser && (
                <div className="pt-1.5 border-t border-[#E5E1D7] space-y-1">
                  <div className="font-bold text-[#343A35] text-[10px] uppercase tracking-wider flex items-center justify-between">
                    <span>AI Alert Indicators</span>
                    <span className="text-[9px] text-[#315B48] font-mono">Internal</span>
                  </div>
                  <div className="space-y-1 text-[11px]">
                    <div className="flex items-center space-x-1.5">
                      <span className="h-2.5 w-2.5 rounded-full bg-[#DC2626] border border-dashed border-[#991B1B]" />
                      <span className="text-[#DC2626] font-semibold">High Verification Priority</span>
                    </div>
                    <div className="flex items-center space-x-1.5">
                      <span className="h-2.5 w-2.5 rounded-full bg-[#D97706] border border-dashed border-[#92400E]" />
                      <span className="text-[#D97706] font-semibold">Medium Priority Alert</span>
                    </div>
                    <div className="flex items-center space-x-1.5">
                      <span className="h-2.5 w-2.5 rounded-full bg-[#16A34A] border border-dashed border-[#166534]" />
                      <span className="text-[#16A34A] font-semibold">Low Priority (Routine)</span>
                    </div>
                  </div>
                </div>
              )}

              {/* Auxiliary Legend Information */}
              <div className="pt-1.5 border-t border-[#E5E1D7] space-y-1 text-[10px] text-[#5B635D]">
                {selectedPhoto && selectedPhoto.latitude && (
                  <div className="flex items-center space-x-1.5 text-[#A65D48] font-semibold">
                    <span className="h-2 w-2 rounded-full bg-[#A65D48]" />
                    <span>Photo GPS ({photoOffsetMeters}m offset)</span>
                  </div>
                )}
                <div>Dotted ring: {selectedBufferRadius}m proximity buffer</div>
              </div>
            </div>
          </div>

          {/* Quick Project Selector Strip */}
          <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-3 shadow-sm">
            <div className="text-[11px] font-semibold text-[#5B635D] mb-2 flex items-center justify-between">
              <span>
                Public Works in {districtFilter} ({filteredProjects.length} matching • {mappableProjects.length} mapped)
              </span>
              <span className="text-[10px] text-[#858D86]">Click a work to pan &amp; inspect evidence</span>
            </div>
            {filteredProjects.length === 0 ? (
              <div className="text-xs text-[#5B635D] bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2">
                No public works found for the selected category or filters. Map markers: 0.
              </div>
            ) : (
              <div className="flex flex-wrap gap-1.5 max-h-24 overflow-y-auto">
                {filteredProjects.map((p) => {
                  const isSelected = selectedProject?.id === p.id;
                  const catConfig = getCategoryConfig(p.workCategory);
                  return (
                    <button
                      key={p.id}
                      onClick={() => {
                        handleSelectProjectAndSyncUrl(p);
                      }}
                      className={`px-2 py-1 rounded-lg text-[11px] font-medium transition flex items-center space-x-1.5 border ${
                        isSelected
                          ? 'bg-[#315B48] text-white border-[#315B48]'
                          : 'bg-[#FAF8F5] text-[#343A35] border-[#E5E1D7] hover:bg-[#F2EFE9]'
                      }`}
                    >
                      <span className="font-mono text-[10px]">{p.workCode}</span>
                      <span
                        className="h-1.5 w-1.5 rounded-full"
                        style={{ backgroundColor: isSelected ? '#FFFFFF' : catConfig.color }}
                      />
                    </button>
                  );
                })}
              </div>
            )}
          </div>
        </div>

        {/* RIGHT PANEL: Selected Project & Public Evidence Explorer (Col 5 / 42%) */}
        <div className="lg:col-span-5 space-y-4">
          {selectedProject ? (
            <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-4">
              {/* Project Identity Header */}
              <div className="space-y-1.5 border-b border-[#E5E1D7] pb-3.5">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-mono text-xs font-bold text-[#315B48] bg-[#E8EFEA] px-2 py-0.5 rounded border border-[#BCD2C4]">
                    {selectedProject.workCode}
                  </span>
                  {(() => {
                    const cfg = getStatusConfig(selectedProject.status);
                    return (
                      <span className={`text-[10px] font-semibold px-2 py-0.5 rounded border ${cfg.bg} ${cfg.text} ${cfg.border}`}>
                        {cfg.label}
                      </span>
                    );
                  })()}
                </div>
                <h3 className="text-sm font-bold text-[#343A35] leading-snug">
                  {selectedProject.title}
                </h3>
                <div className="flex items-center gap-2 text-xs text-[#5B635D]">
                  <span className="bg-[#FAF8F5] px-2 py-0.5 rounded border border-[#E5E1D7] text-[10px] font-medium">
                    {selectedProject.workCategory?.replace(/_/g, ' ')}
                  </span>
                  <span>•</span>
                  <span>{selectedProject.district}, {selectedProject.state}</span>
                </div>
              </div>

              {/* Geographic Hierarchy & Coordinates or Missing GPS Notice */}
              {isSelectedProjectGeoValid ? (
                <div className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg p-3 space-y-2 text-xs">
                  <div className="font-semibold text-[#343A35] flex items-center justify-between text-[11px]">
                    <span className="flex items-center gap-1.5 text-[#315B48]">
                      <Building className="h-3.5 w-3.5" />
                      <span>Jurisdiction &amp; Site Coordinates</span>
                    </span>
                    <span className="text-[10px] font-mono text-[#5B635D]">WGS-84</span>
                  </div>
                  <div className="grid grid-cols-2 gap-2 text-[11px] text-[#5B635D]">
                    <div>
                      <span className="block text-[10px] text-[#858D86]">Block / Tehsil:</span>
                      <span className="font-medium text-[#343A35]">{selectedProject.blockTehsil || 'Not recorded'}</span>
                    </div>
                    <div>
                      <span className="block text-[10px] text-[#858D86]">Village / Town:</span>
                      <span className="font-medium text-[#343A35]">{selectedProject.villageTown || 'Not recorded'}</span>
                    </div>
                    <div className="col-span-2 pt-1 border-t border-[#E5E1D7]">
                      <span className="block text-[10px] text-[#858D86]">Official Project Geotag:</span>
                      <span className="font-mono font-medium text-[#315B48]">
                        {selectedProject.latitude ? `${selectedProject.latitude.toFixed(4)}° N, ${selectedProject.longitude?.toFixed(4)}° E` : 'Coordinates pending verification'}
                      </span>
                    </div>
                  </div>
                </div>
              ) : (
                <div className="bg-[#FAF4E8] border border-[#EAD7BC] rounded-lg p-3.5 text-xs space-y-2">
                  <div className="flex items-center gap-1.5 font-bold text-[#9E6E2D]">
                    <AlertTriangle className="h-4 w-4 text-[#C18B45] shrink-0" />
                    <span>Exact map location is not available for this project.</span>
                  </div>
                  <div className="text-[11px] text-[#5B635D] space-y-1">
                    <div>
                      <strong>District:</strong> {selectedProject.district}
                    </div>
                    <div>
                      <strong>Block / Tehsil:</strong> {selectedProject.blockTehsil || 'Not recorded'}
                    </div>
                    <div>
                      <strong>Village / Town:</strong> {selectedProject.villageTown || 'Not recorded'}
                    </div>
                  </div>
                  <p className="text-[10px] text-[#858D86] italic pt-1 border-t border-[#EAD7BC]/60">
                    GPS survey coordinates have not yet been recorded. No substitute location has been placed.
                  </p>
                  {onSelectProject && (
                    <button
                      onClick={() => onSelectProject(selectedProject.id)}
                      className="inline-flex items-center gap-1 text-[11px] font-semibold text-[#315B48] hover:underline pt-1"
                    >
                      <ArrowLeft className="h-3 w-3" />
                      <span>Return to Project Details</span>
                    </button>
                  )}
                </div>
              )}

              {/* Financial Summary & Physical Progress */}
              <div className="grid grid-cols-2 gap-3 text-xs">
                <div className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg p-3 space-y-1">
                  <div className="text-[10px] font-medium text-[#5B635D]">Sanctioned Cost</div>
                  <div className="text-base font-bold text-[#343A35]">
                    {formatINR(selectedProject.sanctionedAmount)}
                  </div>
                  <div className="text-[10px] text-[#315B48] font-medium">
                    Disbursed: {formatINR(selectedProject.cumulativeExpenditure)}
                  </div>
                </div>

                <div className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg p-3 space-y-1">
                  <div className="text-[10px] font-medium text-[#5B635D]">Reported Progress</div>
                  <div className="text-base font-bold text-[#343A35]">
                    {selectedProject.reportedPhysicalProgressPct ?? 0}%
                  </div>
                  <div className="w-full bg-[#E5E1D7] rounded-full h-1.5 overflow-hidden">
                    <div
                      className="bg-[#315B48] h-full rounded-full"
                      style={{ width: `${Math.min(100, Math.max(0, selectedProject.reportedPhysicalProgressPct || 0))}%` }}
                    />
                  </div>
                </div>
              </div>

              {/* Public Timeline */}
              <div className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg p-3 space-y-2 text-xs">
                <div className="font-semibold text-[#343A35] flex items-center gap-1.5 text-[11px]">
                  <Calendar className="h-3.5 w-3.5 text-[#315B48]" />
                  <span>Public Execution Schedule</span>
                </div>
                <div className="grid grid-cols-2 gap-2 text-[11px] text-[#5B635D]">
                  <div>
                    <span className="block text-[10px] text-[#858D86]">Recommended Date:</span>
                    <span className="font-medium text-[#343A35]">{selectedProject.recommendedDate || 'Not available'}</span>
                  </div>
                  <div>
                    <span className="block text-[10px] text-[#858D86]">Sanction Date:</span>
                    <span className="font-medium text-[#343A35]">{selectedProject.sanctionDate || 'Not available'}</span>
                  </div>
                  <div className="col-span-2 pt-1 border-t border-[#E5E1D7]">
                    <span className="block text-[10px] text-[#858D86]">Stipulated Completion Date:</span>
                    <span className="font-medium text-[#343A35]">{selectedProject.stipulatedCompletionDate || 'Not available'}</span>
                  </div>
                </div>
              </div>

              {/* Public Photographic Evidence Section */}
              <div className="space-y-2.5 pt-1">
                <div className="flex items-center justify-between">
                  <h4 className="text-xs font-bold text-[#343A35] uppercase tracking-wider flex items-center gap-1.5">
                    <Camera className="h-3.5 w-3.5 text-[#315B48]" />
                    <span>Project Evidence &amp; Site Photos</span>
                  </h4>
                  <span className="text-[10px] font-semibold text-[#5B635D]">
                    {photosLoading ? 'Loading photos...' : `${photos.length} Record${photos.length === 1 ? '' : 's'}`}
                  </span>
                </div>

                {photosLoading ? (
                  <div className="p-6 text-center text-xs text-[#5B635D] bg-[#FAF8F5] rounded-lg border border-[#E5E1D7]">
                    <RefreshCw className="h-4 w-4 animate-spin mx-auto text-[#315B48] mb-1.5" />
                    <span>Verifying photo evidence vault...</span>
                  </div>
                ) : photos.length === 0 ? (
                  <div className="p-5 text-center text-xs text-[#5B635D] bg-[#FAF8F5] rounded-lg border border-[#E5E1D7] space-y-1">
                    <AlertCircle className="h-5 w-5 mx-auto text-[#858D86]" />
                    <div className="font-semibold text-[#343A35] text-[11px]">No Photographic Evidence Uploaded Yet</div>
                    <p className="text-[10px] text-[#858D86] max-w-xs mx-auto">
                      Photographic inspections are conducted at designated milestone stages. Field records will be published upon verified officer upload.
                    </p>
                  </div>
                ) : (
                  <div className="space-y-2.5">
                    {photos.map((photo, idx) => {
                      const isPhotoActive = selectedPhoto?.id === photo.id;
                      const hasValidGps = photo.hasExif && photo.latitude !== null && photo.longitude !== null;

                      return (
                        <div
                          key={photo.id || idx}
                          onClick={() => {
                            if (hasValidGps) {
                              setSelectedPhoto(isPhotoActive ? null : photo);
                            }
                          }}
                          className={`p-3 rounded-lg border transition cursor-pointer text-xs space-y-2 ${
                            isPhotoActive
                              ? 'bg-[#F7EEEB] border-[#A65D48] shadow-sm'
                              : 'bg-[#FAF8F5] border-[#E5E1D7] hover:bg-[#F2EFE9]'
                          }`}
                        >
                          {/* Image Preview Container */}
                          <div className="relative rounded-lg overflow-hidden bg-[#E8E4DA] border border-[#D4CEBF] h-36 flex items-center justify-center">
                            {photo.photoUrl.startsWith('http') || photo.photoUrl.startsWith('data:') ? (
                              <img
                                src={photo.photoUrl}
                                alt={photo.caption || 'Project evidence photograph'}
                                className="w-full h-full object-cover"
                              />
                            ) : (
                              <div className="text-center p-3 space-y-1.5 text-[#343A35]">
                                <Camera className="h-8 w-8 mx-auto text-[#315B48]" />
                                <div className="font-bold text-[11px] text-[#343A35]">
                                  {photo.caption || 'Milestone Verification Photograph'}
                                </div>
                                <div className="text-[10px] font-mono text-[#5B635D]">
                                  Vault Ref: {photo.photoUrl.split('/').pop()}
                                </div>
                              </div>
                            )}

                            {/* Construction Stage Overlay */}
                            <span className="absolute top-2 left-2 px-2 py-0.5 rounded text-[10px] font-bold bg-[#343A35]/85 text-white backdrop-blur-sm">
                              Stage: {photo.stageName || 'INSPECTION'}
                            </span>

                            {/* GPS Tag Overlay Badge */}
                            <div className="absolute top-2 right-2">
                              {hasValidGps ? (
                                <span className="inline-flex items-center gap-1 px-1.5 py-0.5 rounded text-[9px] font-bold bg-[#E8EFEA] text-[#264839] border border-[#BCD2C4] shadow-sm">
                                  GPS Tagged
                                </span>
                              ) : (
                                <span className="inline-flex items-center gap-1 px-1.5 py-0.5 rounded text-[9px] font-medium bg-[#FAF4E8] text-[#9E6E2D] border border-[#EAD7BC] shadow-sm">
                                  No GPS Metadata
                                </span>
                              )}
                            </div>
                          </div>

                          {/* Caption & Metadata */}
                          <div className="space-y-1">
                            <p className="text-xs font-semibold text-[#343A35] line-clamp-2">
                              {photo.caption || 'Field inspection photo'}
                            </p>
                            <div className="flex items-center justify-between text-[10px] text-[#5B635D]">
                              <span>
                                Captured: {photo.capturedAt ? new Date(photo.capturedAt).toLocaleDateString('en-IN') : 'Recorded on site'}
                              </span>
                              {photo.azimuthDegrees !== null && photo.azimuthDegrees !== undefined && (
                                <span>Bearing: {photo.azimuthDegrees}°</span>
                              )}
                            </div>

                            {hasValidGps && (
                              <div className="pt-1 flex items-center justify-between text-[10px] border-t border-[#E5E1D7]/60">
                                <span className="text-[#315B48] font-medium flex items-center gap-1">
                                  <Navigation className="h-3 w-3" />
                                  <span>
                                    {selectedProject.latitude && selectedProject.longitude && photo.latitude && photo.longitude
                                      ? `${calculateDistanceMeters(
                                          selectedProject.latitude,
                                          selectedProject.longitude,
                                          photo.latitude,
                                          photo.longitude
                                        )}m from site coordinate`
                                      : 'Geotagged'}
                                  </span>
                                </span>
                                <span className="font-semibold text-[#A65D48] hover:underline flex items-center gap-0.5">
                                  {isPhotoActive ? 'Location Highlighted' : 'Show Location on Map →'}
                                </span>
                              </div>
                            )}
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>

              {/* View Full Project Details Action (Blocked for Field Inspectors per Field Isolation Policy) */}
              {onSelectProject && activeUser.role !== 'FIELD_INSPECTOR' && (
                <button
                  onClick={() => onSelectProject(selectedProject.id)}
                  className="w-full py-2.5 bg-[#315B48] hover:bg-[#264839] text-white rounded-lg text-xs font-semibold shadow-sm transition flex items-center justify-center space-x-1.5 mt-2"
                >
                  <span>{isPrivilegedUser ? 'Open Complete Internal Dossier' : 'View Full Project Details'}</span>
                  <ChevronRight className="h-3.5 w-3.5" />
                </button>
              )}

              {/* Public Security and Transparency Guarantee */}
              <div className="p-3 bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg text-[10px] text-[#5B635D] space-y-1">
                <div className="flex items-center gap-1 font-semibold text-[#343A35]">
                  <ShieldCheck className="h-3.5 w-3.5 text-[#315B48]" />
                  <span>Public Transparency &amp; Data Integrity Policy</span>
                </div>
                <p className="leading-relaxed">
                  NIRIKSHAN publishes authorized project descriptions, financial milestones, and verified field photographs. Internal risk algorithms, inspection scores, and contractor grades are protected under government cybersecurity standards.
                </p>
              </div>
            </div>
          ) : (
            <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-8 text-center text-xs text-[#5B635D] space-y-2 shadow-sm">
              <MapPin className="h-8 w-8 mx-auto text-[#858D86]" />
              <div className="font-bold text-sm text-[#343A35]">Select a Public Work on the Map</div>
              <p className="max-w-xs mx-auto text-[11px] leading-relaxed">
                Click any status pin on the GIS map or select a work code from the district selector to view public evidence, progress records, and site photos.
              </p>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default ProjectMapPage;
