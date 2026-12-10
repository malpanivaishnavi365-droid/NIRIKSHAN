import React, { useEffect, useState } from 'react';
import { ShieldCheck, AlertCircle, CheckCircle2 } from 'lucide-react';
import {
  fetchReviewerRequests,
  submitReviewerRequestDecision,
  fetchReviewerObservations,
  submitReviewerObservationDecision,
  PublicRequestItem,
  ReviewerObservationItem,
} from '../api/citizen';

export const ReviewerCitizenQueuePage: React.FC = () => {
  const [tab, setTab] = useState<'requests' | 'observations'>('requests');
  const [requests, setRequests] = useState<PublicRequestItem[]>([]);
  const [observations, setObservations] = useState<ReviewerObservationItem[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const loadQueue = async () => {
    setError(null);
    try {
      const [reqRes, obsRes] = await Promise.all([
        fetchReviewerRequests(),
        fetchReviewerObservations(),
      ]);
      setRequests(reqRes.content || []);
      setObservations(obsRes.content || []);
    } catch (err: any) {
      setError(
        err?.response?.status === 403
          ? 'Access denied: Your role or district jurisdiction does not permit viewing this queue.'
          : 'Unable to load citizen review queue. Connect the live backend service.'
      );
    }
  };

  useEffect(() => {
    loadQueue();
  }, []);

  const handleRequestAction = async (id: string, newStatus: string, moderationStatus: string) => {
    setFeedback(null);
    try {
      await submitReviewerRequestDecision(id, {
        newStatus,
        moderationStatus,
        reason: `Reviewer action: ${newStatus} (${moderationStatus})`,
      });
      setFeedback(`Updated request ${id} to ${newStatus}.`);
      loadQueue();
    } catch {
      setError('Failed to record decision.');
    }
  };

  const handleObservationAction = async (id: string, status: string, moderationStatus: string) => {
    setFeedback(null);
    try {
      await submitReviewerObservationDecision(id, {
        status,
        moderationStatus,
        reviewerNotePrivate: `Reviewed via Reviewer Queue: ${status}`,
      });
      setFeedback(`Updated observation ${id} to ${status}.`);
      loadQueue();
    } catch {
      setError('Failed to record observation decision.');
    }
  };

  return (
    <div className="space-y-5">
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-6 shadow-sm flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <div className="text-xs font-bold uppercase tracking-wider text-[#315B48] flex items-center gap-1.5">
            <ShieldCheck className="h-4 w-4" />
            <span>Authorized Jurisdiction Queue</span>
          </div>
          <h1 className="text-xl font-extrabold text-[#343A35]">
            Citizen Requests &amp; Ground Observations Review
          </h1>
        </div>
        <div className="flex gap-2 text-xs">
          <button
            onClick={() => setTab('requests')}
            className={`px-3 py-2 rounded-lg font-bold border ${
              tab === 'requests' ? 'bg-[#315B48] text-white border-[#315B48]' : 'bg-[#FAF8F5] border-[#E5E1D7]'
            }`}
          >
            Jan Aavashyakta ({requests.length})
          </button>
          <button
            onClick={() => setTab('observations')}
            className={`px-3 py-2 rounded-lg font-bold border ${
              tab === 'observations' ? 'bg-[#A65D48] text-white border-[#A65D48]' : 'bg-[#FAF8F5] border-[#E5E1D7]'
            }`}
          >
            Ground Observations ({observations.length})
          </button>
        </div>
      </div>

      {error && (
        <div className="bg-[#FAF4E8] border border-[#EAD7BC] rounded-xl p-4 text-xs text-[#875B1E] flex items-center gap-2">
          <AlertCircle className="h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {feedback && (
        <div className="bg-[#E8EFEA] border border-[#BCD2C4] rounded-xl p-3 text-xs text-[#264839] flex items-center gap-2">
          <CheckCircle2 className="h-4 w-4 shrink-0" />
          <span>{feedback}</span>
        </div>
      )}

      {tab === 'requests' && (
        <div className="space-y-3">
          {requests.map((r) => (
            <div key={r.id} className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 text-xs space-y-2">
              <div className="flex justify-between items-center">
                <span className="font-mono font-bold text-[#315B48]">{r.referenceId}</span>
                <span className="font-semibold">{r.status} • {r.moderationStatus}</span>
              </div>
              <div className="font-bold text-sm">{r.title}</div>
              <div className="text-[#5B635D]">{r.villageLocality}, {r.district}, {r.state}</div>
              <div className="flex flex-wrap gap-2 pt-2">
                <button
                  onClick={() => handleRequestAction(r.id, 'INITIAL_REVIEW', 'APPROVED_FOR_PUBLIC')}
                  className="px-3 py-1 bg-[#315B48] text-white rounded font-semibold"
                >
                  Approve Public &amp; Initial Review
                </button>
                <button
                  onClick={() => handleRequestAction(r.id, 'ACCEPTED_FOR_FURTHER_CONSIDERATION', 'APPROVED_FOR_PUBLIC')}
                  className="px-3 py-1 bg-[#C18B45] text-white rounded font-semibold"
                >
                  Accept for Consideration
                </button>
                <button
                  onClick={() => handleRequestAction(r.id, 'NOT_ELIGIBLE', 'REJECTED_FROM_PUBLIC')}
                  className="px-3 py-1 bg-[#A65D48] text-white rounded font-semibold"
                >
                  Mark Not Eligible
                </button>
              </div>
            </div>
          ))}
        </div>
      )}

      {tab === 'observations' && (
        <div className="space-y-3">
          {observations.map((o) => (
            <div key={o.id} className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 text-xs space-y-2">
              <div className="flex justify-between items-center">
                <span className="font-mono font-bold text-[#A65D48]">{o.referenceId}</span>
                <span className="font-semibold">{o.status} • {o.moderationStatus}</span>
              </div>
              <div className="font-bold">{o.observationCategory.replace(/_/g, ' ')}</div>
              <p className="text-[#5B635D]">{o.description}</p>
              <div className="flex flex-wrap gap-2 pt-2">
                <button
                  onClick={() => handleObservationAction(o.id, 'VERIFICATION_IN_PROGRESS', 'APPROVED_FOR_REVIEW')}
                  className="px-3 py-1 bg-[#315B48] text-white rounded font-semibold"
                >
                  Start Verification
                </button>
                <button
                  onClick={() => handleObservationAction(o.id, 'RESOLVED', 'APPROVED_FOR_REVIEW')}
                  className="px-3 py-1 bg-[#264839] text-white rounded font-semibold"
                >
                  Resolve
                </button>
                <button
                  onClick={() => handleObservationAction(o.id, 'DISMISSED', 'REJECTED_FROM_PUBLIC')}
                  className="px-3 py-1 bg-[#A65D48] text-white rounded font-semibold"
                >
                  Dismiss
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
