import React, { useState } from 'react';
import {
  Compass,
  MapPin,
  Camera,
  ClipboardList,
  CheckSquare,
  UploadCloud,
  Lock,
  Navigation,
} from 'lucide-react';
import { useActiveUser } from '../../hooks/useActiveUser';
import { apiClient } from '../../api/client';
import {
  getOfflineDrafts,
  saveOfflineDraft,
  updateDraftStatus,
  OfflineInspectionDraft,
} from '../../utils/offlineStorage';
import axios from 'axios';

interface InspectorDashboardProps {
  onNavigateToMap: () => void;
}

interface FieldAssignment {
  id: string;
  workCode: string;
  title: string;
  location: string;
  coordinates: string;
  stageExpected: string;
  mbStatus: string;
  inspectionStatus: 'PENDING_VISIT' | 'VISITED';
}

const getAssignmentsForDistrict = (district?: string): FieldAssignment[] => {
  if (district?.toLowerCase() === 'gorakhpur') {
    return [
      {
        id: 'assign-gkp-1',
        workCode: 'MPLADS-2024-GKP-001',
        title: 'Primary Health Sub-Centre Ward Construction',
        location: 'Block Pipraich, Gorakhpur',
        coordinates: '26.8260° N, 83.5320° E',
        stageExpected: 'Superstructure / Masonry',
        mbStatus: 'MB-2024-204 Active',
        inspectionStatus: 'PENDING_VISIT',
      },
    ];
  }
  return [
    {
      id: 'assign-vns-1',
      workCode: 'MPLADS-2024-VNS-001',
      title: 'Construction of CC Road and side drain in Baragaon',
      location: 'Block Baragaon, Varanasi',
      coordinates: '25.4851° N, 82.8122° E',
      stageExpected: 'Finishing & Commissioning',
      mbStatus: 'MB-2024-112 Active',
      inspectionStatus: 'PENDING_VISIT',
    },
    {
      id: 'assign-vns-2',
      workCode: 'MPLADS-2024-VNS-002',
      title: 'Solar High-Mast Lighting System Installation',
      location: 'Cholapur, Varanasi',
      coordinates: '25.4389° N, 83.0512° E',
      stageExpected: 'Pole Erection & Commissioning',
      mbStatus: 'MB-2024-119 Active',
      inspectionStatus: 'VISITED',
    },
  ];
};

