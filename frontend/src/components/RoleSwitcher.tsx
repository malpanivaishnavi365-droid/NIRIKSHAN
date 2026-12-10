import React, { useEffect, useState } from 'react';
import { PRESET_USERS, UserProfile } from '../types/auth';
import { getActiveUser, setActiveUser } from '../api/client';
import { Shield, ChevronDown, ChevronRight, ArrowLeft, Check } from 'lucide-react';

export const RoleSwitcher: React.FC = () => {
  const [currentUser, setCurrentUser] = useState<UserProfile>(getActiveUser());
  const [isOpen, setIsOpen] = useState(false);
  const [view, setView] = useState<'main' | 'field_inspectors'>('main');

  useEffect(() => {
    const handler = () => setCurrentUser(getActiveUser());
    window.addEventListener('nirikshan_user_changed', handler);
    return () => window.removeEventListener('nirikshan_user_changed', handler);
  }, []);

  const handleSelect = (user: UserProfile) => {
    setActiveUser(user);
    setCurrentUser(user);
    setIsOpen(false);
    setView('main');
  };

  // Group identities
  const adminNationwide = PRESET_USERS.admin_nationwide;
  const analystUp = PRESET_USERS.analyst_up;
  const reviewerVaranasi = PRESET_USERS.reviewer_varanasi;
  const reviewerGorakhpur = PRESET_USERS.reviewer_gorakhpur;
  const guestPublic = PRESET_USERS.guest_public;

  const fieldInspectors = Object.values(PRESET_USERS).filter(
    (u) => u.role === 'FIELD_INSPECTOR'
  );

  const isCurrentInspector = currentUser.role === 'FIELD_INSPECTOR';

  return (
    <div className="relative">
      <button
        onClick={() => {
          setIsOpen(!isOpen);
          setView('main');
        }}
        className="flex items-center space-x-2 bg-[#FAF8F5] hover:bg-[#F2EFE9] border border-[#E5E1D7] rounded-lg px-3 py-1.5 text-xs text-[#343A35] transition-colors shadow-sm"
        title="Switch Government Authority Identity for Security & Jurisdiction Testing"
      >
        <Shield className="h-3.5 w-3.5 text-[#315B48]" />
        <div className="text-left">
          <div className="font-semibold text-[#343A35] leading-tight flex items-center space-x-1.5">
            <span>{currentUser.name}</span>
          </div>
          <div className="text-[10px] text-[#315B48] font-mono font-medium">{currentUser.badge}</div>
        </div>
        <ChevronDown className="h-3.5 w-3.5 text-[#5B635D] ml-1" />
      </button>

      {isOpen && (
        <div className="absolute right-0 mt-2 w-80 bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl shadow-xl z-50 overflow-hidden divide-y divide-[#E5E1D7]">
          {view === 'main' ? (
            <>
              <div className="px-3.5 py-2.5 bg-[#FAF8F5] text-[11px] font-semibold text-[#5B635D] uppercase tracking-wider flex items-center justify-between">
                <span>Simulate Government Identity</span>
                <span className="text-[10px] text-[#315B48] lowercase font-mono">RBAC Testing</span>
              </div>

              <div className="p-1 space-y-0.5">
                {/* 1. Ministry Admin (Nationwide) */}
                <button
                  onClick={() => handleSelect(adminNationwide)}
                  className={`w-full text-left px-3 py-2 rounded-lg text-xs flex items-center justify-between transition-colors ${
                    currentUser.id === adminNationwide.id
                      ? 'bg-[#E8EFEA] text-[#343A35] border border-[#BCD2C4]'
                      : 'hover:bg-[#FAF8F5] text-[#343A35]'
                  }`}
                >
                  <div>
                    <div className="font-semibold text-[#343A35]">{adminNationwide.name}</div>
                    <div className="text-[11px] text-[#5B635D]">{adminNationwide.badge}</div>
                  </div>
                  {currentUser.id === adminNationwide.id && (
                    <Check className="h-4 w-4 text-[#315B48] flex-shrink-0" />
                  )}
                </button>

                {/* 2. State Risk Analyst (Uttar Pradesh) */}
                <button
                  onClick={() => handleSelect(analystUp)}
                  className={`w-full text-left px-3 py-2 rounded-lg text-xs flex items-center justify-between transition-colors ${
                    currentUser.id === analystUp.id
                      ? 'bg-[#E8EFEA] text-[#343A35] border border-[#BCD2C4]'
                      : 'hover:bg-[#FAF8F5] text-[#343A35]'
                  }`}
                >
                  <div>
                    <div className="font-semibold text-[#343A35]">{analystUp.name}</div>
                    <div className="text-[11px] text-[#5B635D]">{analystUp.badge}</div>
                  </div>
                  {currentUser.id === analystUp.id && (
                    <Check className="h-4 w-4 text-[#315B48] flex-shrink-0" />
                  )}
                </button>

                {/* 3. District Reviewer (Varanasi) */}
                <button
                  onClick={() => handleSelect(reviewerVaranasi)}
                  className={`w-full text-left px-3 py-2 rounded-lg text-xs flex items-center justify-between transition-colors ${
                    currentUser.id === reviewerVaranasi.id
                      ? 'bg-[#E8EFEA] text-[#343A35] border border-[#BCD2C4]'
                      : 'hover:bg-[#FAF8F5] text-[#343A35]'
                  }`}
                >
                  <div>
                    <div className="font-semibold text-[#343A35]">{reviewerVaranasi.name}</div>
                    <div className="text-[11px] text-[#5B635D]">{reviewerVaranasi.badge}</div>
                  </div>
                  {currentUser.id === reviewerVaranasi.id && (
                    <Check className="h-4 w-4 text-[#315B48] flex-shrink-0" />
                  )}
                </button>

                {/* 4. District Reviewer (Gorakhpur) */}
                <button
                  onClick={() => handleSelect(reviewerGorakhpur)}
                  className={`w-full text-left px-3 py-2 rounded-lg text-xs flex items-center justify-between transition-colors ${
                    currentUser.id === reviewerGorakhpur.id
                      ? 'bg-[#E8EFEA] text-[#343A35] border border-[#BCD2C4]'
                      : 'hover:bg-[#FAF8F5] text-[#343A35]'
                  }`}
                >
                  <div>
                    <div className="font-semibold text-[#343A35]">{reviewerGorakhpur.name}</div>
                    <div className="text-[11px] text-[#5B635D]">{reviewerGorakhpur.badge}</div>
                  </div>
                  {currentUser.id === reviewerGorakhpur.id && (
                    <Check className="h-4 w-4 text-[#315B48] flex-shrink-0" />
                  )}
                </button>

                {/* 5. Field Inspector (Single first-level option opening submenu) */}
                <button
                  onClick={() => setView('field_inspectors')}
                  className={`w-full text-left px-3 py-2 rounded-lg text-xs flex items-center justify-between transition-colors ${
                    isCurrentInspector
                      ? 'bg-[#E8EFEA] text-[#343A35] border border-[#BCD2C4]'
                      : 'hover:bg-[#FAF8F5] text-[#343A35]'
                  }`}
                >
                  <div className="flex-1 pr-2">
                    <div className="font-semibold text-[#343A35] flex items-center gap-1.5">
                      <span>Field Inspector</span>
                      {isCurrentInspector && (
                        <span className="text-[10px] font-mono bg-[#315B48] text-white px-1.5 py-0.5 rounded">
                          Active
                        </span>
                      )}
                    </div>
                    <div className="text-[11px] text-[#5B635D]">
                      {isCurrentInspector ? currentUser.name : `Select Field Inspector Jurisdiction (${fieldInspectors.length})`}
                    </div>
                  </div>
                  <div className="flex items-center gap-1 text-[#315B48]">
                    {isCurrentInspector && <Check className="h-3.5 w-3.5" />}
                    <ChevronRight className="h-4 w-4 text-[#858D86]" />
                  </div>
                </button>

                {/* 6. Public Citizen (Guest) */}
                <button
                  onClick={() => handleSelect(guestPublic)}
                  className={`w-full text-left px-3 py-2 rounded-lg text-xs flex items-center justify-between transition-colors ${
                    currentUser.id === guestPublic.id
                      ? 'bg-[#E8EFEA] text-[#343A35] border border-[#BCD2C4]'
                      : 'hover:bg-[#FAF8F5] text-[#343A35]'
                  }`}
                >
                  <div>
                    <div className="font-semibold text-[#343A35]">{guestPublic.name}</div>
                    <div className="text-[11px] text-[#5B635D]">{guestPublic.badge}</div>
                  </div>
                  {currentUser.id === guestPublic.id && (
                    <Check className="h-4 w-4 text-[#315B48] flex-shrink-0" />
                  )}
                </button>
              </div>

              <div className="px-3 py-2 bg-[#FAF8F5] text-[10px] text-[#5B635D] leading-normal">
                <strong>Security Rule:</strong> District Reviewers &amp; Inspectors can only access their assigned jurisdiction. Cross-district access triggers fail-closed 403 Forbidden.
              </div>
            </>
          ) : (
            <>
              {/* Field Inspector Submenu */}
              <div className="px-3.5 py-2.5 bg-[#FAF8F5] flex items-center justify-between">
                <button
                  onClick={() => setView('main')}
                  className="inline-flex items-center gap-1 text-xs font-semibold text-[#315B48] hover:text-[#264839] transition-colors"
                >
                  <ArrowLeft className="h-3.5 w-3.5" />
                  <span>Back to All Roles</span>
                </button>
                <span className="text-[10px] text-[#5B635D] font-mono">Field Jurisdiction</span>
              </div>

              <div className="p-2 space-y-1">
                <div className="px-2 pt-1 pb-1.5 text-[11px] font-bold text-[#343A35]">
                  Select Field Inspector Identity
                </div>
                {fieldInspectors.map((inspector) => {
                  const isSelected = currentUser.id === inspector.id;
                  return (
                    <button
                      key={inspector.id}
                      onClick={() => handleSelect(inspector)}
                      className={`w-full text-left px-3 py-2.5 rounded-lg text-xs flex items-center justify-between transition-colors border ${
                        isSelected
                          ? 'bg-[#E8EFEA] border-[#BCD2C4] text-[#343A35]'
                          : 'bg-[#FAF8F5] border-[#E5E1D7] hover:bg-[#F2EFE9] text-[#343A35]'
                      }`}
                    >
                      <div>
                        <div className="font-semibold text-[#343A35]">{inspector.name}</div>
                        <div className="text-[11px] text-[#5B635D]">{inspector.badge}</div>
                        <div className="text-[10px] text-[#315B48] font-mono mt-0.5">
                          Assigned: {inspector.district}, UP
                        </div>
                      </div>
                      {isSelected && <Check className="h-4 w-4 text-[#315B48] flex-shrink-0" />}
                    </button>
                  );
                })}
              </div>

              <div className="px-3 py-2 bg-[#FAF8F5] text-[10px] text-[#5B635D] leading-normal">
                Activating a Field Inspector grants mobile evidence submission and field survey logging for that specific district.
              </div>
            </>
          )}
        </div>
      )}
    </div>
  );
};
