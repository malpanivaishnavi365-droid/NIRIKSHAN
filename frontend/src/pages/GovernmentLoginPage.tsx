import React, { useState } from 'react';
import { Shield, Lock, ArrowLeft, AlertCircle, Terminal } from 'lucide-react';
import { authenticateGovernmentToken, isRoleSimulatorEnabled } from '../api/client';
import { RoleSwitcher } from '../components/RoleSwitcher';

interface GovernmentLoginPageProps {
  onSuccessLogin: () => void;
  onBackToPublic: () => void;
}

export const GovernmentLoginPage: React.FC<GovernmentLoginPageProps> = ({
  onSuccessLogin,
  onBackToPublic,
}) => {
  const [token, setToken] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const simulatorAllowed = isRoleSimulatorEnabled();

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      await authenticateGovernmentToken(token);
      onSuccessLogin();
    } catch (err: any) {
      const msg =
        err?.response?.status === 401
          ? 'Authentication failed (HTTP 401): Invalid, expired, or unrecognized government token.'
          : err?.response?.status === 403
          ? 'Access denied (HTTP 403): Token lacks authorized government role or jurisdiction.'
          : err?.message || 'Unable to reach authentication server.';
      setError(msg);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="max-w-xl mx-auto py-8 space-y-6">
      <button
        onClick={onBackToPublic}
        className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#315B48] hover:underline"
      >
        <ArrowLeft className="h-3.5 w-3.5" />
        <span>Back to Public Citizen Portal</span>
      </button>

      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-2xl p-6 md:p-8 shadow-sm space-y-5">
        <div className="flex items-center gap-3 border-b border-[#E5E1D7] pb-4">
          <div className="h-10 w-10 rounded-xl bg-[#315B48] flex items-center justify-center text-white">
            <Lock className="h-5 w-5" />
          </div>
          <div>
            <div className="text-[11px] font-bold uppercase tracking-wider text-[#315B48]">
              Authorized Personnel Only
            </div>
            <h1 className="text-xl font-extrabold text-[#343A35]">
              Government Officer Sign-In
            </h1>
          </div>
        </div>

        <p className="text-xs text-[#5B635D] leading-relaxed">
          Sign in with your government-issued OAuth2 / JWT bearer credential. Your role (Ministry Admin, State Risk Analyst, District Reviewer, or Field Inspector) and geographic jurisdiction are determined strictly by the server-side authentication authority.
        </p>

        {error && (
          <div className="bg-[#F9ECE8] border border-[#E2C5BD] rounded-xl p-3 text-xs text-[#874532] flex items-start gap-2">
            <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4 text-xs">
          <div>
            <label htmlFor="gov-jwt-input" className="block font-semibold text-[#343A35] mb-1.5">
              Government Bearer Token (JWT)
            </label>
            <textarea
              id="gov-jwt-input"
              required
              rows={3}
              value={token}
              onChange={(e) => setToken(e.target.value)}
              placeholder="Paste your signed government JWT token..."
              className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-xl px-3 py-2.5 font-mono text-[11px] text-[#343A35] focus:outline-none focus:border-[#315B48]"
            />
          </div>

          <button
            type="submit"
            disabled={loading}
            className="w-full py-2.5 bg-[#315B48] hover:bg-[#264839] text-white rounded-xl font-bold transition disabled:opacity-50 flex items-center justify-center gap-2"
          >
            <Shield className="h-4 w-4" />
            <span>{loading ? 'Verifying Server-Side Identity...' : 'Authenticate & Open Assigned Dashboard'}</span>
          </button>
        </form>
      </div>

      {/* Development / RBAC Testing Simulator (Compiled out in Production) */}
      {simulatorAllowed && (
        <div className="bg-[#FAF4E8] border border-[#EAD7BC] rounded-2xl p-5 space-y-3">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2 text-xs font-bold text-[#875B1E]">
              <Terminal className="h-4 w-4 text-[#C18B45]" />
              <span>Development &amp; RBAC Testing Simulator</span>
            </div>
            <span className="text-[10px] font-mono bg-white px-2 py-0.5 rounded border border-[#EAD7BC] text-[#875B1E]">
              DEV / TEST ONLY
            </span>
          </div>
          <p className="text-[11px] text-[#875B1E] leading-relaxed">
            Available only in explicit development/testing environments (`import.meta.env.DEV` or `VITE_ENABLE_ROLE_SIMULATOR=true`). Disabled in production builds.
          </p>
          <div className="pt-1">
            <RoleSwitcher />
          </div>
        </div>
      )}
    </div>
  );
};
