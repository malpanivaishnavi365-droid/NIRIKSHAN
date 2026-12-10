import React, { useEffect, useState } from 'react';
import {
  ArrowLeft,
  MapPin,
  Calendar,
  CheckCircle2,
  Clock,
  FileCheck,
  Camera,
  ShieldCheck,
  Compass,
  AlertCircle,
  IndianRupee,
  ChevronRight,
  Home,
  AlertTriangle,
  RefreshCw,
} from 'lucide-react';
import {
  PublicProjectDetailDto,
  CANONICAL_PUBLIC_PROJECTS,
  fetchPublicProjectsList,
  isOtherCategory,
} from '../data/publicProjects';
import { formatINR } from '../components/cards/FinancialSummaryCard';
import { QrCodeSvg } from '../components/QrCodeSvg';

interface PublicProjectDetailPageProps {
  projectId: string;
  onBack: () => void;
  onNavigateToMap: (projectId?: string) => void;
  onNavigateToHome?: () => void;
  onNavigateToObservation?: (projectId: string) => void;
}

// Geodesic distance calculation in meters
const calculateDistanceMeters = (
  lat1: number,
  lon1: number,
  lat2: number,
  lon2: number
): number => {
  const R = 6371e3;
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

export const PublicProjectDetailPage: React.FC<PublicProjectDetailPageProps> = ({
  projectId,
  onBack,
  onNavigateToMap,
  onNavigateToHome,
  onNavigateToObservation,
}) => {
  const [project, setProject] = useState<PublicProjectDetailDto | undefined>(() =>
    CANONICAL_PUBLIC_PROJECTS.find((p) => p.id === projectId || p.workCode === projectId)
  );
  const [loading, setLoading] = useState<boolean>(!project);
  const [photoStageFilter, setPhotoStageFilter] = useState<'ALL' | 'BEFORE' | 'DURING' | 'AFTER'>('ALL');

  useEffect(() => {
    let isMounted = true;
    const load = async () => {
      try {
        const list = await fetchPublicProjectsList();
        const match = list.find((p) => p.id === projectId || p.workCode === projectId);
        if (isMounted && match) {
          setProject(match);
        }
      } finally {
        if (isMounted) setLoading(false);
      }
    };
    load();
    return () => {
      isMounted = false;
    };
  }, [projectId]);

  if (loading) {
    return (
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-16 text-center space-y-3 shadow-sm my-6">
        <RefreshCw className="h-8 w-8 text-[#315B48] animate-spin mx-auto" />
        <h3 className="text-base font-bold text-[#343A35]">Loading Project Details...</h3>
        <p className="text-xs text-[#5B635D]">Retrieving verified public development record</p>
      </div>
    );
  }

  if (!project) {
    return (
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-12 text-center space-y-4 shadow-sm my-6">
        <AlertCircle className="h-10 w-10 text-[#A65D48] mx-auto" />
        <h2 className="text-xl font-bold text-[#343A35]">Project Not Found</h2>
        <p className="text-sm text-[#5B635D] max-w-md mx-auto">
          The requested public project record ({projectId}) could not be located in the citizen registry.
        </p>
        <button
          onClick={onBack}
          className="inline-flex items-center gap-2 px-4 py-2 bg-[#315B48] hover:bg-[#264839] text-white rounded-lg text-xs font-semibold transition-colors"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Back to Public Works Listing</span>
        </button>
      </div>
    );
  }

  const formatCategoryLabel = (cat?: string): string => {
    if (!cat) return 'Public Infrastructure';
    return cat
      .replace(/_/g, ' ')
      .toLowerCase()
      .replace(/\b\w/g, (c) => c.toUpperCase());
  };

  const isOther = isOtherCategory(project.workCategory);
  const actualCategoryLabel = formatCategoryLabel(project.workCategory);
  const hasValidCoordinates =
    project.latitude !== null &&
    project.latitude !== undefined &&
    project.longitude !== null &&
    project.longitude !== undefined &&
    !isNaN(project.latitude) &&
    !isNaN(project.longitude);

  const getStatusBadge = (status?: string) => {
    switch (status?.toUpperCase()) {
      case 'COMPLETED':
        return (
          <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-[#E8EFEA] text-[#264839] border border-[#BCD2C4]">
            <CheckCircle2 className="h-3.5 w-3.5 text-[#315B48]" />
            Work Completed
          </span>
        );
      case 'IN_PROGRESS':
        return (
          <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-[#FAF4E8] text-[#9E6E2D] border border-[#EAD7BC]">
            <Clock className="h-3.5 w-3.5 text-[#C18B45]" />
            Under Execution
          </span>
        );
      case 'SANCTIONED':
      default:
        return (
          <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-[#EFF4F8] text-[#3B596F] border border-[#C6D8E3]">
            <FileCheck className="h-3.5 w-3.5 text-[#3B596F]" />
            Sanction Approved
          </span>
        );
    }
  };

  const expenditurePct =
    project.sanctionedAmount && project.sanctionedAmount > 0
      ? Math.round(((project.cumulativeExpenditure || 0) / project.sanctionedAmount) * 100)
      : 0;

  return (
    <div className="space-y-6">
      {/* 1. Breadcrumbs Navigation */}
      <nav className="flex items-center gap-2 text-xs text-[#5B635D]">
        <button
          onClick={onNavigateToHome || onBack}
          className="hover:text-[#315B48] flex items-center gap-1 transition-colors"
        >
          <Home className="h-3.5 w-3.5" />
          <span>Home</span>
        </button>
        <ChevronRight className="h-3.5 w-3.5 text-[#858D86]" />
        <button onClick={onBack} className="hover:text-[#315B48] transition-colors">
          Public Works
        </button>
        <ChevronRight className="h-3.5 w-3.5 text-[#858D86]" />
        <span className="font-semibold text-[#343A35] font-mono">{project.workCode}</span>
      </nav>

      {/* 2. Dossier Header */}
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-6 md:p-8 shadow-sm space-y-4">
        <div className="flex flex-col md:flex-row md:items-start justify-between gap-4">
          <div className="space-y-2 flex-1">
            <div className="flex flex-wrap items-center gap-2">
              <span className="font-mono text-xs font-bold bg-[#FAF8F5] border border-[#E5E1D7] px-2.5 py-1 rounded-lg text-[#343A35]">
                {project.workCode}
              </span>
              {getStatusBadge(project.status)}
              <span className="px-2.5 py-1 rounded-lg text-xs font-semibold bg-[#E8EFEA] text-[#264839] border border-[#BCD2C4]">
                {actualCategoryLabel}
              </span>
              {isOther && (
                <span className="px-2.5 py-1 rounded-lg text-xs font-semibold bg-[#FAF4E8] text-[#9E6E2D] border border-[#EAD7BC]">
                  Sector: Other Works
                </span>
              )}
            </div>

            <h1 className="text-xl md:text-2xl font-extrabold text-[#343A35] leading-snug">
              {project.title}
            </h1>

            {project.description && (
              <p className="text-xs md:text-sm text-[#5B635D] leading-relaxed">
                {project.description}
              </p>
            )}
          </div>

          <div className="flex flex-wrap items-center gap-2 self-start">
            <button
              onClick={onBack}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 bg-[#FAF8F5] hover:bg-[#F2EFE9] text-[#343A35] border border-[#E5E1D7] rounded-xl text-xs font-semibold transition-colors"
            >
              <ArrowLeft className="h-3.5 w-3.5" />
              <span>Back to Listing</span>
            </button>
            <button
              onClick={() => onNavigateToMap(project.id)}
              className="inline-flex items-center gap-1.5 px-4 py-2 bg-[#315B48] hover:bg-[#264839] text-white rounded-xl text-xs font-semibold transition-colors shadow-sm"
            >
              <MapPin className="h-3.5 w-3.5" />
              <span>Locate on Map</span>
            </button>
          </div>
        </div>
      </div>

      {/* 3. Primary Dossier Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Left Two Columns: Location, Progress Distinction & Evidence */}
        <div className="lg:col-span-2 space-y-6">
          {/* Card A: Reported Physical Progress vs Independent Verification Status */}
          <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-4">
            <div className="flex items-center justify-between border-b border-[#E5E1D7] pb-3">
              <h2 className="text-sm font-bold text-[#343A35] flex items-center gap-2">
                <CheckCircle2 className="h-4 w-4 text-[#315B48]" />
                <span>Physical Execution & Verification Status</span>
              </h2>
              <span className="text-xs font-bold text-[#315B48]">
                {project.reportedPhysicalProgressPct ?? 0}% Reported
              </span>
            </div>

            {/* Progress Bar */}
            <div className="space-y-1.5">
              <div className="flex justify-between text-xs text-[#5B635D]">
                <span>Executing Agency Reported Completion</span>
                <span className="font-semibold text-[#343A35]">{project.reportedPhysicalProgressPct ?? 0}%</span>
              </div>
              <div className="w-full bg-[#E5E1D7] rounded-full h-2.5 overflow-hidden">
                <div
                  className="bg-[#315B48] h-full rounded-full transition-all duration-500"
                  style={{
                    width: `${Math.min(100, Math.max(0, project.reportedPhysicalProgressPct || 0))}%`,
                  }}
                />
              </div>
            </div>

            {/* Verification Status Breakdown Banner */}
            <div className="p-4 rounded-xl bg-[#FAF8F5] border border-[#E5E1D7] space-y-2">
              <div className="flex items-center gap-2 text-xs font-bold text-[#343A35]">
                <ShieldCheck className="h-4 w-4 text-[#315B48]" />
                <span>Independent Verification Assessment:</span>
              </div>
              <p className="text-xs text-[#5B635D] leading-relaxed">
                {project.independentVerificationStatus ||
                  'Field inspection scheduled in accordance with MoSPI verification protocols. Physical milestone audit in progress.'}
              </p>
              {project.verificationReportDate && (
                <div className="text-[11px] text-[#858D86] pt-1 border-t border-[#E5E1D7]/60">
                  Last verified on: <strong className="text-[#343A35]">{project.verificationReportDate}</strong>
                </div>
              )}
            </div>
          </div>

          {/* Card B: Administrative & Location Information */}
          <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-4">
            <div className="flex items-center justify-between border-b border-[#E5E1D7] pb-3">
              <h2 className="text-sm font-bold text-[#343A35] flex items-center gap-2">
                <MapPin className="h-4 w-4 text-[#315B48]" />
                <span>Administrative & Geographic Location</span>
              </h2>
              {hasValidCoordinates ? (
                <span className="text-[11px] text-[#264839] bg-[#E8EFEA] border border-[#BCD2C4] px-2 py-0.5 rounded-md font-semibold flex items-center gap-1">
                  <CheckCircle2 className="h-3 w-3 text-[#315B48]" />
                  <span>GPS Recorded</span>
                </span>
              ) : (
                <span className="text-[11px] text-[#9E6E2D] bg-[#FAF4E8] border border-[#EAD7BC] px-2 py-0.5 rounded-md font-semibold flex items-center gap-1">
                  <AlertTriangle className="h-3 w-3 text-[#C18B45]" />
                  <span>GPS Pending</span>
                </span>
              )}
            </div>

            <div className="grid grid-cols-2 md:grid-cols-4 gap-3 text-xs">
              <div className="p-3 bg-[#FAF8F5] rounded-lg border border-[#E5E1D7]">
                <span className="block text-[10px] text-[#858D86]">State</span>
                <strong className="text-[#343A35]">{project.state || 'Uttar Pradesh'}</strong>
              </div>
              <div className="p-3 bg-[#FAF8F5] rounded-lg border border-[#E5E1D7]">
                <span className="block text-[10px] text-[#858D86]">District</span>
                <strong className="text-[#343A35]">{project.district}</strong>
              </div>
              <div className="p-3 bg-[#FAF8F5] rounded-lg border border-[#E5E1D7]">
                <span className="block text-[10px] text-[#858D86]">Block / Tehsil</span>
                <strong className="text-[#343A35]">{project.blockTehsil || 'N/A'}</strong>
              </div>
              <div className="p-3 bg-[#FAF8F5] rounded-lg border border-[#E5E1D7]">
                <span className="block text-[10px] text-[#858D86]">Village / Town</span>
                <strong className="text-[#343A35]">{project.villageTown || 'N/A'}</strong>
              </div>
            </div>

            {project.locationDescription && (
              <div className="text-xs text-[#5B635D] bg-[#FAF8F5] p-3 rounded-lg border border-[#E5E1D7]">
                <span className="block text-[10px] text-[#858D86]">Specific Site Description:</span>
                <span className="text-[#343A35] font-medium">{project.locationDescription}</span>
              </div>
            )}

            {/* GPS Coordinates Banner or Proper Missing GPS Notice */}
            {hasValidCoordinates ? (
              <div className="p-3 bg-[#E8EFEA] border border-[#BCD2C4] rounded-lg text-xs flex items-center gap-2.5">
                <MapPin className="h-4 w-4 text-[#315B48] shrink-0" />
                <div>
                  <div className="font-semibold text-[#264839]">Official Sanction Coordinates</div>
                  <div className="font-mono text-[#343A35] text-[11px]">
                    Lat: {project.latitude?.toFixed(5)}° N • Lon: {project.longitude?.toFixed(5)}° E
                  </div>
                </div>
              </div>
            ) : (
              <div className="p-3.5 bg-[#FAF4E8] border border-[#EAD7BC] rounded-lg text-xs space-y-1">
                <div className="flex items-start gap-2">
                  <AlertTriangle className="h-4 w-4 text-[#C18B45] shrink-0 mt-0.5" />
                  <div>
                    <div className="font-bold text-[#9E6E2D]">Exact map location is not available for this project.</div>
                    <div className="text-[11px] text-[#5B635D] mt-0.5">
                      GPS coordinates are pending formal sanction survey. Administrative location: {project.villageTown ? `${project.villageTown}, ` : ''}{project.blockTehsil ? `Block ${project.blockTehsil}, ` : ''}{project.district}.
                    </div>
                  </div>
                </div>
              </div>
            )}
          </div>

          {/* Card C: Approved Photographic Evidence Gallery */}
          <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-4">
            <div className="flex items-center justify-between border-b border-[#E5E1D7] pb-3">
              <div>
                <h2 className="text-sm font-bold text-[#343A35] flex items-center gap-2">
                  <Camera className="h-4 w-4 text-[#315B48]" />
                  <span>Approved Milestone Photographic Evidence</span>
                </h2>
                <p className="text-[11px] text-[#5B635D]">
                  Geotagged site inspection records uploaded by authorized field officers
                </p>
              </div>
              <span className="text-xs font-semibold text-[#5B635D] bg-[#FAF8F5] border border-[#E5E1D7] px-2.5 py-1 rounded-md">
                {project.photos.length} Record{project.photos.length === 1 ? '' : 's'}
              </span>
            </div>

            {/* Before / During / After Timeline Stage Filter */}
            <div className="flex flex-wrap items-center gap-1.5 text-[11px]">
              {[
                { key: 'ALL', label: 'All Stages' },
                { key: 'BEFORE', label: 'Before Construction' },
                { key: 'DURING', label: 'During Construction' },
                { key: 'AFTER', label: 'After Construction' },
              ].map((st) => (
                <button
                  key={st.key}
                  onClick={() => setPhotoStageFilter(st.key as 'ALL' | 'BEFORE' | 'DURING' | 'AFTER')}
                  className={`px-2.5 py-1 rounded-lg font-semibold border transition ${
                    photoStageFilter === st.key
                      ? 'bg-[#315B48] text-white border-[#315B48]'
                      : 'bg-[#FAF8F5] text-[#5B635D] border-[#E5E1D7] hover:text-[#343A35]'
                  }`}
                >
                  {st.label}
                </button>
              ))}
            </div>

            {(() => {
              const stageMatches = (stageName?: string | null) => {
                if (photoStageFilter === 'ALL') return true;
                const s = (stageName || '').toUpperCase();
                if (photoStageFilter === 'BEFORE') return s.includes('BEFORE') || s.includes('PRE');
                if (photoStageFilter === 'AFTER') return s.includes('AFTER') || s.includes('COMPLET') || s.includes('FINISH');
                return !s.includes('BEFORE') && !s.includes('PRE') && !s.includes('AFTER') && !s.includes('COMPLET') && !s.includes('FINISH');
              };
              const visiblePhotos = project.photos.filter((ph) => stageMatches(ph.stageName));
              if (visiblePhotos.length === 0) {
                return (
                  <div className="p-8 text-center bg-[#FAF8F5] border border-[#E5E1D7] rounded-xl space-y-2">
                    <Camera className="h-8 w-8 text-[#858D86] mx-auto opacity-70" />
                    <div className="text-xs font-bold text-[#343A35]">
                      {project.photos.length === 0 ? 'Photographic Record Scheduled' : 'No Photographs for Selected Stage'}
                    </div>
                    <p className="text-[11px] text-[#5B635D] max-w-sm mx-auto">
                      Photographs are grouped by Before, During, and After construction stages. GPS metadata alone does not independently prove construction authenticity.
                    </p>
                  </div>
                );
              }
              return (
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                {visiblePhotos.map((photo, idx) => {
                  const hasGps = photo.hasExif && photo.latitude !== null && photo.longitude !== null;
                  const distanceOffset =
                    hasGps && project.latitude && project.longitude
                      ? calculateDistanceMeters(
                          project.latitude,
                          project.longitude,
                          photo.latitude!,
                          photo.longitude!
                        )
                      : null;

                  return (
                    <div
                      key={photo.id || idx}
                      className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-xl overflow-hidden flex flex-col justify-between hover:border-[#315B48]/50 transition-all shadow-sm"
                    >
                      <div>
                        {/* Photo Container */}
                        <div className="relative h-44 bg-[#E8E4DA] border-b border-[#E5E1D7] flex items-center justify-center overflow-hidden">
                          {photo.photoUrl.startsWith('http') || photo.photoUrl.startsWith('data:') ? (
                            <img
                              src={photo.photoUrl}
                              alt={photo.caption || 'Project evidence photograph'}
                              className="w-full h-full object-cover"
                            />
                          ) : (
                            <div className="text-center p-4 space-y-1 text-[#343A35]">
                              <Camera className="h-8 w-8 mx-auto text-[#315B48]" />
                              <div className="text-xs font-bold">{photo.caption || 'Milestone Record'}</div>
                              <div className="text-[10px] font-mono text-[#5B635D]">
                                Vault: {photo.photoUrl.split('/').pop()}
                              </div>
                            </div>
                          )}

                          {/* Stage Badge Overlay */}
                          <span className="absolute top-2.5 left-2.5 px-2 py-0.5 rounded text-[10px] font-bold bg-[#343A35]/90 text-white backdrop-blur-sm">
                            Stage: {photo.stageName || 'INSPECTION'}
                          </span>

                          {/* GPS Verification Badge Overlay */}
                          <div className="absolute top-2.5 right-2.5">
                            {hasGps ? (
                              <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded text-[10px] font-semibold bg-[#E8EFEA] text-[#264839] border border-[#BCD2C4] shadow-sm">
                                <CheckCircle2 className="h-3 w-3 text-[#315B48]" />
                                GPS Tag Verified
                              </span>
                            ) : (
                              <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded text-[10px] font-semibold bg-[#FAF4E8] text-[#9E6E2D] border border-[#EAD7BC] shadow-sm">
                                <Clock className="h-3 w-3 text-[#C18B45]" />
                                GPS Metadata Unavailable
                              </span>
                            )}
                          </div>
                        </div>

                        {/* Photo Metadata */}
                        <div className="p-3.5 space-y-2 text-xs">
                          <p className="text-xs font-semibold text-[#343A35] line-clamp-2">
                            {photo.caption || 'Field verification photograph'}
                          </p>

                          <div className="space-y-1 text-[11px] text-[#5B635D] pt-1 border-t border-[#E5E1D7]">
                            <div className="flex items-center justify-between">
                              <span className="text-[#858D86]">Captured:</span>
                              <span className="font-mono text-[#343A35]">
                                {photo.capturedAt
                                  ? new Date(photo.capturedAt).toLocaleString('en-IN', {
                                      dateStyle: 'medium',
                                      timeStyle: 'short',
                                    })
                                  : 'Recorded on site'}
                              </span>
                            </div>

                            {hasGps && (
                              <div className="space-y-0.5 pt-1">
                                <div className="flex items-center justify-between">
                                  <span className="text-[#858D86]">Photo Coordinates:</span>
                                  <span className="font-mono text-[#343A35] text-[10px]">
                                    {photo.latitude?.toFixed(5)}°, {photo.longitude?.toFixed(5)}°
                                  </span>
                                </div>

                                {distanceOffset !== null && (
                                  <div className="flex items-center justify-between">
                                    <span className="text-[#858D86]">Site Distance Offset:</span>
                                    <span
                                      className={`font-semibold text-[10px] ${
                                        distanceOffset <= 50
                                          ? 'text-[#315B48]'
                                          : distanceOffset <= 100
                                          ? 'text-[#C18B45]'
                                          : 'text-[#A65D48]'
                                      }`}
                                    >
                                      {distanceOffset}m from site{' '}
                                      {distanceOffset <= 50 ? '(Within 50m tolerance)' : ''}
                                    </span>
                                  </div>
                                )}
                              </div>
                            )}

                            {photo.azimuthDegrees !== undefined && (
                              <div className="flex items-center justify-between pt-0.5">
                                <span className="text-[#858D86] flex items-center gap-1">
                                  <Compass className="h-3 w-3 text-[#315B48]" />
                                  Azimuth Bearing:
                                </span>
                                <span className="font-mono text-[#343A35] text-[10px]">
                                  {photo.azimuthDegrees}°
                                </span>
                              </div>
                            )}
                          </div>
                        </div>
                      </div>
                    </div>
                  );
                })}
              </div>
              );
            })()}
          </div>
        </div>

        {/* Right One Column: Financial Summary & Timeline */}
        <div className="space-y-6">
          {/* Card D: Financial Sanction & Spend */}
          <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-4">
            <h2 className="text-sm font-bold text-[#343A35] flex items-center gap-2 border-b border-[#E5E1D7] pb-3">
              <IndianRupee className="h-4 w-4 text-[#315B48]" />
              <span>Financial Overview</span>
            </h2>

            <div className="space-y-3">
              <div className="p-3 bg-[#FAF8F5] rounded-lg border border-[#E5E1D7]">
                <span className="block text-[10px] text-[#858D86]">Administrative Sanction Cost</span>
                <span className="text-base font-extrabold text-[#343A35]">
                  {formatINR(project.sanctionedAmount || 0)}
                </span>
              </div>

              <div className="p-3 bg-[#FAF8F5] rounded-lg border border-[#E5E1D7]">
                <span className="block text-[10px] text-[#858D86]">Reported Cumulative Expenditure</span>
                <span className="text-base font-extrabold text-[#315B48]">
                  {formatINR(project.cumulativeExpenditure || 0)}
                </span>
                <div className="text-[10px] text-[#5B635D] mt-0.5">
                  Utilization: <strong>{expenditurePct}%</strong> of sanctioned funds
                </div>
              </div>

              {project.estimatedCost && project.estimatedCost !== project.sanctionedAmount && (
                <div className="p-3 bg-[#FAF8F5] rounded-lg border border-[#E5E1D7]">
                  <span className="block text-[10px] text-[#858D86]">Original Estimated Cost</span>
                  <span className="text-xs font-semibold text-[#5B635D]">
                    {formatINR(project.estimatedCost)}
                  </span>
                </div>
              )}
            </div>
          </div>

          {/* Card E: Public Execution Schedule / Timeline */}
          <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-4">
            <h2 className="text-sm font-bold text-[#343A35] flex items-center gap-2 border-b border-[#E5E1D7] pb-3">
              <Calendar className="h-4 w-4 text-[#315B48]" />
              <span>Public Project Timeline</span>
            </h2>

            <div className="relative pl-5 space-y-4 before:absolute before:left-2 before:top-2 before:bottom-2 before:w-0.5 before:bg-[#E5E1D7]">
              {/* 1. Recommended Date */}
              <div className="relative">
                <span className="absolute -left-5 top-1 w-2.5 h-2.5 rounded-full bg-[#315B48] border-2 border-[#FFFFFF]" />
                <div className="text-xs">
                  <span className="text-[10px] text-[#858D86] block">MP Recommendation</span>
                  <strong className="text-[#343A35]">{project.recommendedDate || 'Not Available'}</strong>
                </div>
              </div>

              {/* 2. Sanction Date */}
              <div className="relative">
                <span className="absolute -left-5 top-1 w-2.5 h-2.5 rounded-full bg-[#315B48] border-2 border-[#FFFFFF]" />
                <div className="text-xs">
                  <span className="text-[10px] text-[#858D86] block">Administrative Sanction</span>
                  <strong className="text-[#343A35]">{project.sanctionDate || 'Not Available'}</strong>
                </div>
              </div>

              {/* 3. Work Order Date */}
              <div className="relative">
                <span className="absolute -left-5 top-1 w-2.5 h-2.5 rounded-full bg-[#315B48] border-2 border-[#FFFFFF]" />
                <div className="text-xs">
                  <span className="text-[10px] text-[#858D86] block">Work Order / Commencement</span>
                  <strong className="text-[#343A35]">{project.workOrderDate || 'Recorded on Site'}</strong>
                </div>
              </div>

              {/* 4. Stipulated Completion */}
              <div className="relative">
                <span className="absolute -left-5 top-1 w-2.5 h-2.5 rounded-full bg-[#C18B45] border-2 border-[#FFFFFF]" />
                <div className="text-xs">
                  <span className="text-[10px] text-[#858D86] block">Stipulated Completion Date</span>
                  <strong className="text-[#343A35]">
                    {project.stipulatedCompletionDate || 'Not Specified'}
                  </strong>
                </div>
              </div>

              {/* 5. Actual Completion Date */}
              <div className="relative">
                <span
                  className={`absolute -left-5 top-1 w-2.5 h-2.5 rounded-full border-2 border-[#FFFFFF] ${
                    project.status === 'COMPLETED' ? 'bg-[#315B48]' : 'bg-[#E5E1D7]'
                  }`}
                />
                <div className="text-xs">
                  <span className="text-[10px] text-[#858D86] block">Final Handover / Completion</span>
                  <strong className="text-[#343A35]">
                    {project.actualCompletionDate || (project.status === 'COMPLETED' ? 'Completed' : 'Under Execution')}
                  </strong>
                </div>
              </div>
            </div>
          </div>

          {/* Card F: Reported vs Independently Verified (Feature 1) */}
          <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-3 text-xs">
            <h2 className="text-sm font-bold text-[#343A35] flex items-center gap-2 border-b border-[#E5E1D7] pb-2.5">
              <ShieldCheck className="h-4 w-4 text-[#315B48]" />
              <span>Reported vs. Independently Verified</span>
            </h2>
            <div className="space-y-1.5">
              <div className="flex items-center justify-between">
                <span className="text-[#5B635D]">Verification Status:</span>
                <span className="px-2 py-0.5 rounded font-bold bg-[#FAF4E8] text-[#875B1E] border border-[#EAD7BC]">
                  {project.cumulativeExpenditure && project.cumulativeExpenditure > 0
                    ? 'Payment Released (Agency Reported)'
                    : project.reportedPhysicalProgressPct && project.reportedPhysicalProgressPct > 0
                    ? 'Agency Reported'
                    : 'Verification Pending'}
                </span>
              </div>
              <div className="flex items-center justify-between">
                <span className="text-[#5B635D]">Source:</span>
                <span className="font-medium text-[#343A35]">Implementing Agency / Public Record</span>
              </div>
              <div className="flex items-center justify-between">
                <span className="text-[#5B635D]">Last Updated:</span>
                <span className="font-mono text-[#343A35]">
                  {project.sanctionDate || 'Not available'}
                </span>
              </div>
            </div>
            <p className="text-[11px] text-[#5B635D] bg-[#FAF8F5] p-2.5 rounded-lg border border-[#E5E1D7] leading-relaxed">
              Payment release and agency-reported completion are <strong>not</strong> independent physical verification. Independent Field Verification is shown only when supported by an authorized inspection record.
            </p>
          </div>

          {/* Card G: Plain-Language Financial & Delay Explainer (Feature 4) */}
          <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-2.5 text-xs">
            <h2 className="text-sm font-bold text-[#343A35] flex items-center gap-2 border-b border-[#E5E1D7] pb-2">
              <IndianRupee className="h-4 w-4 text-[#C18B45]" />
              <span>Financial &amp; Delay Explainer</span>
            </h2>
            <div className="space-y-1.5 text-[11px] text-[#5B635D]">
              <div>
                <strong className="text-[#343A35]">Sanctioned Amount:</strong> {formatINR(project.sanctionedAmount)} (upper fiscal ceiling approved by District Authority).
              </div>
              <div>
                <strong className="text-[#343A35]">Reported Expenditure:</strong> {formatINR(project.cumulativeExpenditure)} (funds reported released/spent; does not automatically equal remaining payable balance or physical progress).
              </div>
              <div>
                <strong className="text-[#343A35]">Approved Deadline:</strong>{' '}
                {project.stipulatedCompletionDate || 'Not available in public record'}
                {project.actualCompletionDate ? ` • Actual Completion: ${project.actualCompletionDate}` : ''}
              </div>
            </div>
          </div>

          {/* Card H: Asset Handover & Maintenance Information (Feature 3) */}
          <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-2 text-xs">
            <h2 className="text-sm font-bold text-[#343A35] border-b border-[#E5E1D7] pb-2">
              Asset Handover &amp; Maintenance
            </h2>
            <div className="space-y-1 text-[11px] text-[#5B635D]">
              <div className="flex justify-between">
                <span>Implementing Agency:</span>
                <strong className="text-[#343A35]">{project.implementingAgencyName || 'Not available'}</strong>
              </div>
              <div className="flex justify-between">
                <span>User / Maintenance Agency:</span>
                <strong className="text-[#343A35]">Not available in public record</strong>
              </div>
              <div className="flex justify-between">
                <span>Handover Date &amp; Register Ref:</span>
                <strong className="text-[#343A35]">Not available</strong>
              </div>
            </div>
          </div>

          {/* Card I: QR-Code Public Project Information (Feature 5) */}
          <div className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-xl p-4 text-xs text-[#5B635D] space-y-3">
            <div className="font-bold text-[#343A35]">Public Project QR Link</div>
            <div className="flex flex-col sm:flex-row items-center gap-4">
              <QrCodeSvg
                value={`${typeof window !== 'undefined' ? window.location.origin : ''}/?tab=detail&project=${encodeURIComponent(project.id)}`}
                size={120}
                label={`QR Code for ${project.workCode}`}
              />
              <div className="space-y-1.5 text-[11px]">
                <div className="font-mono text-[10px] break-all bg-white p-2 rounded border border-[#E5E1D7] text-[#343A35]">
                  {`${typeof window !== 'undefined' ? window.location.origin : ''}/?tab=detail&project=${project.id}`}
                </div>
                <p className="leading-relaxed">
                  Generated for public citizen access without tokens. Does not claim an official QR board is physically installed at the site.
                </p>
              </div>
            </div>
          </div>

          {/* Card J: Separate Ground Observation Action (Feature 6) */}
          {onNavigateToObservation && (
            <button
              onClick={() => onNavigateToObservation(project.id)}
              className="w-full py-2.5 px-4 bg-[#A65D48] hover:bg-[#8E4C39] text-white rounded-xl text-xs font-bold transition shadow-sm"
            >
              Report Factual Ground Observation on This Work →
            </button>
          )}
        </div>
      </div>
    </div>
  );
};

export default PublicProjectDetailPage;