export const InspectorDashboard: React.FC<InspectorDashboardProps> = ({ onNavigateToMap }) => {
  const user = useActiveUser();
  const assignments = getAssignmentsForDistrict(user.district);
  const [selectedAssignment, setSelectedAssignment] = useState<string>(assignments[0].id);
  const [fieldStage, setFieldStage] = useState('ROOF_SLAB');
  const [fieldProgress, setFieldProgress] = useState('45');
  const [fieldNotes, setFieldNotes] = useState('');
  const [gpsCoords, setGpsCoords] = useState<{ lat: number; lon: number; acc: number } | null>(null);
  const [drafts, setDrafts] = useState<OfflineInspectionDraft[]>(() => getOfflineDrafts());
  const [aiAssist, setAiAssist] = useState<{
    inspectionSummary: string;
    claimedVsObservedDiscrepancy: boolean;
    discrepancySeverity: string;
    missingEvidenceChecklist: string[];
    disclaimer: string;
  } | null>(null);
  const [submittedNote, setSubmittedNote] = useState<string | null>(null);

  const activeSite = assignments.find((a) => a.id === selectedAssignment) || assignments[0];

  const handleCaptureGps = () => {
    if (!navigator.geolocation) return;
    navigator.geolocation.getCurrentPosition((pos) => {
      setGpsCoords({
        lat: pos.coords.latitude,
        lon: pos.coords.longitude,
        acc: Math.round(pos.coords.accuracy),
      });
    });
  };

  const handleRunAiAssistant = async () => {
    const reportedPct = activeSite.inspectionStatus === 'VISITED' ? 85 : 65;
    const observedPct = Number(fieldProgress) || 0;
    try {
      const aiBase = import.meta.env.VITE_AI_SERVICE_URL || 'http://localhost:8000/api/v1';
      const res = await axios.post(`${aiBase}/ai/agents/inspector-assist`, {
        workCode: activeSite.workCode,
        projectTitle: activeSite.title,
        workCategory: 'ROADS',
        reportedProgressPct: reportedPct,
        observedProgressPct: observedPct,
        observedStage: fieldStage,
        hasExif: gpsCoords !== null,
        photoCount: gpsCoords ? 1 : 0,
      });
      setAiAssist(res.data);
    } catch {
      const gap = Math.abs(reportedPct - observedPct);
      setAiAssist({
        inspectionSummary: `Inspection summary for ${activeSite.workCode}: Reported ${reportedPct}% vs Observed ${observedPct}% at stage ${fieldStage}.`,
        claimedVsObservedDiscrepancy: gap > 20,
        discrepancySeverity: gap > 35 ? 'HIGH' : gap > 20 ? 'MODERATE' : 'NONE',
        missingEvidenceChecklist: gpsCoords
          ? ['Ensure site board photo is attached']
          : ['EXIF GPS metadata unavailable', 'Capture at least one on-site photo'],
        disclaimer: 'AI inspection summary highlights potential discrepancies for human review. It is not independent completion proof.',
      });
    }
  };

  const handlePreviewSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const saved = saveOfflineDraft({
      projectId: activeSite.id,
      workCode: activeSite.workCode,
      stageObserved: fieldStage,
      physicalProgressPct: Number(fieldProgress) || 0,
      remarks: fieldNotes || 'Field observation recorded',
      gpsLatitude: gpsCoords?.lat,
      gpsLongitude: gpsCoords?.lon,
      gpsAccuracyMeters: gpsCoords?.acc,
    });
    setDrafts(getOfflineDrafts());
    setSubmittedNote(`Saved offline inspection draft ${saved.draftId} for ${activeSite.workCode} (queued safely for sync).`);
  };

  const handleSyncDraft = async (draft: OfflineInspectionDraft) => {
    if (draft.syncStatus === 'SYNCED') return;
    try {
      await apiClient.post('/inspections/submit', {
        projectId: draft.projectId,
        workCode: draft.workCode,
        observedStage: draft.stageObserved,
        estimatedProgressPct: draft.physicalProgressPct,
        remarks: draft.remarks,
        idempotencyKey: draft.idempotencyKey,
      });
      updateDraftStatus(draft.draftId, 'SYNCED');
    } catch {
      updateDraftStatus(draft.draftId, 'SYNC_FAILED', 'Backend offline; draft preserved locally for retry.');
    }
    setDrafts(getOfflineDrafts());
  };

  return (
    <div className="space-y-5 max-w-3xl mx-auto">
      {/* Mobile-First Field Header */}
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 shadow-sm">
        <div className="flex items-start justify-between gap-3">
          <div className="flex items-center space-x-3">
            <Compass className="h-6 w-6 text-[#315B48] flex-shrink-0" />
            <div>
              <h2 className="text-base font-bold text-[#343A35]">Field Inspector Mobile Console</h2>
              <p className="text-[11px] text-[#5B635D]">
                {user.district || 'Varanasi'}, {user.state || 'Uttar Pradesh'} • Site Verification &amp; Geotagged Evidence
              </p>
            </div>
          </div>
          <button
            onClick={onNavigateToMap}
            className="flex items-center gap-1.5 bg-[#315B48] hover:bg-[#264839] text-white font-semibold text-xs px-3 py-2 rounded-lg transition flex-shrink-0"
          >
            <Navigation className="h-3.5 w-3.5" />
            <span>Open Map</span>
          </button>
        </div>
      </div>

      {/* RBAC Notice matching backend ProjectSecurityService */}
      <div className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-xl p-3.5 flex items-start gap-2.5 text-xs text-[#5B635D]">
        <Lock className="h-4 w-4 text-[#C18B45] mt-0.5 flex-shrink-0" />
        <div>
          <strong className="text-[#343A35]">Field Isolation Policy Active:</strong> To preserve objective physical verification,
          AI Verification-Priority Scores, portfolio analytics, and contractor histories are hidden from Field Inspectors.
        </div>
      </div>

      {/* Assigned Site Visit Cards (Mobile-Friendly Large Tap Targets) */}
      <div className="space-y-3">
        <h3 className="text-xs font-bold uppercase tracking-wider text-[#5B635D] flex items-center gap-1.5 px-1">
          <MapPin className="h-3.5 w-3.5 text-[#315B48]" />
          <span>Assigned Site Visits (Demo Schedule)</span>
        </h3>

        {assignments.map((site) => {
          const isSelected = site.id === selectedAssignment;
          return (
            <div
              key={site.id}
              onClick={() => setSelectedAssignment(site.id)}
              className={`p-4 rounded-xl border transition cursor-pointer ${
                isSelected
                  ? 'bg-[#E8EFEA] border-[#315B48] shadow-sm'
                  : 'bg-[#FFFFFF] border-[#E5E1D7] hover:border-[#D4CEBF]'
              }`}
            >
              <div className="flex items-center justify-between gap-2 mb-1.5">
                <span className="font-mono text-xs text-[#315B48] font-bold">{site.workCode}</span>
                <span
                  className={`text-[10px] font-bold px-2 py-0.5 rounded-full border ${
                    site.inspectionStatus === 'PENDING_VISIT'
                      ? 'bg-[#FAF4E8] text-[#8A5A1B] border-[#EAD7BC]'
                      : 'bg-[#E8EFEA] text-[#264839] border-[#BCD2C4]'
                  }`}
                >
                  {site.inspectionStatus === 'PENDING_VISIT' ? 'Pending Site Visit' : 'Visited'}
                </span>
              </div>
              <div className="text-sm font-semibold text-[#343A35]">{site.title}</div>
              <div className="text-xs text-[#5B635D] mt-1">{site.location}</div>
              <div className="flex flex-wrap items-center gap-3 mt-2.5 text-[11px] text-[#343A35]">
                <span className="bg-[#FAF8F5] px-2 py-1 rounded border border-[#E5E1D7] font-mono">
                  {site.coordinates}
                </span>
                <span className="bg-[#FAF8F5] px-2 py-1 rounded border border-[#E5E1D7]">
                  {site.mbStatus}
                </span>
              </div>
            </div>
          );
        })}
      </div>

      {/* Field Inspection & Evidence Submission Shell */}
      <form
        onSubmit={handlePreviewSubmit}
        className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 sm:p-5 space-y-4 shadow-sm"
      >
        <div className="flex items-center justify-between border-b border-[#E5E1D7] pb-3">
          <h3 className="text-sm font-bold text-[#343A35] flex items-center gap-2">
            <ClipboardList className="h-4 w-4 text-[#315B48]" />
            <span>Site Observation &amp; Evidence Capture Shell</span>
          </h3>
          <span className="text-[10px] font-mono text-[#5B635D] bg-[#FAF8F5] px-2 py-0.5 rounded border border-[#E5E1D7]">
            Offline Draft Ready
          </span>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label className="block text-[11px] font-semibold text-[#5B635D] mb-1">Observed Construction Stage</label>
            <select
              value={fieldStage}
              onChange={(e) => setFieldStage(e.target.value)}
              className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2.5 text-xs text-[#343A35] focus:bg-white focus:border-[#315B48] transition-colors"
            >
              <option value="EXCAVATION">Site Clearing / Excavation</option>
              <option value="FOUNDATION">Foundation / Plinth</option>
              <option value="SUPERSTRUCTURE">Superstructure / Masonry</option>
              <option value="ROOF_SLAB">Roof Slab / Structural Completion</option>
              <option value="FINISHING">Finishing &amp; Commissioning</option>
            </select>
          </div>

          <div>
            <label className="block text-[11px] font-semibold text-[#5B635D] mb-1">Estimated Physical Progress (%)</label>
            <input
              type="number"
              min={0}
              max={100}
              value={fieldProgress}
              onChange={(e) => setFieldProgress(e.target.value)}
              className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2.5 text-xs text-[#343A35] focus:bg-white focus:border-[#315B48] transition-colors"
            />
          </div>
        </div>

        <div>
          <label className="block text-[11px] font-semibold text-[#5B635D] mb-1">Inspector Field Remarks</label>
          <textarea
            rows={3}
            value={fieldNotes}
            onChange={(e) => setFieldNotes(e.target.value)}
            placeholder="Record physical measurements, site conditions, and MB verification notes..."
            className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2 text-xs text-[#343A35] placeholder-[#858D86] focus:bg-white focus:border-[#315B48] transition-colors"
          />
        </div>

        <div className="bg-[#FAF8F5] border border-dashed border-[#D4CEBF] rounded-lg p-4 text-center space-y-2">
          <Camera className="h-6 w-6 text-[#767E77] mx-auto" />
          <div className="text-xs font-medium text-[#343A35]">Geotagged Photo &amp; Live GPS Capture</div>
          <div className="text-[11px] text-[#5B635D]">
            {gpsCoords
              ? `Captured GPS: ${gpsCoords.lat.toFixed(5)}, ${gpsCoords.lon.toFixed(5)} (±${gpsCoords.acc}m)`
              : 'GPS metadata unavailable — capture device coordinates if on site.'}
          </div>
          <div className="flex justify-center gap-2">
            <button
              type="button"
              onClick={handleCaptureGps}
              className="px-3 py-1 bg-white border border-[#E5E1D7] rounded-lg text-[11px] font-semibold text-[#315B48]"
            >
              Capture Device GPS
            </button>
            <button
              type="button"
              onClick={handleRunAiAssistant}
              className="px-3 py-1 bg-[#FAF4E8] border border-[#EAD7BC] rounded-lg text-[11px] font-semibold text-[#875B1E]"
            >
              Run AI Inspection Assistant
            </button>
          </div>
        </div>

        {aiAssist && (
          <div className="bg-[#FAF4E8] border border-[#EAD7BC] rounded-lg p-3 text-xs space-y-1.5 text-[#875B1E]">
            <div className="font-bold">
              AI Inspection Assistant • Discrepancy: {aiAssist.discrepancySeverity}
            </div>
            <div>{aiAssist.inspectionSummary}</div>
            {aiAssist.missingEvidenceChecklist.length > 0 && (
              <div>Missing Checklist: {aiAssist.missingEvidenceChecklist.join(' • ')}</div>
            )}
            <div className="text-[10px]">{aiAssist.disclaimer}</div>
          </div>
        )}

        {submittedNote && (
          <div className="bg-[#E8EFEA] border border-[#BCD2C4] rounded-lg p-3 text-xs text-[#264839] flex items-start gap-2">
            <CheckSquare className="h-4 w-4 text-[#315B48] mt-0.5 flex-shrink-0" />
            <span>{submittedNote}</span>
          </div>
        )}

        <button
          type="submit"
          className="w-full py-3 rounded-lg bg-[#315B48] hover:bg-[#264839] text-white font-bold text-xs flex items-center justify-center gap-2 transition shadow-sm"
        >
          <UploadCloud className="h-4 w-4" />
          <span>Save Inspection Draft (Offline-Safe)</span>
        </button>
      </form>

      {/* Offline Sync Queue */}
      {drafts.length > 0 && (
        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 space-y-2 text-xs">
          <div className="font-bold text-[#343A35]">Offline Inspection Queue ({drafts.length})</div>
          {drafts.slice(0, 5).map((d) => (
            <div key={d.draftId} className="flex items-center justify-between bg-[#FAF8F5] p-2.5 rounded-lg border border-[#E5E1D7]">
              <div>
                <div className="font-mono font-bold text-[#315B48]">{d.workCode} • {d.stageObserved} ({d.physicalProgressPct}%)</div>
                <div className="text-[10px] text-[#5B635D]">Status: {d.syncStatus} {d.errorMessage ? `• ${d.errorMessage}` : ''}</div>
              </div>
              {d.syncStatus !== 'SYNCED' && (
                <button
                  type="button"
                  onClick={() => handleSyncDraft(d)}
                  className="px-2.5 py-1 bg-[#315B48] text-white rounded font-semibold text-[11px]"
                >
                  Sync Now
                </button>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
