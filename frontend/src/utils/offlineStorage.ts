/**
 * Offline Draft Storage Utility for Field Inspectors & Mobile Clients.
 *
 * Implements bounded local storage for inspection checklists and draft observations
 * to ensure observations can be captured on-site without continuous cellular connectivity.
 *
 * SECURITY: Never stores authentication credentials, JWTs, or confidential dossiers in localStorage.
 */

export interface OfflineInspectionDraft {
  draftId: string;
  projectId: string;
  workCode: string;
  stageObserved: string;
  physicalProgressPct: number;
  remarks: string;
  mbNumber?: string;
  gpsLatitude?: number;
  gpsLongitude?: number;
  gpsAccuracyMeters?: number;
  clientCapturedAt: string;
  syncStatus: 'DRAFT_LOCAL' | 'PENDING_SYNC' | 'SYNCED' | 'SYNC_FAILED';
  retryCount?: number;
  idempotencyKey?: string;
  errorMessage?: string;
}

const STORAGE_KEY_INSPECTIONS = 'nirikshan_offline_inspections';

export const getOfflineDrafts = (): OfflineInspectionDraft[] => {
  try {
    const raw = localStorage.getItem(STORAGE_KEY_INSPECTIONS);
    if (raw) {
      return JSON.parse(raw);
    }
  } catch (e) {
    console.error('Failed to parse offline inspection drafts from localStorage', e);
  }
  return [];
};

export const saveOfflineDraft = (draft: Omit<OfflineInspectionDraft, 'draftId' | 'clientCapturedAt' | 'syncStatus'>): OfflineInspectionDraft => {
  const drafts = getOfflineDrafts();
  const draftId = 'draft-' + Math.random().toString(36).substring(2, 9) + '-' + Date.now();
  const newDraft: OfflineInspectionDraft = {
    ...draft,
    draftId,
    clientCapturedAt: new Date().toISOString(),
    syncStatus: 'DRAFT_LOCAL',
    retryCount: 0,
    idempotencyKey: `idem-${draft.workCode}-${Date.now()}`,
  };

  drafts.unshift(newDraft);
  // Keep bounded queue of max 50 offline drafts
  if (drafts.length > 50) {
    drafts.length = 50;
  }

  localStorage.setItem(STORAGE_KEY_INSPECTIONS, JSON.stringify(drafts));
  return newDraft;
};

export const updateDraftStatus = (draftId: string, status: OfflineInspectionDraft['syncStatus'], error?: string) => {
  const drafts = getOfflineDrafts();
  const target = drafts.find(d => d.draftId === draftId);
  if (target) {
    target.syncStatus = status;
    target.errorMessage = error;
    if (status === 'SYNC_FAILED') {
      target.retryCount = (target.retryCount || 0) + 1;
    }
    localStorage.setItem(STORAGE_KEY_INSPECTIONS, JSON.stringify(drafts));
  }
};
