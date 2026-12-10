import React, { useEffect, useState } from 'react';
import {
  FilePlus2,
  ListChecks,
  Search,
  ThumbsUp,
  ShieldAlert,
  CheckCircle2,
  MapPin,
  Clock,
  AlertCircle,
} from 'lucide-react';
import {
  submitCitizenRequest,
  fetchPublicRequests,
  trackCitizenRequest,
  supportCitizenRequest,
  PublicRequestItem,
  CitizenRequestCreationResponse,
} from '../api/citizen';
import { submitCitizenDispute } from '../api/agentic';
import { MultilingualAiIntakePanel } from '../components/MultilingualAiIntakePanel';

interface JanAavashyaktaPageProps {
  initialSection?: 'board' | 'submit' | 'track';
}

const DEVELOPMENT_CATEGORIES = [
  { value: 'EDUCATION', label: 'Education (Schools / Libraries)' },
  { value: 'HEALTH', label: 'Public Health & Family Welfare' },
  { value: 'DRINKING_WATER', label: 'Drinking Water & Sanitation' },
  { value: 'ROADS', label: 'Railways, Roads, Bridges & Pathways' },
  { value: 'COMMUNITY_BUILDINGS', label: 'Public / Community Buildings' },
  { value: 'COMMUNITY_INFRASTRUCTURE', label: 'Public Conveniences, Safety & Security' },
  { value: 'AGRICULTURE_WATER', label: 'Irrigation, Drainage & Flood Control' },
  { value: 'ENERGY', label: 'Energy Supply & Distribution' },
  { value: 'ENVIRONMENT', label: 'Environment, Forests & Natural Resources' },
  { value: 'SPORTS_RECREATION', label: 'Public Recreational Facilities, Sports & Parks' },
  { value: 'OTHER', label: 'Other Potentially Eligible Public Infrastructure' },
];

