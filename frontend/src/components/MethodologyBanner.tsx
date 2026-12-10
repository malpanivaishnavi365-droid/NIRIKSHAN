import React from 'react';
import { AlertTriangle } from 'lucide-react';

export const MethodologyBanner: React.FC = () => {
  return (
    <div className="bg-[#FAF4E8] border border-[#EAD7BC] rounded-xl p-4 flex items-start space-x-3 text-[#343A35] shadow-sm">
      <AlertTriangle className="h-5 w-5 text-[#C18B45] flex-shrink-0 mt-0.5" />
      <div className="text-xs leading-relaxed space-y-1">
        <div className="flex items-center space-x-2">
          <span className="font-bold text-[#8A5A1B]">Methodological & Regulatory Safeguard Notice</span>
          <span className="bg-[#FFFFFF] text-[#8A5A1B] border border-[#EAD7BC] px-1.5 py-0.5 rounded text-[10px] font-mono font-medium">
            GOI Decision-Support Standard
          </span>
        </div>
        <p className="text-[#5B635D]">
          NIRIKSHAN is an evidence intelligence decision-support system designed to assist Ministry, State, and District authorities
          in scheduling targeted physical verification audits for MPLADS projects. Assessments compute an objective{' '}
          <strong className="text-[#343A35]">Verification-Priority Score (0–100)</strong> to prioritize inspection queues.
        </p>
        <p className="text-[#8A5A1B] font-medium">
          Priority scores <span className="underline font-bold text-[#343A35]">never indicate fraud, guilt, criminal irregularity, or corruption</span>.
          Missing documents or photographs represent an evidence completeness deficit (<span className="font-mono text-[#8A5A1B]">C_data</span>), not evidence of wrongdoing.
        </p>
      </div>
    </div>
  );
};
