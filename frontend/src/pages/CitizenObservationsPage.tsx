import React, { useEffect, useState } from 'react';
import { Eye, Search, ShieldCheck, CheckCircle2, AlertCircle } from 'lucide-react';
import {
  submitCitizenObservation,
  trackCitizenObservation,
  ObservationCreationResponse,
  ObservationTrackingItem,
} from '../api/citizen';
import { fetchPublicProjectsList, PublicProjectDetailDto } from '../data/publicProjects';

interface CitizenObservationsPageProps {
  initialProjectId?: string;
}

const OBSERVATION_CATEGORIES = [
  { value: 'INFO_BOARD_MISSING', label: 'Public Information Board Missing' },
  { value: 'FACILITY_LOCKED', label: 'Facility Locked / Inaccessible to Public' },
  { value: 'WORK_INCOMPLETE', label: 'Work Appears Incomplete' },
  { value: 'NOT_STARTED', label: 'Construction Appears Not Started' },
  { value: 'MAINTENANCE_NEEDED', label: 'Public Facility Requires Attention' },
  { value: 'OTHER_FACTUAL', label: 'Other Factual Ground Observation' },
];

export const CitizenObservationsPage: React.FC<CitizenObservationsPageProps> = ({ initialProjectId }) => {
  const [projects, setProjects] = useState<PublicProjectDetailDto[]>([]);
  const [projectId, setProjectId] = useState(initialProjectId || '');
  const [category, setCategory] = useState('INFO_BOARD_MISSING');
  const [description, setDescription] = useState('');
  const [contact, setContact] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [created, setCreated] = useState<ObservationCreationResponse | null>(null);

  const [trackRef, setTrackRef] = useState('');
  const [tracked, setTracked] = useState<ObservationTrackingItem | null>(null);
  const [trackError, setTrackError] = useState<string | null>(null);

  useEffect(() => {
    fetchPublicProjectsList().then((list) => {
      setProjects(list);
      if (!projectId && list.length > 0) {
        setProjectId(list[0].id);
      }
    });
  }, []);

  useEffect(() => {
    if (initialProjectId) setProjectId(initialProjectId);
  }, [initialProjectId]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitError(null);
    setCreated(null);
    setSubmitting(true);
    try {
      const res = await submitCitizenObservation({
        projectId,
        observationCategory: category,
        description,
        citizenContactPrivate: contact || undefined,
      });
      setCreated(res);
      setDescription('');
      setContact('');
    } catch (err: any) {
      setSubmitError(
        err?.response?.data?.message ||
          'Unable to submit observation. Ensure the backend service is running and the selected project exists in PostgreSQL.'
      );
    } finally {
      setSubmitting(false);
    }
  };

  const handleTrack = async (e: React.FormEvent) => {
    e.preventDefault();
    setTrackError(null);
    setTracked(null);
    try {
      const res = await trackCitizenObservation(trackRef.trim());
      setTracked(res);
    } catch {
      setTrackError('Observation reference not found or backend offline.');
    }
  };

  return (
    <div className="space-y-6">
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-6 shadow-sm space-y-2">
        <div className="text-xs font-bold uppercase tracking-wider text-[#A65D48]">
          Existing Sanctioned Works Only — Separate from Jan Aavashyakta
        </div>
        <h1 className="text-2xl font-extrabold text-[#343A35]">
          Citizen Ground Observations
        </h1>
        <p className="text-xs text-[#5B635D] max-w-2xl">
          Report factual ground-level observations about an existing MPLADS work (for example, a missing site board or locked facility). Submissions are routed privately to the authorized District Reviewer queue and are never published raw as verified facts or accusations.
        </p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <form onSubmit={handleSubmit} className="lg:col-span-7 bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-6 shadow-sm space-y-4 text-xs">
          <div className="flex items-center gap-2 font-bold text-sm text-[#343A35]">
            <Eye className="h-4 w-4 text-[#A65D48]" />
            <span>Submit Factual Ground Observation</span>
          </div>

          {created && (
            <div className="bg-[#E8EFEA] border border-[#BCD2C4] rounded-xl p-4 space-y-1 text-[#264839]">
              <div className="flex items-center gap-1.5 font-bold">
                <CheckCircle2 className="h-4 w-4 text-[#315B48]" />
                <span>Observation Routed for Review</span>
              </div>
              <div>Reference ID: <strong className="font-mono">{created.referenceId}</strong></div>
              <div className="text-[11px]">{created.disclaimer}</div>
            </div>
          )}

          {submitError && (
            <div className="bg-[#F9ECE8] border border-[#E2C5BD] rounded-xl p-3 text-[#874532] flex items-center gap-2">
              <AlertCircle className="h-4 w-4 shrink-0" />
              <span>{submitError}</span>
            </div>
          )}

          <div>
            <label className="block font-semibold text-[#343A35] mb-1">Select Existing MPLADS Work *</label>
            <select
              required
              value={projectId}
              onChange={(e) => setProjectId(e.target.value)}
              className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2"
            >
              {projects.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.workCode} — {p.title} ({p.district})
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="block font-semibold text-[#343A35] mb-1">Observation Category *</label>
            <select
              value={category}
              onChange={(e) => setCategory(e.target.value)}
              className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2"
            >
              {OBSERVATION_CATEGORIES.map((c) => (
                <option key={c.value} value={c.value}>{c.label}</option>
              ))}
            </select>
          </div>

          <div>
            <label className="block font-semibold text-[#343A35] mb-1">Factual Description *</label>
            <textarea
              required
              minLength={10}
              rows={4}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Describe what you observed on site factually (dates, visible status, accessibility)..."
              className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2"
            />
          </div>

          <div>
            <label className="block font-semibold text-[#343A35] mb-1">
              Optional Contact (Kept Strictly Private)
            </label>
            <input
              value={contact}
              onChange={(e) => setContact(e.target.value)}
              className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2"
            />
          </div>

          <button
            type="submit"
            disabled={submitting}
            className="px-5 py-2.5 bg-[#A65D48] hover:bg-[#8E4C39] text-white rounded-xl font-bold transition disabled:opacity-50"
          >
            {submitting ? 'Submitting...' : 'Submit Ground Observation'}
          </button>
        </form>

        <div className="lg:col-span-5 space-y-4">
          <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-6 shadow-sm space-y-3 text-xs">
            <div className="flex items-center gap-2 font-bold text-sm text-[#343A35]">
              <Search className="h-4 w-4 text-[#315B48]" />
              <span>Track Observation Status</span>
            </div>
            <form onSubmit={handleTrack} className="flex gap-2">
              <input
                required
                value={trackRef}
                onChange={(e) => setTrackRef(e.target.value)}
                placeholder="OBS-2026-..."
                className="flex-1 bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2 font-mono"
              />
              <button type="submit" className="px-4 py-2 bg-[#315B48] text-white rounded-lg font-bold">
                Track
              </button>
            </form>
            {trackError && <div className="text-[#874532]">{trackError}</div>}
            {tracked && (
              <div className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-xl p-3 space-y-1">
                <div className="font-mono font-bold text-[#315B48]">{tracked.referenceId}</div>
                <div>Status: <strong>{tracked.status}</strong></div>
                <div>Moderation: <strong>{tracked.moderationStatus}</strong></div>
                <div className="text-[11px] text-[#5B635D]">
                  Submitted: {new Date(tracked.submittedAt).toLocaleString()}
                </div>
              </div>
            )}
          </div>

          <div className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-2xl p-4 text-[11px] text-[#5B635D] space-y-1.5">
            <div className="flex items-center gap-1.5 font-bold text-[#343A35]">
              <ShieldCheck className="h-4 w-4 text-[#315B48]" />
              <span>Moderation &amp; Privacy Safeguard</span>
            </div>
            <p>
              Citizen observations are treated as verification signals for authorized District Reviewers—never as automatic proof of irregularity. Personal contact details are never disclosed publicly.
            </p>
          </div>
        </div>
      </div>
    </div>
  );
};