export const JanAavashyaktaPage: React.FC<JanAavashyaktaPageProps> = ({ initialSection = 'board' }) => {
  const [section, setSection] = useState<'board' | 'submit' | 'track'>(initialSection);

  useEffect(() => {
    setSection(initialSection);
  }, [initialSection]);

  // Public board state
  const [requests, setRequests] = useState<PublicRequestItem[]>([]);
  const [boardLoading, setBoardLoading] = useState(false);
  const [boardError, setBoardError] = useState<string | null>(null);
  const [districtFilter, setDistrictFilter] = useState('');
  const [categoryFilter, setCategoryFilter] = useState('ALL');
  const [supportMessages, setSupportMessages] = useState<Record<string, string>>({});

  // Submit form state
  const [title, setTitle] = useState('');
  const [category, setCategory] = useState('DRINKING_WATER');
  const [stateName, setStateName] = useState('Uttar Pradesh');
  const [district, setDistrict] = useState('Varanasi');
  const [blockTaluka, setBlockTaluka] = useState('');
  const [gramPanchayat, setGramPanchayat] = useState('');
  const [villageLocality, setVillageLocality] = useState('');
  const [description, setDescription] = useState('');
  const [reasonForNeed, setReasonForNeed] = useState('');
  const [peopleAffected, setPeopleAffected] = useState('');
  const [latitude, setLatitude] = useState('');
  const [longitude, setLongitude] = useState('');
  const [citizenName, setCitizenName] = useState('');
  const [citizenContact, setCitizenContact] = useState('');
  const [consentGiven, setConsentGiven] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [createdResult, setCreatedResult] = useState<CitizenRequestCreationResponse | null>(null);

  // Tracking state
  const [trackRefId, setTrackRefId] = useState('');
  const [trackToken, setTrackToken] = useState('');
  const [trackedRequest, setTrackedRequest] = useState<PublicRequestItem | null>(null);
  const [trackError, setTrackError] = useState<string | null>(null);
  const [trackingLoading, setTrackingLoading] = useState(false);
  const [disputeReason, setDisputeReason] = useState('');
  const [disputeMsg, setDisputeMsg] = useState<string | null>(null);

  const loadBoard = async () => {
    setBoardLoading(true);
    setBoardError(null);
    try {
      const res = await fetchPublicRequests({
        district: districtFilter || undefined,
        category: categoryFilter !== 'ALL' ? categoryFilter : undefined,
      });
      setRequests(res.content || []);
    } catch {
      setBoardError('Backend API is offline or unreachable. Connect the NIRIKSHAN backend service to view live moderated citizen requests.');
      setRequests([]);
    } finally {
      setBoardLoading(false);
    }
  };

  useEffect(() => {
    if (section === 'board') {
      loadBoard();
    }
  }, [section, districtFilter, categoryFilter]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitError(null);
    setCreatedResult(null);
    setSubmitting(true);
    try {
      const result = await submitCitizenRequest({
        title,
        category,
        state: stateName,
        district,
        blockTaluka: blockTaluka || undefined,
        gramPanchayat: gramPanchayat || undefined,
        villageLocality,
        description,
        reasonForNeed,
        estimatedPeopleAffected: peopleAffected ? Number(peopleAffected) : undefined,
        latitude: latitude ? Number(latitude) : undefined,
        longitude: longitude ? Number(longitude) : undefined,
        citizenNamePrivate: citizenName || undefined,
        citizenContactPrivate: citizenContact || undefined,
        consentGiven,
      });
      setCreatedResult(result);
      setTitle('');
      setDescription('');
      setReasonForNeed('');
      setPeopleAffected('');
      setConsentGiven(false);
    } catch (err: any) {
      setSubmitError(
        err?.response?.data?.message ||
          'Unable to submit request. Ensure the backend service is running and all required fields meet validation rules.'
      );
    } finally {
      setSubmitting(false);
    }
  };

  const handleSupport = async (referenceId: string) => {
    try {
      const localKey =
        localStorage.getItem('nirikshan_supporter_key') ||
        (() => {
          const generated = `cit-${Math.random().toString(36).slice(2)}-${Date.now()}`;
          localStorage.setItem('nirikshan_supporter_key', generated);
          return generated;
        })();
      const res = await supportCitizenRequest(referenceId, localKey);
      setRequests((prev) =>
        prev.map((r) => (r.referenceId === referenceId ? { ...r, supportCount: res.supportCount } : r))
      );
      setSupportMessages((prev) => ({ ...prev, [referenceId]: res.note }));
    } catch {
      setSupportMessages((prev) => ({
        ...prev,
        [referenceId]: 'Could not record support. Please ensure backend service is running.',
      }));
    }
  };

  const handleTrack = async (e: React.FormEvent) => {
    e.preventDefault();
    setTrackError(null);
    setTrackedRequest(null);
    setTrackingLoading(true);
    try {
      const item = await trackCitizenRequest(trackRefId.trim(), trackToken.trim());
      setTrackedRequest(item);
    } catch (err: any) {
      setTrackError(
        err?.response?.data?.message ||
          'Request not found or tracking token invalid. Please verify both your Reference ID and Tracking Token.'
      );
    } finally {
      setTrackingLoading(false);
    }
  };

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-6 shadow-sm space-y-3">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div>
            <div className="text-xs font-bold uppercase tracking-wider text-[#315B48]">
              Citizen Development Request Board
            </div>
            <h1 className="text-2xl font-extrabold text-[#343A35]">
              Jan Aavashyakta — जन आवश्यकता
            </h1>
            <p className="text-xs text-[#5B635D] max-w-2xl mt-1">
              Submit and explore community development needs for your village or locality.
              Submissions are reviewed for completeness and eligibility—this is not an official government grievance portal or a guarantee of MPLADS funding.
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <button
              onClick={() => setSection('board')}
              className={`px-3 py-2 rounded-xl text-xs font-semibold flex items-center gap-1.5 border transition ${
                section === 'board'
                  ? 'bg-[#315B48] text-white border-[#315B48]'
                  : 'bg-[#FAF8F5] text-[#343A35] border-[#E5E1D7]'
              }`}
            >
              <ListChecks className="h-3.5 w-3.5" />
              <span>Public Request Board</span>
            </button>
            <button
              onClick={() => setSection('submit')}
              className={`px-3 py-2 rounded-xl text-xs font-semibold flex items-center gap-1.5 border transition ${
                section === 'submit'
                  ? 'bg-[#315B48] text-white border-[#315B48]'
                  : 'bg-[#FAF8F5] text-[#343A35] border-[#E5E1D7]'
              }`}
            >
              <FilePlus2 className="h-3.5 w-3.5" />
              <span>Submit Need</span>
            </button>
            <button
              onClick={() => setSection('track')}
              className={`px-3 py-2 rounded-xl text-xs font-semibold flex items-center gap-1.5 border transition ${
                section === 'track'
                  ? 'bg-[#315B48] text-white border-[#315B48]'
                  : 'bg-[#FAF8F5] text-[#343A35] border-[#E5E1D7]'
              }`}
            >
              <Search className="h-3.5 w-3.5" />
              <span>Track My Request</span>
            </button>
          </div>
        </div>

        <div className="bg-[#FAF4E8] border border-[#EAD7BC] rounded-xl p-3 text-[11px] text-[#875B1E] flex items-start gap-2">
          <ShieldAlert className="h-4 w-4 text-[#C18B45] shrink-0 mt-0.5" />
          <span>
            <strong>Important Distinction:</strong> Accepting a citizen request for further consideration does <strong>not</strong> make it an approved or sanctioned MPLADS work. Official sanction requires MP recommendation and District Authority approval.
          </span>
        </div>
      </div>

      {/* SECTION 1: PUBLIC BOARD */}
      {section === 'board' && (
        <div className="space-y-4">
          <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 flex flex-wrap gap-3 items-center justify-between">
            <div className="flex flex-wrap gap-3 items-center">
              <select
                value={categoryFilter}
                onChange={(e) => setCategoryFilter(e.target.value)}
                className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-1.5 text-xs font-medium text-[#343A35]"
              >
                <option value="ALL">All Categories</option>
                {DEVELOPMENT_CATEGORIES.map((c) => (
                  <option key={c.value} value={c.value}>{c.label}</option>
                ))}
              </select>
              <input
                type="text"
                value={districtFilter}
                onChange={(e) => setDistrictFilter(e.target.value)}
                placeholder="Filter by district..."
                className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-1.5 text-xs text-[#343A35]"
              />
            </div>
            <div className="text-[11px] text-[#5B635D]">
              Showing only moderated &amp; approved-for-publication requests
            </div>
          </div>

          {boardError && (
            <div className="bg-[#FAF4E8] border border-[#EAD7BC] rounded-xl p-4 text-xs text-[#875B1E] flex items-center gap-2">
              <AlertCircle className="h-4 w-4 text-[#C18B45] shrink-0" />
              <span>{boardError}</span>
            </div>
          )}

          {!boardLoading && !boardError && requests.length === 0 && (
            <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-8 text-center text-xs text-[#5B635D]">
              No moderated public development requests found yet. Submit a new community need or check back after moderation.
            </div>
          )}

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {requests.map((req) => (
              <div key={req.id} className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-3">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-mono text-[11px] font-bold text-[#315B48] bg-[#E8EFEA] px-2 py-0.5 rounded border border-[#BCD2C4]">
                    {req.referenceId}
                  </span>
                  <span className="text-[10px] font-semibold px-2 py-0.5 rounded bg-[#FAF8F5] border border-[#E5E1D7] text-[#343A35]">
                    {req.status.replace(/_/g, ' ')}
                  </span>
                </div>
                <h3 className="text-sm font-bold text-[#343A35]">{req.title}</h3>
                <p className="text-xs text-[#5B635D] leading-relaxed">{req.description}</p>
                <div className="flex flex-wrap items-center gap-3 text-[11px] text-[#5B635D]">
                  <span className="flex items-center gap-1">
                    <MapPin className="h-3.5 w-3.5 text-[#315B48]" />
                    {req.villageLocality}, {req.district}
                  </span>
                  <span className="flex items-center gap-1">
                    <Clock className="h-3.5 w-3.5 text-[#C18B45]" />
                    {new Date(req.createdAt).toLocaleDateString()}
                  </span>
                </div>
                <div className="pt-2 border-t border-[#E5E1D7] flex items-center justify-between gap-2">
                  <button
                    onClick={() => handleSupport(req.referenceId)}
                    className="px-3 py-1.5 rounded-lg bg-[#E8EFEA] hover:bg-[#D5E3DA] text-[#264839] text-xs font-semibold flex items-center gap-1.5 transition"
                  >
                    <ThumbsUp className="h-3.5 w-3.5" />
                    <span>Support ({req.supportCount})</span>
                  </button>
                  <span className="text-[10px] text-[#5B635D]">
                    Category: {req.category.replace(/_/g, ' ')}
                  </span>
                </div>
                {supportMessages[req.referenceId] && (
                  <div className="text-[10px] text-[#5B635D] bg-[#FAF8F5] p-2 rounded border border-[#E5E1D7]">
                    {supportMessages[req.referenceId]}
                  </div>
                )}
              </div>
            ))}
          </div>
        </div>
      )}

      {/* SECTION 2: SUBMIT REQUEST */}
      {section === 'submit' && (
        <div className="space-y-4">
          <MultilingualAiIntakePanel
            district={district}
            onConfirmDraft={(draft) => {
              setTitle(draft.title);
              setCategory(draft.category);
              setDescription(draft.description);
              if (draft.district) setDistrict(draft.district);
              if (draft.estimatedPeopleAffected) setPeopleAffected(String(draft.estimatedPeopleAffected));
            }}
          />
          <form onSubmit={handleSubmit} className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-6 shadow-sm space-y-4">
          <h2 className="text-base font-bold text-[#343A35]">Submit a Public Development Request</h2>

          {createdResult && (
            <div className="bg-[#E8EFEA] border border-[#BCD2C4] rounded-xl p-4 space-y-2 text-xs text-[#264839]">
              <div className="flex items-center gap-2 font-bold">
                <CheckCircle2 className="h-4 w-4 text-[#315B48]" />
                <span>Request Submitted Successfully</span>
              </div>
              <div>
                <strong>Reference ID:</strong> <span className="font-mono">{createdResult.referenceId}</span>
              </div>
              <div>
                <strong>Private Tracking Token (save this securely):</strong>{' '}
                <span className="font-mono bg-white px-2 py-0.5 rounded border border-[#BCD2C4]">{createdResult.trackingToken}</span>
              </div>
              <div className="text-[11px]">{createdResult.disclaimer}</div>
            </div>
          )}

          {submitError && (
            <div className="bg-[#F9ECE8] border border-[#E2C5BD] rounded-xl p-3 text-xs text-[#874532]">
              {submitError}
            </div>
          )}

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4 text-xs">
            <div className="md:col-span-2">
              <label className="block font-semibold text-[#343A35] mb-1">Request Title *</label>
              <input
                required
                minLength={5}
                maxLength={300}
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                placeholder="e.g., Drinking water solar overhead tank for Rampur ward"
                className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2"
              />
            </div>

            <div>
              <label className="block font-semibold text-[#343A35] mb-1">Development Category *</label>
              <select
                value={category}
                onChange={(e) => setCategory(e.target.value)}
                className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2"
              >
                {DEVELOPMENT_CATEGORIES.map((c) => (
                  <option key={c.value} value={c.value}>{c.label}</option>
                ))}
              </select>
              <span className="text-[10px] text-[#5B635D]">
                Selecting a category does not automatically establish MPLADS eligibility.
              </span>
            </div>

            <div>
              <label className="block font-semibold text-[#343A35] mb-1">State *</label>
              <input
                required
                value={stateName}
                onChange={(e) => setStateName(e.target.value)}
                className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2"
              />
            </div>

            <div>
              <label className="block font-semibold text-[#343A35] mb-1">District *</label>
              <input
                required
                value={district}
                onChange={(e) => setDistrict(e.target.value)}
                className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2"
              />
            </div>

            <div>
              <label className="block font-semibold text-[#343A35] mb-1">Block / Taluka</label>
              <input
                value={blockTaluka}
                onChange={(e) => setBlockTaluka(e.target.value)}
                className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2"
              />
            </div>

            <div>
              <label className="block font-semibold text-[#343A35] mb-1">Gram Panchayat</label>
              <input
                value={gramPanchayat}
                onChange={(e) => setGramPanchayat(e.target.value)}
                className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2"
              />
            </div>

            <div>
              <label className="block font-semibold text-[#343A35] mb-1">Village / Locality *</label>
              <input
                required
                value={villageLocality}
                onChange={(e) => setVillageLocality(e.target.value)}
                className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2"
              />
            </div>

            <div className="md:col-span-2">
              <label className="block font-semibold text-[#343A35] mb-1">Detailed Description of Public Need *</label>
              <textarea
                required
                minLength={15}
                rows={3}
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2"
              />
            </div>

            <div className="md:col-span-2">
              <label className="block font-semibold text-[#343A35] mb-1">Reason Why Development Is Needed *</label>
              <textarea
                required
                minLength={10}
                rows={2}
                value={reasonForNeed}
                onChange={(e) => setReasonForNeed(e.target.value)}
                className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2"
              />
            </div>

            <div>
              <label className="block font-semibold text-[#343A35] mb-1">
                Approx. People Affected (Optional — Citizen-Reported)
              </label>
              <input
                type="number"
                min={1}
                value={peopleAffected}
                onChange={(e) => setPeopleAffected(e.target.value)}
                className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2"
              />
            </div>

            <div className="grid grid-cols-2 gap-2">
              <div>
                <label className="block font-semibold text-[#343A35] mb-1">Latitude (Optional)</label>
                <input
                  type="number"
                  step="any"
                  value={latitude}
                  onChange={(e) => setLatitude(e.target.value)}
                  className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2"
                />
              </div>
              <div>
                <label className="block font-semibold text-[#343A35] mb-1">Longitude (Optional)</label>
                <input
                  type="number"
                  step="any"
                  value={longitude}
                  onChange={(e) => setLongitude(e.target.value)}
                  className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2"
                />
              </div>
            </div>

            <div>
              <label className="block font-semibold text-[#343A35] mb-1">
                Your Name (Optional — Kept Strictly Private)
              </label>
              <input
                value={citizenName}
                onChange={(e) => setCitizenName(e.target.value)}
                className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2"
              />
            </div>

            <div>
              <label className="block font-semibold text-[#343A35] mb-1">
                Contact Phone/Email (Optional — Never Published)
              </label>
              <input
                value={citizenContact}
                onChange={(e) => setCitizenContact(e.target.value)}
                className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2"
              />
            </div>
          </div>

          <label className="flex items-start gap-2 text-xs text-[#343A35] bg-[#FAF8F5] p-3 rounded-lg border border-[#E5E1D7]">
            <input
              type="checkbox"
              required
              checked={consentGiven}
              onChange={(e) => setConsentGiven(e.target.checked)}
              className="mt-0.5"
            />
            <span>
              I consent to public display of the anonymized project need (title, village/district, description) after moderation. My private contact details will never be published, and I understand this submission is a request for consideration, not an official MPLADS sanction.
            </span>
          </label>

          <button
            type="submit"
            disabled={submitting}
            className="px-5 py-2.5 bg-[#315B48] hover:bg-[#264839] text-white rounded-xl text-xs font-bold transition disabled:opacity-50"
          >
            {submitting ? 'Submitting...' : 'Submit Development Request'}
          </button>
        </form>
        </div>
      )}

      {/* SECTION 3: TRACK MY REQUEST */}
      {section === 'track' && (
        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-6 shadow-sm space-y-4">
          <h2 className="text-base font-bold text-[#343A35]">Track Your Jan Aavashyakta Request</h2>
          <form onSubmit={handleTrack} className="grid grid-cols-1 md:grid-cols-3 gap-3 text-xs">
            <input
              required
              value={trackRefId}
              onChange={(e) => setTrackRefId(e.target.value)}
              placeholder="Reference ID (e.g. JA-2026-...)"
              className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2 font-mono"
            />
            <input
              required
              value={trackToken}
              onChange={(e) => setTrackToken(e.target.value)}
              placeholder="Private Tracking Token"
              className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-2 font-mono"
            />
            <button
              type="submit"
              disabled={trackingLoading}
              className="bg-[#315B48] hover:bg-[#264839] text-white rounded-lg px-4 py-2 font-bold"
            >
              {trackingLoading ? 'Checking...' : 'Check Status'}
            </button>
          </form>

          {trackError && (
            <div className="bg-[#F9ECE8] border border-[#E2C5BD] rounded-xl p-3 text-xs text-[#874532]">
              {trackError}
            </div>
          )}

          {trackedRequest && (
            <div className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-xl p-4 space-y-3 text-xs">
              <div className="flex items-center justify-between">
                <span className="font-mono font-bold text-[#315B48]">{trackedRequest.referenceId}</span>
                <span className="px-2 py-0.5 rounded bg-[#E8EFEA] text-[#264839] font-bold">
                  {trackedRequest.status.replace(/_/g, ' ')}
                </span>
              </div>
              <div className="font-bold text-sm text-[#343A35]">{trackedRequest.title}</div>
              <div className="text-[#5B635D]">
                Moderation: <strong>{trackedRequest.moderationStatus}</strong> • Eligibility: <strong>{trackedRequest.eligibilityStatus}</strong>
              </div>
              {trackedRequest.history && trackedRequest.history.length > 0 && (
                <div className="space-y-1.5 pt-2 border-t border-[#E5E1D7]">
                  <div className="font-semibold text-[#343A35]">Status History</div>
                  {trackedRequest.history.map((h, idx) => (
                    <div key={idx} className="text-[11px] text-[#5B635D] flex justify-between">
                      <span>{h.newStatus.replace(/_/g, ' ')} — {h.reason}</span>
                      <span>{new Date(h.changedAt).toLocaleString()}</span>
                    </div>
                  ))}
                </div>
              )}

              {/* Citizen Dispute & Automatic Reopening */}
              <div className="pt-3 border-t border-[#E5E1D7] space-y-2">
                <div className="font-semibold text-[#343A35]">Dispute Resolution / Request Reopening</div>
                <div className="flex flex-col sm:flex-row gap-2">
                  <input
                    value={disputeReason}
                    onChange={(e) => setDisputeReason(e.target.value)}
                    placeholder="Explain why you dispute this status or resolution (min 10 chars)..."
                    className="flex-1 bg-white border border-[#E5E1D7] rounded-lg px-3 py-1.5 text-xs"
                  />
                  <button
                    type="button"
                    onClick={async () => {
                      setDisputeMsg(null);
                      try {
                        const res = await submitCitizenDispute('REQUEST', trackedRequest.referenceId, disputeReason);
                        setDisputeMsg(`Dispute ${res.disputeReferenceId} recorded; case reopened for authorized review.`);
                        setDisputeReason('');
                      } catch {
                        setDisputeMsg('Unable to submit dispute. Ensure backend is running and reason is at least 10 characters.');
                      }
                    }}
                    disabled={disputeReason.trim().length < 10}
                    className="px-3 py-1.5 bg-[#A65D48] text-white rounded-lg font-bold disabled:opacity-50"
                  >
                    Dispute &amp; Reopen
                  </button>
                </div>
                {disputeMsg && <div className="text-[11px] text-[#264839] font-medium">{disputeMsg}</div>}
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
};
