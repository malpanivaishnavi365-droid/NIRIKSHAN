import React, { useEffect, useState } from 'react';
import { Activity, ShieldCheck, RefreshCw } from 'lucide-react';
import { fetchSanitizedObservability, SanitizedTraceItem } from '../api/agentic';

export const ObservabilityPage: React.FC = () => {
  const [traces, setTraces] = useState<SanitizedTraceItem[]>([]);
  const [loading, setLoading] = useState(true);

  const load = async () => {
    setLoading(true);
    try {
      const items = await fetchSanitizedObservability();
      setTraces(items);
    } catch {
      setTraces([]);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  return (
    <div className="space-y-5">
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-6 shadow-sm flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <div className="text-xs font-bold uppercase tracking-wider text-[#315B48] flex items-center gap-1.5">
            <Activity className="h-4 w-4" />
            <span>Sanitized Read-Only Agentic Observability</span>
          </div>
          <h1 className="text-xl font-extrabold text-[#343A35]">AI Agent Execution &amp; Policy Trace View</h1>
          <p className="text-xs text-[#5B635D] mt-1">
            Displays sanitized agent workflow traces (confidence, policy reason, duration). Personal identifiers, phone numbers, tokens, and internal VPS/DCI data are strictly redacted.
          </p>
        </div>
        <button
          onClick={load}
          className="px-3 py-2 bg-[#FAF8F5] border border-[#E5E1D7] rounded-xl text-xs font-semibold flex items-center gap-1.5"
        >
          <RefreshCw className="h-3.5 w-3.5" />
          <span>Refresh Traces</span>
        </button>
      </div>

      <div className="bg-[#E8EFEA] border border-[#BCD2C4] rounded-xl p-3 text-xs text-[#264839] flex items-center gap-2">
        <ShieldCheck className="h-4 w-4 shrink-0" />
        <span>Privacy Guard Active: Only sanitized trace summaries and policy outcomes are rendered.</span>
      </div>

      {loading ? (
        <div className="text-xs text-[#5B635D] p-6 text-center">Loading sanitized agent traces...</div>
      ) : traces.length === 0 ? (
        <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-8 text-center text-xs text-[#5B635D]">
          No agent execution traces recorded in the current session yet. Run Multilingual AI Intake or AI Inspection Assistant to generate traces.
        </div>
      ) : (
        <div className="space-y-2.5">
          {traces.map((t, idx) => (
            <div key={`${t.traceId}-${idx}`} className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 text-xs space-y-1">
              <div className="flex flex-wrap justify-between gap-2">
                <span className="font-bold text-[#315B48]">{t.agentName}</span>
                <span className="font-mono text-[11px] text-[#5B635D]">
                  {t.traceId} • {t.durationMs}ms • {t.executionResult}
                </span>
              </div>
              {t.decisionSummary && <div className="text-[#343A35]">{t.decisionSummary}</div>}
              {t.policyReason && <div className="text-[11px] text-[#875B1E]">Policy: {t.policyReason}</div>}
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
